// テスト用の合成音
export function sine(freq: number, seconds: number, fs: number, amp: number): Float32Array {
  const x = new Float32Array(Math.round(seconds * fs));
  for (let i = 0; i < x.length; i++) x[i] = amp * Math.sin((2 * Math.PI * freq * i) / fs);
  return x;
}

/** 疑似乱数(再現性のため) */
export function lcg(seed = 1): () => number {
  let s = seed >>> 0;
  return () => {
    s = (s * 1664525 + 1013904223) >>> 0;
    return s / 2 ** 32;
  };
}

/** ドラムっぽいアタックが不規則に並ぶ音(頭合わせテスト用) */
export function hits(seconds: number, fs: number, seed = 7, delay = 0, gain = 1): Float32Array {
  const rnd = lcg(seed);
  const x = new Float32Array(Math.round((seconds + delay) * fs));
  let t = 0.2;
  while (t < seconds - 0.3) {
    const start = Math.round((t + delay) * fs);
    const f = 80 + rnd() * 400;
    for (let i = 0; i < 0.15 * fs && start + i < x.length; i++) {
      x[start + i] += gain * 0.6 * Math.exp(-i / (0.03 * fs)) * Math.sin((2 * Math.PI * f * i) / fs);
    }
    t += 0.12 + rnd() * 0.5;
  }
  return x;
}
