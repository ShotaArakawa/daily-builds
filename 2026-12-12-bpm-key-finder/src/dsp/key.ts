// キー推定: クロマ(12音ごとのエネルギー)を曲全体で集計し、Temperley(Kostka-Payne)のキープロファイルと相関をとる。
// プロファイルとクロマの作り方は、合成した 48 パターン(24キー × ドラムあり/なし)で比較して最もよく当たった組み合わせ。
// あわせて、スペクトルのピーク位置から曲のチューニング(A=440Hz からのずれ)も推定する。
import { magnitudeSpectrum } from './fft';
import type { Key, Mode } from '../keys';

export const KEY_FFT = 8192;
export const KEY_HOP = 4096;

const MAJOR_PROFILE = [0.748, 0.06, 0.488, 0.082, 0.67, 0.46, 0.096, 0.715, 0.104, 0.366, 0.057, 0.4];
const MINOR_PROFILE = [0.712, 0.084, 0.474, 0.618, 0.049, 0.46, 0.105, 0.747, 0.404, 0.067, 0.133, 0.33];

export interface KeyCandidate extends Key {
  score: number;
}

export interface KeyResult {
  key: KeyCandidate;
  /** 2番目以降の候補(上位3つ) */
  others: KeyCandidate[];
  /** 0〜1 */
  confidence: number;
  chroma: number[];
  /** 推定したチューニング(A4 の周波数) */
  tuningHz: number;
}

/** 曲のチューニング(半音に対するずれ、−0.5〜0.5)をスペクトルのピークから推定 */
export function estimateTuning(signal: Float32Array, sampleRate: number): number {
  const n = KEY_FFT;
  const mag = new Float64Array(n / 2 + 1);
  const re = new Float64Array(n);
  const im = new Float64Array(n);
  const kLo = Math.ceil((100 / sampleRate) * n);
  const kHi = Math.min(n / 2 - 1, Math.floor((2000 / sampleRate) * n));
  let sx = 0;
  let sy = 0;
  // 長い曲は間引いて見る
  const frames = Math.max(0, Math.floor((signal.length - n) / KEY_HOP) + 1);
  const step = Math.max(1, Math.floor(frames / 120));
  for (let f = 0; f < frames; f += step) {
    magnitudeSpectrum(signal, f * KEY_HOP, n, mag, re, im);
    let max = 0;
    for (let k = kLo; k <= kHi; k++) if (mag[k] > max) max = mag[k];
    if (max <= 1e-6) continue;
    for (let k = kLo; k <= kHi; k++) {
      const m = mag[k];
      if (m < max * 0.1 || m < mag[k - 1] || m < mag[k + 1]) continue;
      // 放物線補間でピークの周波数を細かく求める
      const a = Math.log(mag[k - 1] + 1e-12);
      const b = Math.log(m + 1e-12);
      const c = Math.log(mag[k + 1] + 1e-12);
      const d = (a - c) / (2 * (a - 2 * b + c) || 1);
      const freq = ((k + d) * sampleRate) / n;
      const midi = 69 + 12 * Math.log2(freq / 440);
      const angle = 2 * Math.PI * (midi - Math.round(midi));
      sx += m * Math.cos(angle);
      sy += m * Math.sin(angle);
    }
  }
  if (sx === 0 && sy === 0) return 0;
  return Math.atan2(sy, sx) / (2 * Math.PI);
}

/** 曲全体のクロマ(合計1に正規化) */
export function chromagram(signal: Float32Array, sampleRate: number, tuning = 0): number[] {
  const n = KEY_FFT;
  const mag = new Float64Array(n / 2 + 1);
  const re = new Float64Array(n);
  const im = new Float64Array(n);
  const kLo = Math.ceil((55 / sampleRate) * n);
  const kHi = Math.min(n / 2, Math.floor((2100 / sampleRate) * n));
  // ビン → (ピッチクラス, 重み) を前計算。半音の中心から離れたビンは軽く
  const binPc = new Int8Array(kHi + 1).fill(-1);
  const binW = new Float64Array(kHi + 1);
  for (let k = kLo; k <= kHi; k++) {
    const freq = (k * sampleRate) / n;
    const midi = 69 + 12 * Math.log2(freq / 440) - tuning;
    const r = Math.round(midi);
    const dev = Math.abs(midi - r);
    if (dev > 0.4) continue;
    binPc[k] = ((r % 12) + 12) % 12;
    binW[k] = Math.cos((dev / 0.4) * (Math.PI / 2)) ** 2;
  }
  const total = new Array(12).fill(0);
  const frames = Math.max(0, Math.floor((signal.length - n) / KEY_HOP) + 1);
  const frame = new Array(12).fill(0);
  for (let f = 0; f < frames; f++) {
    magnitudeSpectrum(signal, f * KEY_HOP, n, mag, re, im);
    frame.fill(0);
    let energy = 0;
    for (let k = kLo; k <= kHi; k++) {
      // スペクトルのピークだけを数える(隣のビンへの漏れで隣の半音が濃くならないように)
      if (binPc[k] < 0 || mag[k] < mag[k - 1] || mag[k] < (mag[k + 1] ?? 0)) continue;
      const v = mag[k] * binW[k];
      frame[binPc[k]] += v;
      energy += v;
    }
    if (energy <= 1e-6) continue;
    // フレームごとに正規化して、音量の大きい箇所だけに引っぱられないようにする
    let max = 0;
    for (let i = 0; i < 12; i++) max = Math.max(max, frame[i]);
    for (let i = 0; i < 12; i++) total[i] += frame[i] / max;
  }
  const s = total.reduce((a, b) => a + b, 0);
  return s > 0 ? total.map((v) => v / s) : total;
}

function pearson(x: number[], y: number[]): number {
  const n = x.length;
  const mx = x.reduce((a, b) => a + b, 0) / n;
  const my = y.reduce((a, b) => a + b, 0) / n;
  let sxy = 0;
  let sxx = 0;
  let syy = 0;
  for (let i = 0; i < n; i++) {
    sxy += (x[i] - mx) * (y[i] - my);
    sxx += (x[i] - mx) ** 2;
    syy += (y[i] - my) ** 2;
  }
  return sxx > 0 && syy > 0 ? sxy / Math.sqrt(sxx * syy) : 0;
}

/** 24 キーとの相関(高い順) */
export function rankKeys(chroma: number[]): KeyCandidate[] {
  const out: KeyCandidate[] = [];
  for (const mode of ['major', 'minor'] as Mode[]) {
    const prof = mode === 'major' ? MAJOR_PROFILE : MINOR_PROFILE;
    for (let tonic = 0; tonic < 12; tonic++) {
      const rotated = prof.map((_, i) => prof[(i - tonic + 12) % 12]);
      out.push({ tonic, mode, score: pearson(chroma, rotated) });
    }
  }
  return out.sort((a, b) => b.score - a.score);
}

export function estimateKey(signal: Float32Array, sampleRate: number): KeyResult | null {
  if (signal.length < KEY_FFT * 2) return null;
  const tuning = estimateTuning(signal, sampleRate);
  const chroma = chromagram(signal, sampleRate, tuning);
  if (chroma.every((v) => v === 0)) return null;
  const ranked = rankKeys(chroma);
  const [best, second] = ranked;
  const confidence = Math.max(0, Math.min(1, (best.score - second.score) * 4 + Math.max(0, best.score - 0.5)));
  return {
    key: best,
    others: ranked.slice(1, 4),
    confidence,
    chroma,
    tuningHz: Math.round(440 * 2 ** (tuning / 12) * 10) / 10,
  };
}
