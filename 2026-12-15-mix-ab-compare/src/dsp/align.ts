// 2つの音源の「頭」のずれを推定する。
// MIX 違いでは EQ や音量が変わるので、波形そのものではなく 1ms ごとの振幅包絡(の変化)の相互相関を使う。
export const ENV_RATE = 1000;

/** 1ms ごとの平均絶対値(モノラル)を作り、立ち上がり(正の差分)に変換する */
export function onsetEnvelope(channels: Float32Array[], fs: number, maxSeconds = 45): Float32Array {
  const hop = fs / ENV_RATE;
  const len = Math.min(channels[0]?.length ?? 0, Math.floor(maxSeconds * fs));
  const n = Math.floor(len / hop);
  const env = new Float32Array(n);
  for (let k = 0; k < n; k++) {
    const s = Math.floor(k * hop);
    const e = Math.floor((k + 1) * hop);
    let acc = 0;
    for (const ch of channels) for (let i = s; i < e; i++) acc += Math.abs(ch[i]);
    env[k] = acc / ((e - s) * channels.length);
  }
  const out = new Float32Array(n);
  for (let k = 1; k < n; k++) out[k] = Math.max(0, env[k] - env[k - 1]);
  return out;
}

export interface AlignResult {
  /** b の内容が a より何秒遅れているか(正なら b の頭に余分な無音がある) */
  offset: number;
  /** 0〜1。0.3 未満は当てにならない */
  confidence: number;
}

/** a と b の包絡の相互相関で、±maxLagSec の範囲のずれを探す */
export function estimateOffset(a: Float32Array, b: Float32Array, maxLagSec = 3): AlignResult {
  const maxLag = Math.round(maxLagSec * ENV_RATE);
  const norm = (x: Float32Array) => {
    let m = 0;
    for (const v of x) m += v;
    m /= x.length || 1;
    const y = new Float32Array(x.length);
    for (let i = 0; i < x.length; i++) y[i] = x[i] - m;
    return y;
  };
  const A = norm(a);
  const B = norm(b);
  const energy = (x: Float32Array, s: number, e: number) => {
    let acc = 0;
    for (let i = Math.max(0, s); i < Math.min(x.length, e); i++) acc += x[i] * x[i];
    return acc;
  };
  let best = 0;
  let bestLag = 0;
  for (let lag = -maxLag; lag <= maxLag; lag++) {
    // B[i + lag] と A[i] を比べる
    const s = Math.max(0, -lag);
    const e = Math.min(A.length, B.length - lag);
    if (e - s < ENV_RATE) continue;
    let acc = 0;
    for (let i = s; i < e; i++) acc += A[i] * B[i + lag];
    const d = Math.sqrt(energy(A, s, e) * energy(B, s + lag, e + lag));
    const c = d > 0 ? acc / d : 0;
    if (c > best) {
      best = c;
      bestLag = lag;
    }
  }
  return { offset: bestLag / ENV_RATE, confidence: Math.max(0, Math.min(1, best)) };
}
