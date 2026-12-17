// McLeod Pitch Method(NSDF)による単音のピッチ検出。
// ギターの低音弦のように 2 倍音が強い音でもオクターブ誤りが起きにくい。
import { autocorrelation } from './fft';

export interface PitchOptions {
  minFreq?: number;
  maxFreq?: number;
  /** 最大ピークに対して、この割合以上の最初のピークを採用する */
  cutoff?: number;
  /** これより小さい RMS は無音とみなす */
  minRms?: number;
  /** これより低い明瞭度(0〜1)は採用しない */
  minClarity?: number;
}

export interface PitchResult {
  freq: number;
  /** NSDF のピーク値。1 に近いほど周期的(きれいな単音) */
  clarity: number;
  rms: number;
}

export function rms(x: ArrayLike<number>): number {
  let s = 0;
  for (let i = 0; i < x.length; i++) s += x[i] * x[i];
  return Math.sqrt(s / Math.max(1, x.length));
}

export function detectPitch(x: ArrayLike<number>, sampleRate: number, opts: PitchOptions = {}): PitchResult | null {
  const { minFreq = 27, maxFreq = 1500, cutoff = 0.9, minRms = 0.004, minClarity = 0.8 } = opts;
  const n = x.length;
  const level = rms(x);
  if (level < minRms) return null;

  // 直流成分を除く(安いマイクで DC が乗っていることがある)
  let mean = 0;
  for (let i = 0; i < n; i++) mean += x[i];
  mean /= n;
  const buf = new Float64Array(n);
  for (let i = 0; i < n; i++) buf[i] = x[i] - mean;

  const maxLag = Math.min(n - 1, Math.ceil((1.25 * sampleRate) / minFreq) + 2);
  const minLag = Math.max(2, Math.floor(sampleRate / maxFreq));
  const r = autocorrelation(buf, maxLag);

  // NSDF: n(τ) = 2r(τ) / m(τ)、m(τ) = Σ x[j]² + x[j+τ]²(漸化式で O(N))
  const nsdf = new Float64Array(maxLag + 1);
  let m = 2 * r[0];
  for (let tau = 0; tau <= maxLag; tau++) {
    if (tau > 0) m -= buf[tau - 1] * buf[tau - 1] + buf[n - tau] * buf[n - tau];
    nsdf[tau] = m > 1e-12 ? (2 * r[tau]) / m : 0;
  }

  // 正のゼロ交差の区間ごとの最大値(キーピーク)を集める
  const peaks: number[] = [];
  let tau = 1;
  while (tau < maxLag && nsdf[tau] > 0) tau++; // τ=0 の山を飛ばす
  while (tau < maxLag) {
    while (tau < maxLag && nsdf[tau] <= 0) tau++;
    let best = -1;
    while (tau < maxLag && nsdf[tau] > 0) {
      if (best < 0 || nsdf[tau] > nsdf[best]) best = tau;
      tau++;
    }
    // 最後の区間は、途中で山を越えている(本当の極大)ときだけ採用する
    if (best > 0 && (tau < maxLag || best < tau - 2)) peaks.push(best);
  }
  // 窓に収まる周期が短すぎると後半のピークは信頼できないので、窓の半分までに限る
  // (範囲より高い音の周期の 2 倍を誤って拾わないよう、範囲外の短い周期も含めて選んでから弾く)
  const usable = peaks.filter((p) => p <= Math.max(minLag, n / 2));
  if (!usable.length) return null;
  const top = Math.max(...usable.map((p) => nsdf[p]));
  const pick = usable.find((p) => nsdf[p] >= cutoff * top)!;
  if (pick < minLag) return null;

  // 放物線補間でサブサンプル精度にする
  const a = nsdf[pick - 1];
  const b = nsdf[pick];
  const c = nsdf[pick + 1];
  const denom = a - 2 * b + c;
  const shift = denom !== 0 ? (0.5 * (a - c)) / denom : 0;
  const period = pick + Math.max(-0.5, Math.min(0.5, shift));
  const clarity = b - 0.25 * (a - c) * shift;
  if (clarity < minClarity) return null;
  const freq = sampleRate / period;
  if (freq < minFreq || freq > maxFreq) return null;
  return { freq, clarity: Math.min(1, clarity), rms: level };
}
