// 音楽理論の基本: 度数表記(ローマ数字)⇔ コード名、ボイシング
// 度数はすべて「メジャーキーの主音からの半音数」で持つ(日本のDTMでよく使う VIm 始まり表記と同じ考え方)

export type Quality =
  | '' | 'm' | '7' | 'M7' | 'm7' | 'mM7' | 'dim' | 'dim7' | 'm7b5' | 'aug'
  | 'sus4' | '7sus4' | 'add9' | '6' | 'm6' | '9' | 'm9' | 'M9';

export const QUALITY_INTERVALS: Record<Quality, number[]> = {
  '': [0, 4, 7],
  m: [0, 3, 7],
  '7': [0, 4, 7, 10],
  M7: [0, 4, 7, 11],
  m7: [0, 3, 7, 10],
  mM7: [0, 3, 7, 11],
  dim: [0, 3, 6],
  dim7: [0, 3, 6, 9],
  m7b5: [0, 3, 6, 10],
  aug: [0, 4, 8],
  sus4: [0, 5, 7],
  '7sus4': [0, 5, 7, 10],
  add9: [0, 4, 7, 14],
  '6': [0, 4, 7, 9],
  m6: [0, 3, 7, 9],
  '9': [0, 4, 7, 10, 14],
  m9: [0, 3, 7, 10, 14],
  M9: [0, 4, 7, 11, 14],
};

// 長いものから順に照合する
const QUALITIES_BY_LENGTH = (Object.keys(QUALITY_INTERVALS) as Quality[]).sort((a, b) => b.length - a.length);

const QUALITY_LABEL: Partial<Record<Quality, string>> = { m7b5: 'm7(♭5)', '7sus4': '7sus4' };

export interface Chord {
  root: number; // 主音からの半音数 0-11
  quality: Quality;
  bass?: number; // 分数コードのベース(主音からの半音数)
}

/** 進行の1ステップ(コード+長さ[拍]) */
export interface Step {
  chord: Chord;
  beats: number;
}

const ROMAN_BASE: Record<string, number> = { I: 0, II: 2, III: 4, IV: 5, V: 7, VI: 9, VII: 11 };
const ROMAN_BY_OFFSET = ['I', 'bII', 'II', 'bIII', 'III', 'IV', '#IV', 'V', 'bVI', 'VI', 'bVII', 'VII'];

const ROMAN_RE = /^([b#♭♯]?)(VII|VI|V|IV|III|II|I)(.*?)(?:\/([b#♭♯]?)(VII|VI|V|IV|III|II|I))?$/;

function accidental(a: string): number {
  if (a === 'b' || a === '♭') return -1;
  if (a === '#' || a === '♯') return 1;
  return 0;
}

const mod12 = (n: number) => ((n % 12) + 12) % 12;

/** "IVM7" "V/VII" "bVII" "VIm7" などを Chord に変換。不正なら例外 */
export function parseRoman(token: string): Chord {
  const m = ROMAN_RE.exec(token.trim());
  if (!m) throw new Error(`度数表記を読めません: ${token}`);
  const [, acc, roman, rest, bAcc, bRoman] = m;
  const q = QUALITIES_BY_LENGTH.find((k) => k === rest);
  if (q === undefined) throw new Error(`コードの種類を読めません: ${token}`);
  const chord: Chord = { root: mod12(ROMAN_BASE[roman] + accidental(acc)), quality: q };
  if (bRoman) {
    const bass = mod12(ROMAN_BASE[bRoman] + accidental(bAcc));
    if (bass !== chord.root) chord.bass = bass;
  }
  return chord;
}

export function toRoman(chord: Chord): string {
  let s = ROMAN_BY_OFFSET[mod12(chord.root)] + chord.quality;
  if (chord.bass !== undefined) s += '/' + ROMAN_BY_OFFSET[mod12(chord.bass)];
  return s;
}

/** 表示用の度数(♭や(♭5)を見やすく) */
export function romanLabel(chord: Chord): string {
  const r = (n: number) => ROMAN_BY_OFFSET[mod12(n)].replace('b', '♭').replace('#', '♯');
  let s = r(chord.root) + (QUALITY_LABEL[chord.quality] ?? chord.quality);
  if (chord.bass !== undefined) s += '/' + r(chord.bass);
  return s;
}

/** "IVM7 V7 IIIm7 VIm" や "Vm7:2 I7:2" のような文字列を Step[] に */
export function parseProgression(text: string): Step[] {
  return text
    .split(/[\s,]+/)
    .filter(Boolean)
    .map((tok) => {
      const [r, b] = tok.split(':');
      const beats = b ? Number(b) : 4;
      if (!Number.isFinite(beats) || beats <= 0 || beats > 16) throw new Error(`拍数が不正です: ${tok}`);
      return { chord: parseRoman(r), beats };
    });
}

export function progressionToText(steps: Step[]): string {
  return steps.map((s) => toRoman(s.chord) + (s.beats !== 4 ? `:${s.beats}` : '')).join(' ');
}

export const SHARP_NAMES = ['C', 'C#', 'D', 'D#', 'E', 'F', 'F#', 'G', 'G#', 'A', 'A#', 'B'];
export const FLAT_NAMES = ['C', 'Db', 'D', 'Eb', 'E', 'F', 'Gb', 'G', 'Ab', 'A', 'Bb', 'B'];
/** キー選択の表示名(よく使う方の綴り) */
export const KEY_NAMES = ['C', 'Db', 'D', 'Eb', 'E', 'F', 'F#', 'G', 'Ab', 'A', 'Bb', 'B'];
const FLAT_KEYS = new Set([1, 3, 5, 8, 10]);
const FLAT_DEGREES = new Set([1, 3, 8, 10]); // bII bIII bVI bVII

export function noteName(pc: number, preferFlat: boolean): string {
  const n = (preferFlat ? FLAT_NAMES : SHARP_NAMES)[mod12(pc)];
  return n.replace('b', '♭').replace('#', '♯');
}

/** キーの主音(0=C)を与えて実際のコード名を返す。例: chordName(IVM7, 0) → "FM7" */
export function chordName(chord: Chord, key: number): string {
  const flat = (deg: number) => FLAT_KEYS.has(mod12(key)) || FLAT_DEGREES.has(mod12(deg));
  let s = noteName(key + chord.root, flat(chord.root)) + (QUALITY_LABEL[chord.quality] ?? chord.quality);
  if (chord.bass !== undefined) s += '/' + noteName(key + chord.bass, flat(chord.bass));
  return s;
}

/** コードの構成音(ピッチクラス、ルート基準の半音) */
export function chordIntervals(chord: Chord): number[] {
  return QUALITY_INTERVALS[chord.quality];
}

/**
 * 和音部分のMIDIノートを決める。前のコードとの移動量が最小になる転回形を選ぶ(スムーズなボイスリーディング)。
 * 音域はおおむね E3(52)〜C6 に収める。
 */
export function voiceChord(chord: Chord, key: number, prev?: number[]): number[] {
  const rootPc = mod12(key + chord.root);
  const pcs = Array.from(new Set(chordIntervals(chord).map((i) => mod12(rootPc + i))));
  const candidates: number[][] = [];
  for (let inv = 0; inv < pcs.length; inv++) {
    const order = pcs.slice(inv).concat(pcs.slice(0, inv));
    for (let base = 48; base <= 72; base += 12) {
      const notes: number[] = [];
      let last = -1;
      for (const pc of order) {
        let n = base + pc;
        while (n <= last) n += 12;
        notes.push(n);
        last = n;
      }
      if (notes[0] >= 52 && notes[0] <= 67 && notes[notes.length - 1] <= 84) candidates.push(notes);
    }
  }
  const score = (notes: number[]) => {
    if (!prev || prev.length === 0) {
      const mean = notes.reduce((a, b) => a + b, 0) / notes.length;
      return Math.abs(mean - 64);
    }
    // 各音から前の和音の最も近い音までの距離の合計
    return notes.reduce((sum, n) => sum + Math.min(...prev.map((p) => Math.abs(p - n))), 0);
  };
  candidates.sort((a, b) => score(a) - score(b) || a[0] - b[0]);
  return candidates[0];
}

/** ベース音(E1〜D#2 あたり: MIDI 40-51) */
export function bassNote(chord: Chord, key: number): number {
  const pc = mod12(key + (chord.bass ?? chord.root));
  return 40 + mod12(pc - 4);
}

export type ChordFunction = 'T' | 'SD' | 'D';

/** 機能(トニック/サブドミナント/ドミナント)のざっくり分類 */
export function chordFunction(chord: Chord): ChordFunction {
  const r = mod12(chord.root);
  if (r === 7 || r === 11) return 'D';
  if (r === 4 && (chord.quality === '7' || chord.quality === '9')) return 'D';
  if ([2, 5, 8, 10, 1].includes(r)) return 'SD';
  return 'T';
}
