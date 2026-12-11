// 重い解析は Web Worker で行い、画面を固めない
import { analyze } from './dsp/analyze';
import type { TempoOptions } from './dsp/tempo';

self.onmessage = (e: MessageEvent<{ id: number; pcm: Float32Array; sampleRate: number; tempo?: TempoOptions }>) => {
  const { id, pcm, sampleRate, tempo } = e.data;
  try {
    const result = analyze(pcm, sampleRate, tempo);
    (self as unknown as Worker).postMessage({ id, result });
  } catch (err) {
    (self as unknown as Worker).postMessage({ id, error: String(err) });
  }
};
