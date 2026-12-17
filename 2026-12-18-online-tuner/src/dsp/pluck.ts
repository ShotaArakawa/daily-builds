// 基準音(弦をはじいた音)を Karplus-Strong 法で合成する。分数遅延は 1 次オールパスで補正し、音程を正確にする
export function pluck(freq: number, sampleRate: number, seconds = 2.5, seed = 1): Float32Array<ArrayBuffer> {
  const out = new Float32Array(Math.round(sampleRate * seconds));
  // ループ遅延 = 整数遅延 + 平均フィルタの 0.5 + オールパスの分数遅延
  const total = sampleRate / freq;
  let delay = Math.floor(total - 0.5);
  let frac = total - 0.5 - delay;
  if (frac < 0.1) {
    delay -= 1;
    frac += 1;
  }
  const c = (1 - frac) / (1 + frac);
  const line = new Float32Array(delay);
  let rnd = seed >>> 0 || 1;
  for (let i = 0; i < delay; i++) {
    rnd = (rnd * 1664525 + 1013904223) >>> 0;
    line[i] = (rnd / 0xffffffff) * 2 - 1;
  }
  // 低音ほど減衰を遅くしすぎないようにする
  const decay = Math.pow(0.001, 1 / (seconds * freq * 1.2));
  let idx = 0;
  let prev = 0;
  let apIn = 0;
  let apOut = 0;
  let peak = 0;
  for (let n = 0; n < out.length; n++) {
    const cur = line[idx];
    const avg = 0.5 * (cur + prev) * decay;
    prev = cur;
    // 1 次オールパス: y = c·x + x[n-1] − c·y[n-1]
    const y = c * avg + apIn - c * apOut;
    apIn = avg;
    apOut = y;
    line[idx] = y;
    idx = (idx + 1) % delay;
    out[n] = cur;
    peak = Math.max(peak, Math.abs(cur));
  }
  // 頭のクリックを避ける短いフェードイン+全体の音量を整える
  const fade = Math.min(out.length, Math.round(sampleRate * 0.003));
  const g = peak > 0 ? 0.6 / peak : 0;
  for (let n = 0; n < out.length; n++) out[n] *= g * (n < fade ? n / fade : 1);
  return out;
}
