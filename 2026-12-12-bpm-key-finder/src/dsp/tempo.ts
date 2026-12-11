// テンポ(BPM)推定: スペクトルフラックスのオンセット包絡 → 自己相関 → くし形スコアで最良のテンポを選ぶ。
import { magnitudeSpectrum } from './fft';

export const ONSET_FFT = 1024;
export const ONSET_HOP = 128;
/** オンセット位置の補正(窓の長さに対する割合)。立ち上がりが窓に入った直後にフラックスが最大になるため。合成ドラムのテストで合わせた値 */
export const LATENCY_RATIO = 0.86;
const PRIOR_CENTER = 115;
const PRIOR_WIDTH = 0.85;
/** これより速いテンポへは自動で倍にしない(ドラムンベース等は半分で出ることがある) */
const FAST_LIMIT = 165;

export interface OnsetEnvelope {
  env: Float64Array;
  /** 低域(〜160Hz、キック・ベース)だけのオンセット包絡 */
  low: Float64Array;
  /** 包絡の1秒あたりのフレーム数 */
  fps: number;
}

export interface TempoResult {
  bpm: number;
  /** 0〜1。ピークの際立ち具合 */
  confidence: number;
  /** 半分・倍のテンポ(候補として表示) */
  half: number;
  double: number;
  /** 最初の拍の位置(秒) */
  firstBeat: number;
}

/** オンセット(音の立ち上がり)の強さの時系列 */
export function onsetEnvelope(signal: Float32Array, sampleRate: number): OnsetEnvelope {
  const n = ONSET_FFT;
  const hop = ONSET_HOP;
  const frames = Math.max(0, Math.floor((signal.length - n) / hop) + 1);
  const bins = Math.min(n / 2, Math.floor((6000 / sampleRate) * n)); // 6kHz まで
  const mag = new Float64Array(n / 2 + 1);
  const re = new Float64Array(n);
  const im = new Float64Array(n);
  let prev = new Float64Array(bins + 1);
  let cur = new Float64Array(bins + 1);
  const raw = new Float64Array(frames);
  const rawLow = new Float64Array(frames);
  const lowBins = Math.max(2, Math.floor((160 / sampleRate) * n));
  for (let f = 0; f < frames; f++) {
    magnitudeSpectrum(signal, f * hop, n, mag, re, im);
    let flux = 0;
    let fluxLow = 0;
    for (let k = 1; k <= bins; k++) {
      cur[k] = Math.log1p(100 * mag[k]);
      if (f > 0) {
        const d = cur[k] - prev[k];
        if (d > 0) {
          flux += d;
          if (k <= lowBins) fluxLow += d;
        }
      }
    }
    raw[f] = flux;
    rawLow[f] = fluxLow;
    const t = prev;
    prev = cur;
    cur = t;
  }
  const fps = sampleRate / hop;
  return { env: detrend(raw, fps), low: detrend(rawLow, fps), fps };
}

/** ゆっくりした音量変化を取り除く(約0.4秒の移動平均を引いて負を0に) */
function detrend(raw: Float64Array, fps: number): Float64Array {
  const frames = raw.length;
  const w = Math.max(1, Math.round(fps * 0.2));
  const env = new Float64Array(frames);
  let sum = 0;
  let count = 0;
  let lo = 0;
  let hi = 0;
  for (let i = 0; i < frames; i++) {
    while (hi < frames && hi <= i + w) sum += raw[hi++], count++;
    while (lo < i - w) sum -= raw[lo++], count--;
    const v = raw[i] - sum / count;
    env[i] = v > 0 ? v : 0;
  }
  return env;
}

/** 正規化した自己相関 ac[0..maxLag] */
export function autocorrelate(env: Float64Array, maxLag: number): Float64Array {
  const n = env.length;
  const L = Math.min(maxLag, n - 1);
  const ac = new Float64Array(Math.max(L + 1, 1));
  let mean = 0;
  for (let i = 0; i < n; i++) mean += env[i];
  mean /= n || 1;
  const x = new Float64Array(n);
  for (let i = 0; i < n; i++) x[i] = env[i] - mean;
  for (let lag = 0; lag <= L; lag++) {
    let s = 0;
    for (let i = lag; i < n; i++) s += x[i] * x[i - lag];
    // 重なりが短くなる分を補正
    ac[lag] = s / (n - lag);
  }
  const a0 = ac[0] || 1;
  for (let i = 0; i <= L; i++) ac[i] /= a0;
  return ac;
}

function interp(ac: Float64Array, x: number): number {
  const i = Math.floor(x);
  if (i < 0 || i + 1 >= ac.length) return 0;
  const t = x - i;
  return ac[i] * (1 - t) + ac[i + 1] * t;
}

/** よく使われる 70〜180 BPM あたりを少し優先する重み(半分・倍の取り違えを減らす) */
function prior(bpm: number): number {
  const x = Math.log2(bpm / PRIOR_CENTER) / PRIOR_WIDTH;
  return Math.exp(-0.5 * x * x);
}

function combScore(ac: Float64Array, fps: number, bpm: number, beats: number): number {
  const period = (fps * 60) / bpm;
  let s = 0;
  let wsum = 0;
  for (let k = 1; k <= beats; k++) {
    const x = k * period;
    if (x + 1 >= ac.length) break;
    const w = 1 / Math.sqrt(k);
    s += w * interp(ac, x);
    wsum += w;
  }
  return wsum > 0 ? s / wsum : 0;
}

export interface TempoOptions {
  minBpm?: number;
  maxBpm?: number;
}

export function estimateTempo(oe: OnsetEnvelope, opts: TempoOptions = {}): TempoResult | null {
  const { env, fps } = oe;
  const minBpm = opts.minBpm ?? 60;
  const maxBpm = opts.maxBpm ?? 200;
  if (env.length < fps * 4) return null; // 4秒未満は判定しない
  const maxLag = Math.ceil(fps * 17);
  const ac = autocorrelate(env, maxLag);
  if (!(ac.length > 2)) return null;
  // 低域(キック・ベース)は4分音符の拍を、全帯域(ハイハット等)は細かい刻みを拾いやすい。
  // 両方を足すことで「8分の刻みを拍と取り違えて倍のテンポになる」ことを減らす
  const acLow = autocorrelate(oe.low, maxLag);
  const hasLow = oe.low.some((v) => v > 0);

  // 粗く探す(4拍分のくし形 × 事前重み)
  let best = 0;
  let bestScore = -Infinity;
  const scores: number[] = [];
  for (let bpm = minBpm; bpm <= maxBpm; bpm += 0.1) {
    const c = hasLow ? (combScore(ac, fps, bpm, 4) + combScore(acLow, fps, bpm, 4)) / 2 : combScore(ac, fps, bpm, 4);
    const s = c * prior(bpm);
    scores.push(s);
    if (s > bestScore) {
      bestScore = s;
      best = bpm;
    }
  }
  if (!(bestScore > 0)) return null;

  // 半分・倍の取り違えを低域(キック・ベース)の周期で見直す
  if (hasLow) {
    const low = (bpm: number) => interp(acLow, (fps * 60) / bpm);
    if (best * 2 <= (opts.maxBpm ?? FAST_LIMIT) && low(best * 2) >= 0.9 * low(best)) best *= 2;
    else if (best / 2 >= minBpm && low(best) < 0.75 * low(best / 2)) best /= 2;
  }

  // 細かく合わせる(長い範囲の拍の周期でずれを詰める)
  let fine = best;
  let fineScore = -Infinity;
  for (let bpm = best - 0.6; bpm <= best + 0.6; bpm += 0.01) {
    const s = combScore(ac, fps, bpm, 16);
    if (s > fineScore) {
      fineScore = s;
      fine = bpm;
    }
  }

  const sorted = [...scores].sort((a, b) => a - b);
  const median = sorted[Math.floor(sorted.length / 2)];
  const confidence = Math.max(0, Math.min(1, (bestScore - median) / (bestScore + 1e-9)));

  const bpm = Math.round(fine * 10) / 10;
  return {
    bpm,
    confidence,
    half: Math.round((bpm / 2) * 10) / 10,
    double: Math.round(bpm * 20) / 10,
    firstBeat: beatPhase(hasLow ? oe.low : env, fps, bpm),
  };
}

/** 拍のグリッドとオンセットが最もよく重なる位置から、最初の拍の時刻(秒)を求める */
export function beatPhase(env: Float64Array, fps: number, bpm: number): number {
  const period = (fps * 60) / bpm;
  let bestPhase = 0;
  let best = -Infinity;
  for (let phase = 0; phase < period; phase += 0.5) {
    let s = 0;
    for (let x = phase; x < env.length; x += period) {
      const i = Math.round(x);
      // ±1 フレームまで許す
      s += Math.max(env[i] ?? 0, 0.7 * (env[i - 1] ?? 0), 0.7 * (env[i + 1] ?? 0));
    }
    if (s > best) {
      best = s;
      bestPhase = phase;
    }
  }
  // フレーム f は f*hop から窓の長さぶんを見ているので、立ち上がりは窓の中ほどで最大になる
  const latency = LATENCY_RATIO * (ONSET_FFT / (fps * ONSET_HOP));
  return Math.max(0, bestPhase / fps + latency);
}
