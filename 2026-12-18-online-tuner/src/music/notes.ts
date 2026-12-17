export const NAMES_EN = ['C', 'C♯', 'D', 'D♯', 'E', 'F', 'F♯', 'G', 'G♯', 'A', 'A♯', 'B'] as const;
export const NAMES_JA = ['ド', 'ド♯', 'レ', 'レ♯', 'ミ', 'ファ', 'ファ♯', 'ソ', 'ソ♯', 'ラ', 'ラ♯', 'シ'] as const;

export type NameStyle = 'en' | 'ja';

export function midiToFreq(midi: number, a4 = 440): number {
  return a4 * Math.pow(2, (midi - 69) / 12);
}

export function freqToMidi(freq: number, a4 = 440): number {
  return 69 + 12 * Math.log2(freq / a4);
}

export interface NoteReading {
  midi: number;
  /** 最寄りの音からのずれ(-50〜+50 セント) */
  cents: number;
  name: string;
  octave: number;
}

export function noteName(midi: number, style: NameStyle = 'en'): string {
  const pc = ((midi % 12) + 12) % 12;
  return (style === 'ja' ? NAMES_JA : NAMES_EN)[pc];
}

export function octaveOf(midi: number): number {
  return Math.floor(midi / 12) - 1;
}

export function readNote(freq: number, a4 = 440, style: NameStyle = 'en'): NoteReading {
  const exact = freqToMidi(freq, a4);
  const midi = Math.round(exact);
  return { midi, cents: (exact - midi) * 100, name: noteName(midi, style), octave: octaveOf(midi) };
}

/** "E2" "F#3" "Bb1" → MIDI 番号 */
export function parseNote(s: string): number {
  const m = /^([A-Ga-g])([#♯b♭]?)(-?\d)$/.exec(s.trim());
  if (!m) throw new Error(`音名を読めない: ${s}`);
  const base = { C: 0, D: 2, E: 4, F: 5, G: 7, A: 9, B: 11 }[m[1].toUpperCase() as 'C'];
  const acc = m[2] === '#' || m[2] === '♯' ? 1 : m[2] === 'b' || m[2] === '♭' ? -1 : 0;
  return (Number(m[3]) + 1) * 12 + base + acc;
}

/** 2 つの周波数の差(セント) */
export function centsBetween(freq: number, target: number): number {
  return 1200 * Math.log2(freq / target);
}
