import { centsBetween, midiToFreq, parseNote } from './notes';

export type InstrumentId = 'chromatic' | 'guitar' | 'bass4' | 'bass5' | 'ukulele';

export interface Tuning {
  id: string;
  label: string;
  /** 低い弦から順に(ギターなら 6弦 → 1弦) */
  notes: string[];
  pro?: boolean;
}

export interface Instrument {
  id: InstrumentId;
  label: string;
  /** ピッチ検出の範囲(Hz) */
  minFreq: number;
  maxFreq: number;
  tunings: Tuning[];
}

export const INSTRUMENTS: Instrument[] = [
  { id: 'chromatic', label: 'クロマチック', minFreq: 27, maxFreq: 1500, tunings: [] },
  {
    id: 'guitar',
    label: 'ギター',
    minFreq: 60,
    maxFreq: 1200,
    tunings: [
      { id: 'standard', label: 'レギュラー(EADGBE)', notes: ['E2', 'A2', 'D3', 'G3', 'B3', 'E4'] },
      { id: 'half-down', label: '半音下げ', notes: ['Eb2', 'Ab2', 'Db3', 'Gb3', 'Bb3', 'Eb4'] },
      { id: 'drop-d', label: 'ドロップD', notes: ['D2', 'A2', 'D3', 'G3', 'B3', 'E4'] },
      { id: 'whole-down', label: '全音下げ', notes: ['D2', 'G2', 'C3', 'F3', 'A3', 'D4'], pro: true },
      { id: 'drop-cs', label: 'ドロップC♯', notes: ['Db2', 'Ab2', 'Db3', 'Gb3', 'Bb3', 'Eb4'], pro: true },
      { id: 'drop-c', label: 'ドロップC', notes: ['C2', 'G2', 'C3', 'F3', 'A3', 'D4'], pro: true },
      { id: 'dadgad', label: 'DADGAD', notes: ['D2', 'A2', 'D3', 'G3', 'A3', 'D4'], pro: true },
      { id: 'open-g', label: 'オープンG', notes: ['D2', 'G2', 'D3', 'G3', 'B3', 'D4'], pro: true },
      { id: 'open-d', label: 'オープンD', notes: ['D2', 'A2', 'D3', 'F#3', 'A3', 'D4'], pro: true },
      { id: 'open-e', label: 'オープンE', notes: ['E2', 'B2', 'E3', 'G#3', 'B3', 'E4'], pro: true },
      { id: 'open-c', label: 'オープンC', notes: ['C2', 'G2', 'C3', 'G3', 'C4', 'E4'], pro: true },
    ],
  },
  {
    id: 'bass4',
    label: 'ベース(4弦)',
    minFreq: 28,
    maxFreq: 500,
    tunings: [
      { id: 'standard', label: 'レギュラー(EADG)', notes: ['E1', 'A1', 'D2', 'G2'] },
      { id: 'half-down', label: '半音下げ', notes: ['Eb1', 'Ab1', 'Db2', 'Gb2'] },
      { id: 'drop-d', label: 'ドロップD', notes: ['D1', 'A1', 'D2', 'G2'] },
      { id: 'whole-down', label: '全音下げ', notes: ['D1', 'G1', 'C2', 'F2'], pro: true },
    ],
  },
  {
    id: 'bass5',
    label: 'ベース(5弦)',
    minFreq: 27,
    maxFreq: 500,
    tunings: [
      { id: 'standard', label: 'レギュラー(BEADG)', notes: ['B0', 'E1', 'A1', 'D2', 'G2'] },
      { id: 'half-down', label: '半音下げ', notes: ['Bb0', 'Eb1', 'Ab1', 'Db2', 'Gb2'], pro: true },
    ],
  },
  {
    id: 'ukulele',
    label: 'ウクレレ',
    minFreq: 120,
    maxFreq: 1000,
    // ウクレレは 4弦(G)が上、慣例どおり 4弦 → 1弦 の順に並べる
    tunings: [
      { id: 'standard', label: 'レギュラー(High-G)', notes: ['G4', 'C4', 'E4', 'A4'] },
      { id: 'low-g', label: 'Low-G', notes: ['G3', 'C4', 'E4', 'A4'] },
      { id: 'd-tuning', label: 'Dチューニング(ADF♯B)', notes: ['A4', 'D4', 'F#4', 'B4'], pro: true },
    ],
  },
];

export function getInstrument(id: string): Instrument {
  return INSTRUMENTS.find((i) => i.id === id) ?? INSTRUMENTS[0];
}

export function getTuning(inst: Instrument, id: string): Tuning | undefined {
  return inst.tunings.find((t) => t.id === id) ?? inst.tunings[0];
}

/** 弦の番号(表示用)。並び順の最後が 1弦 */
export function stringNumber(index: number, count: number): number {
  return count - index;
}

export interface StringTarget {
  index: number;
  midi: number;
  freq: number;
}

/** 半音単位のずらし(Pro のカスタム)を適用したターゲット */
export function targetsOf(tuning: Tuning, a4 = 440, offsets: number[] = []): StringTarget[] {
  return tuning.notes.map((n, i) => {
    const midi = parseNote(n) + (offsets[i] ?? 0);
    return { index: i, midi, freq: midiToFreq(midi, a4) };
  });
}

/** 鳴っている音にいちばん近い弦(セントで比べる) */
export function nearestString(freq: number, targets: StringTarget[]): { target: StringTarget; cents: number } {
  let best = targets[0];
  let bestCents = centsBetween(freq, best.freq);
  for (const t of targets.slice(1)) {
    const c = centsBetween(freq, t.freq);
    if (Math.abs(c) < Math.abs(bestCents)) {
      best = t;
      bestCents = c;
    }
  }
  return { target: best, cents: bestCents };
}
