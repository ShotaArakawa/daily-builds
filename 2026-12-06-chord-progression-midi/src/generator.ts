// ジャンル別テンプレート+置き換えルールでコード進行を生成する
import { chordFunction, parseProgression, type Chord, type Quality, type Step } from './theory';

export type Mood = 'bright' | 'sad' | 'cool';

export const MOODS: { id: Mood; label: string }[] = [
  { id: 'bright', label: '明るい' },
  { id: 'sad', label: '切ない' },
  { id: 'cool', label: 'クール' },
];

interface Template {
  p: string; // 4小節ぶんの度数
  moods: Mood[];
}

export interface Genre {
  id: string;
  name: string;
  pro: boolean;
  tempo: number;
  sevenths: number; // 7thを足す確率の基準(0-1)
  templates: Template[];
}

const t = (p: string, ...moods: Mood[]): Template => ({ p, moods });

export const GENRES: Genre[] = [
  {
    id: 'jpop', name: 'J-POP', pro: false, tempo: 120, sevenths: 0.25,
    templates: [
      t('IV V IIIm VIm', 'sad', 'bright'),
      t('I V VIm IIIm', 'bright'),
      t('VIm IV V I', 'sad', 'cool'),
      t('I VIm IV V', 'bright'),
      t('IV V I VIm', 'bright'),
      t('IIm V I VIm', 'bright', 'sad'),
      t('VIm V IV V', 'cool', 'sad'),
    ],
  },
  {
    id: 'ballad', name: 'バラード', pro: false, tempo: 76, sevenths: 0.35,
    templates: [
      t('I V/VII VIm I/V', 'sad', 'bright'),
      t('IV I/III IIm V', 'bright', 'sad'),
      t('IVM7 IIIm7 IIm7 I', 'sad'),
      t('VIm IIIm IV I', 'sad'),
      t('I IIIm IV IVm', 'sad', 'bright'),
      t('IV V IIIm VIm', 'sad'),
    ],
  },
  {
    id: 'rock', name: 'ロック', pro: false, tempo: 140, sevenths: 0,
    templates: [
      t('I bVII IV I', 'cool', 'bright'),
      t('VIm IV I V', 'cool', 'sad'),
      t('I IV V IV', 'bright'),
      t('I V VIm IV', 'bright', 'sad'),
      t('VIm V IV V', 'cool'),
      t('I bIII IV I', 'cool'),
    ],
  },
  {
    id: 'vocaloid', name: 'ボカロ', pro: false, tempo: 170, sevenths: 0.3,
    templates: [
      t('VIm IV V IIIm', 'sad', 'cool'),
      t('IVM7 V7 IIIm7 VIm7', 'sad', 'cool'),
      t('IV V VIm VIm', 'cool'),
      t('VIm IV V V/VII', 'cool', 'sad'),
      t('IV V IIIm VIm', 'sad'),
      t('IV V III7 VIm', 'cool', 'sad'),
    ],
  },
  {
    id: 'lofi', name: 'Lo-fi', pro: false, tempo: 82, sevenths: 0.9,
    templates: [
      t('IIm7 V7 IM7 VIm7', 'bright', 'cool'),
      t('IVM7 IVm6 IIIm7 VIm7', 'sad'),
      t('IM7 VIm7 IIm7 V7', 'bright'),
      t('IIm9 V9 IM9 IM9', 'cool'),
      t('VIm9 IIm9 VIm9 IIm7:2 V7:2', 'sad', 'cool'),
    ],
  },
  // ---- ここから Pro ----
  {
    id: 'citypop', name: 'シティポップ', pro: true, tempo: 104, sevenths: 0.9,
    templates: [
      t('IVM7 III7 VIm7 Vm7:2 I7:2', 'sad', 'cool'),
      t('IVM7 V7sus4 IIIm7 VIm7', 'cool'),
      t('IIm7 V7 IIIm7 VIm7', 'bright', 'cool'),
      t('IVM7 IIIm7 IIm7 IM7', 'bright'),
      t('bVIIM7 IVM7 IM7 IM7', 'cool'),
    ],
  },
  {
    id: 'jazz', name: 'ジャズ', pro: true, tempo: 120, sevenths: 1,
    templates: [
      t('IIm7 V7 IM7 IM7', 'bright'),
      t('IIIm7 VI7 IIm7 V7', 'bright', 'cool'),
      t('IM7 VI7 IIm7 V7', 'bright'),
      t('VIIm7b5 III7 VIm7 VIm7', 'sad'),
      t('IM7 bIIIdim7 IIm7 V7', 'cool'),
    ],
  },
  {
    id: 'rnb', name: 'R&B / ネオソウル', pro: true, tempo: 88, sevenths: 1,
    templates: [
      t('IVM9 IIIm7 IIm7 IM9', 'cool', 'sad'),
      t('VIm9 IIm9 V7sus4 IM9', 'cool'),
      t('IIm9 IIIm7 IVM9 V7sus4', 'bright', 'cool'),
      t('IVM7 IVm6 IIIm7 VI7', 'sad'),
    ],
  },
  {
    id: 'edm', name: 'EDM', pro: true, tempo: 128, sevenths: 0,
    templates: [
      t('VIm IV I V', 'sad', 'cool'),
      t('I V VIm IV', 'bright'),
      t('IV V VIm VIm', 'cool', 'sad'),
      t('VIm VIm IV V', 'cool'),
      t('IVadd9 V VIm Iadd9', 'bright', 'sad'),
    ],
  },
  {
    id: 'anison', name: 'アニソン', pro: true, tempo: 175, sevenths: 0.35,
    templates: [
      t('IV V/IV IIIm7 VIm', 'sad', 'cool'),
      t('IV V III7 VIm', 'sad'),
      t('I V/VII VIm V IV I/III IIm7 V', 'bright'),
      t('IIm7 V7 IIIm7 VIm', 'cool'),
      t('IVM7 V7 IIIm7 VIm7', 'sad', 'cool'),
    ],
  },
];

export function genreById(id: string): Genre {
  return GENRES.find((g) => g.id === id) ?? GENRES[0];
}

/** シード付き乱数(mulberry32)。同じシードなら同じ進行になる */
export function rng(seed: number): () => number {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let x = a;
    x = Math.imul(x ^ (x >>> 15), x | 1);
    x ^= x + Math.imul(x ^ (x >>> 7), x | 61);
    return ((x ^ (x >>> 14)) >>> 0) / 4294967296;
  };
}

const pick = <T>(r: () => number, arr: T[]): T => arr[Math.floor(r() * arr.length) % arr.length];

/** ダイアトニックの7thに変える(I→IM7、IIm→IIm7、V→V7 など) */
export function addSeventh(c: Chord): Chord {
  if (c.quality === '') {
    const q: Quality = c.root === 0 || c.root === 5 || c.root === 10 || c.root === 3 || c.root === 8 ? 'M7' : '7';
    return { ...c, quality: q };
  }
  if (c.quality === 'm') return { ...c, quality: 'm7' };
  return c;
}

export interface GenerateOptions {
  genre: string;
  mood: Mood;
  bars: 4 | 8;
  spice: number; // 0-3: 置き換え(7th・セカンダリードミナント・サブドミナントマイナー)の強さ
  seed: number;
}

function totalBeats(steps: Step[]): number {
  return steps.reduce((s, x) => s + x.beats, 0);
}

export function generate(opts: GenerateOptions): Step[] {
  const r = rng(opts.seed);
  const genre = genreById(opts.genre);
  const byMood = genre.templates.filter((x) => x.moods.includes(opts.mood));
  const pool = byMood.length > 0 ? byMood : genre.templates;
  const targetBeats = opts.bars * 4;

  let steps: Step[] = [];
  let guard = 0;
  while (totalBeats(steps) < targetBeats && guard++ < 10) {
    // 2周目は1周目と同じテンプレートを避ける(雰囲気で絞った候補が1つならジャンル全体から選ぶ)
    const src = steps.length > 0 && pool.length < 2 ? genre.templates : pool;
    let next = parseProgression(pick(r, src).p);
    if (steps.length > 0 && src.length > 1) {
      const first = steps.map((s) => s.chord.root).join();
      for (let i = 0; i < 5 && next.map((s) => s.chord.root).join() === first; i++) next = parseProgression(pick(r, src).p);
    }
    steps = steps.concat(next);
  }
  // 長すぎる(8小節テンプレートを4小節で選んだ等)場合は切り詰める
  const out: Step[] = [];
  let acc = 0;
  for (const s of steps) {
    if (acc >= targetBeats) break;
    const beats = Math.min(s.beats, targetBeats - acc);
    out.push({ chord: s.chord, beats });
    acc += beats;
  }
  return spiceUp(out, genre, opts.spice, r);
}

/** スパイス(置き換え)を適用 */
export function spiceUp(steps: Step[], genre: Genre, spice: number, r: () => number): Step[] {
  const s = Math.max(0, Math.min(3, spice)) / 3;
  const out = steps.map((x) => ({ chord: { ...x.chord }, beats: x.beats }));
  for (let i = 0; i < out.length; i++) {
    const c = out[i].chord;
    const next = out[(i + 1) % out.length].chord;
    // 7thを足す
    if (r() < Math.min(1, genre.sevenths + s * 0.5) && c.bass === undefined) out[i].chord = addSeventh(c);
    // セカンダリードミナント: 次がVImならIIIm→III7、次がIImならVIm→VI7
    if (r() < s * 0.6) {
      if (c.root === 4 && c.quality.startsWith('m') && next.root === 9) out[i].chord = { root: 4, quality: '7' };
      if (c.root === 9 && c.quality.startsWith('m') && next.root === 2) out[i].chord = { root: 9, quality: '7' };
    }
    // サブドミナントマイナー: IV の次が I なら IVm に
    if (r() < s * 0.5 && c.root === 5 && (c.quality === '' || c.quality === 'M7') && next.root === 0) {
      out[i].chord = { root: 5, quality: c.quality === 'M7' ? 'm7' : 'm' };
    }
  }
  // 最後の小節の後半にドミナントを挟む(ループのつなぎ)
  const last = out[out.length - 1];
  if (r() < s * 0.5 && last.beats === 4 && chordFunction(last.chord) !== 'D' && out[0].chord.root === 0) {
    last.beats = 2;
    out.push({ chord: { root: 7, quality: '7sus4' }, beats: 1 }, { chord: { root: 7, quality: '7' }, beats: 1 });
  }
  return out;
}

const ALT_POOL: Record<'T' | 'SD' | 'D', string[]> = {
  T: ['I', 'IM7', 'Iadd9', 'I/III', 'IIIm', 'IIIm7', 'VIm', 'VIm7', 'VIm9'],
  SD: ['IV', 'IVM7', 'IVadd9', 'IIm', 'IIm7', 'IVm', 'IVm6', 'bVII', 'bVIM7'],
  D: ['V', 'V7', 'V7sus4', 'V/IV', 'III7', 'VIIm7b5', 'IIm7/V'],
};

/** 同じ機能の別のコードに1つだけ差し替える(🎲ボタン用) */
export function rerollChord(chord: Chord, seed: number): Chord {
  const r = rng(seed);
  const pool = ALT_POOL[chordFunction(chord)]
    .map((x) => parseProgression(x)[0].chord)
    .filter((c) => !(c.root === chord.root && c.quality === chord.quality && c.bass === chord.bass));
  return pick(r, pool);
}
