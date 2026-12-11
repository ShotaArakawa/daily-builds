// 1曲ぶんの解析(Web Worker とテストから呼ぶ)。入力はモノラル・低サンプルレートの PCM。
import { estimateKey, type KeyResult } from './key';
import { estimateTempo, onsetEnvelope, type TempoOptions, type TempoResult } from './tempo';

/** 解析用のサンプルレート(ブラウザ側で OfflineAudioContext を使ってここまで落とす) */
export const ANALYSIS_RATE = 11025;

export interface Analysis {
  duration: number;
  /** 最大ピーク(dBFS) */
  peakDb: number;
  /** 平均の音量(RMS, dBFS) */
  rmsDb: number;
  tempo: TempoResult | null;
  key: KeyResult | null;
}

export function analyze(signal: Float32Array, sampleRate: number, tempoOpts: TempoOptions = {}): Analysis {
  let peak = 0;
  let sq = 0;
  for (let i = 0; i < signal.length; i++) {
    const a = Math.abs(signal[i]);
    if (a > peak) peak = a;
    sq += signal[i] * signal[i];
  }
  const rms = Math.sqrt(sq / (signal.length || 1));
  const db = (v: number) => (v > 0 ? Math.round(20 * Math.log10(v) * 10) / 10 : -Infinity);
  return {
    duration: signal.length / sampleRate,
    peakDb: db(peak),
    rmsDb: db(rms),
    tempo: estimateTempo(onsetEnvelope(signal, sampleRate), tempoOpts),
    key: estimateKey(signal, sampleRate),
  };
}
