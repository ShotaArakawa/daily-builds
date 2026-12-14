// ITU-R BS.1770-4 / EBU R128 の統合ラウドネス(LUFS)。任意のサンプルレートで K 特性フィルタの係数を計算する。
export interface Biquad {
  b0: number;
  b1: number;
  b2: number;
  a1: number;
  a2: number;
}

/** K 特性(ハイシェルフ + ハイパス)の 2 段の係数 */
export function kWeighting(fs: number): [Biquad, Biquad] {
  // 1段目: 頭部の影響を表すハイシェルフ(約 +4dB)
  const G = 3.99984385397;
  const Q1 = 0.7071752369554193;
  const fc1 = 1681.9744509555319;
  const K1 = Math.tan((Math.PI * fc1) / fs);
  const Vh = Math.pow(10, G / 20);
  const Vb = Math.pow(Vh, 0.499666774155);
  const d1 = 1 + K1 / Q1 + K1 * K1;
  const shelf: Biquad = {
    b0: (Vh + (Vb * K1) / Q1 + K1 * K1) / d1,
    b1: (2 * (K1 * K1 - Vh)) / d1,
    b2: (Vh - (Vb * K1) / Q1 + K1 * K1) / d1,
    a1: (2 * (K1 * K1 - 1)) / d1,
    a2: (1 - K1 / Q1 + K1 * K1) / d1,
  };
  // 2段目: RLB ハイパス(約 38Hz)
  const Q2 = 0.5003270373253953;
  const fc2 = 38.13547087613982;
  const K2 = Math.tan((Math.PI * fc2) / fs);
  const d2 = 1 + K2 / Q2 + K2 * K2;
  const hp: Biquad = {
    b0: 1,
    b1: -2,
    b2: 1,
    a1: (2 * (K2 * K2 - 1)) / d2,
    a2: (1 - K2 / Q2 + K2 * K2) / d2,
  };
  return [shelf, hp];
}

function filter(x: Float32Array, f: Biquad): Float64Array {
  const y = new Float64Array(x.length);
  let x1 = 0, x2 = 0, y1 = 0, y2 = 0;
  for (let i = 0; i < x.length; i++) {
    const v = x[i];
    const o = f.b0 * v + f.b1 * x1 + f.b2 * x2 - f.a1 * y1 - f.a2 * y2;
    x2 = x1;
    x1 = v;
    y2 = y1;
    y1 = o;
    y[i] = o;
  }
  return y;
}

function filter64(x: Float64Array, f: Biquad): Float64Array {
  const y = new Float64Array(x.length);
  let x1 = 0, x2 = 0, y1 = 0, y2 = 0;
  for (let i = 0; i < x.length; i++) {
    const v = x[i];
    const o = f.b0 * v + f.b1 * x1 + f.b2 * x2 - f.a1 * y1 - f.a2 * y2;
    x2 = x1;
    x1 = v;
    y2 = y1;
    y1 = o;
    y[i] = o;
  }
  return y;
}

export interface LoudnessResult {
  /** 統合ラウドネス(LUFS)。短すぎる・無音のときは -Infinity */
  integrated: number;
  /** サンプルピーク(dBFS) */
  peak: number;
}

const toLufs = (power: number) => -0.691 + 10 * Math.log10(power);

/** チャンネルごとの PCM から統合ラウドネスとピークを求める(L/R 以外のサラウンド重みは扱わない) */
export function measureLoudness(channels: Float32Array[], fs: number): LoudnessResult {
  let peakLin = 0;
  for (const ch of channels) for (let i = 0; i < ch.length; i++) {
    const a = Math.abs(ch[i]);
    if (a > peakLin) peakLin = a;
  }
  const peak = peakLin > 0 ? 20 * Math.log10(peakLin) : -Infinity;

  const [shelf, hp] = kWeighting(fs);
  const seg = Math.round(fs * 0.1); // 100ms(ブロック 400ms・重なり 75%)
  const len = channels[0]?.length ?? 0;
  const nSeg = Math.floor(len / seg);
  if (nSeg < 4) return { integrated: -Infinity, peak };

  // 100ms ごとの二乗和(全チャンネル合算、重みは 1.0)
  const segSum = new Float64Array(nSeg);
  for (const ch of channels) {
    const y = filter64(filter(ch, shelf), hp);
    for (let s = 0; s < nSeg; s++) {
      let acc = 0;
      const o = s * seg;
      for (let i = 0; i < seg; i++) acc += y[o + i] * y[o + i];
      segSum[s] += acc;
    }
  }
  const nBlock = nSeg - 3;
  const blocks = new Float64Array(nBlock);
  for (let b = 0; b < nBlock; b++) blocks[b] = (segSum[b] + segSum[b + 1] + segSum[b + 2] + segSum[b + 3]) / (4 * seg);

  // 絶対ゲート(-70 LUFS)→ 相対ゲート(-10 LU)
  const absPow = Math.pow(10, (-70 + 0.691) / 10);
  let sum = 0, n = 0;
  for (const p of blocks) if (p > absPow) { sum += p; n++; }
  if (n === 0) return { integrated: -Infinity, peak };
  const relPow = Math.pow(10, (toLufs(sum / n) - 10 + 0.691) / 10);
  sum = 0;
  n = 0;
  for (const p of blocks) if (p > absPow && p > relPow) { sum += p; n++; }
  return { integrated: n ? toLufs(sum / n) : -Infinity, peak };
}
