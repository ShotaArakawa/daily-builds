// 聴き比べ用の音量合わせ。「大きい方が良く聴こえる」錯覚をなくすため、ラウドネスをそろえる。
export type MatchMode = 'quietest' | 'first' | 'off';

export interface TrackLevel {
  integrated: number; // LUFS
  peak: number; // dBFS
}

export interface GainPlan {
  /** 各トラックにかけるゲイン(dB) */
  gains: number[];
  /** ゲイン適用後のピーク(dBFS)。0 を超えるものは再生時に歪む可能性がある */
  peaksAfter: number[];
  /** そろえた先のラウドネス(LUFS)。算出不能なら null */
  target: number | null;
}

export function planGains(levels: TrackLevel[], mode: MatchMode): GainPlan {
  const finite = levels.map((l) => l.integrated).filter((v) => Number.isFinite(v));
  let target: number | null = null;
  if (mode === 'quietest' && finite.length) target = Math.min(...finite);
  if (mode === 'first' && levels.length && Number.isFinite(levels[0].integrated)) target = levels[0].integrated;
  const gains = levels.map((l) => (target !== null && Number.isFinite(l.integrated) ? round1(target - l.integrated) : 0));
  return { gains, peaksAfter: levels.map((l, i) => round1(l.peak + gains[i])), target };
}

const round1 = (v: number) => Math.round(v * 10) / 10;

export const dbToGain = (db: number) => Math.pow(10, db / 20);
