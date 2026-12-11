// 基数2の FFT(依存なし)。サイズごとに回転因子とビット反転表をキャッシュする。
interface Plan {
  n: number;
  cos: Float64Array;
  sin: Float64Array;
  rev: Uint32Array;
  window: Float64Array;
}

const plans = new Map<number, Plan>();

function plan(n: number): Plan {
  let p = plans.get(n);
  if (p) return p;
  if (n < 2 || (n & (n - 1)) !== 0) throw new Error(`FFT size must be a power of 2: ${n}`);
  const cos = new Float64Array(n / 2);
  const sin = new Float64Array(n / 2);
  for (let i = 0; i < n / 2; i++) {
    cos[i] = Math.cos((2 * Math.PI * i) / n);
    sin[i] = -Math.sin((2 * Math.PI * i) / n);
  }
  const bits = Math.log2(n);
  const rev = new Uint32Array(n);
  for (let i = 0; i < n; i++) {
    let r = 0;
    for (let b = 0; b < bits; b++) r = (r << 1) | ((i >> b) & 1);
    rev[i] = r;
  }
  const window = new Float64Array(n);
  for (let i = 0; i < n; i++) window[i] = 0.5 - 0.5 * Math.cos((2 * Math.PI * i) / n); // Hann
  p = { n, cos, sin, rev, window };
  plans.set(n, p);
  return p;
}

/**
 * signal[start..start+n) に Hann 窓をかけた振幅スペクトル(0..n/2 の n/2+1 本)を out に書く。
 * 範囲外はゼロ埋め。
 */
export function magnitudeSpectrum(
  signal: Float32Array,
  start: number,
  n: number,
  out: Float64Array,
  re: Float64Array = new Float64Array(n),
  im: Float64Array = new Float64Array(n),
): Float64Array {
  const p = plan(n);
  for (let i = 0; i < n; i++) {
    const j = start + i;
    const v = j >= 0 && j < signal.length ? signal[j] : 0;
    const r = p.rev[i];
    re[r] = v * p.window[i];
    im[r] = 0;
  }
  for (let size = 2; size <= n; size <<= 1) {
    const half = size >> 1;
    const step = n / size;
    for (let i = 0; i < n; i += size) {
      for (let k = 0; k < half; k++) {
        const wr = p.cos[k * step];
        const wi = p.sin[k * step];
        const a = i + k;
        const b = a + half;
        const tr = re[b] * wr - im[b] * wi;
        const ti = re[b] * wi + im[b] * wr;
        re[b] = re[a] - tr;
        im[b] = im[a] - ti;
        re[a] += tr;
        im[a] += ti;
      }
    }
  }
  for (let k = 0; k <= n / 2; k++) out[k] = Math.hypot(re[k], im[k]);
  return out;
}
