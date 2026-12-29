// 歌詞を行ごとに解析: 音数(モーラ/音節)・母音・行末の韻・メロの音数との差。
import { englishSyllables, isKana, splitMora, toHiragana, type Mora, type Vowel } from './kana';
import type { MiniTokenizer } from './tokenizer';

export type Mode = 'mora' | 'syllable';
export type SegKind = 'kana' | 'kanji' | 'latin' | 'num' | 'punct' | 'space';

export interface Segment {
  surface: string;
  /** ひらがなの読み。null は読めない(漢字で辞書なし・数字など) */
  reading: string | null;
  kind: SegKind;
  /** `{よみ}` で手入力した読み */
  manual: boolean;
  /** 行内の位置。surfaceEnd は読みを差し込む位置、end は `{よみ}` を含む終わり */
  start: number;
  surfaceEnd: number;
  end: number;
  moras: Mora[];
  /** 英字のおおよその音節数 */
  approx: number;
}

export interface LineResult {
  /** テキスト全体での行番号(0 始まり) */
  index: number;
  text: string;
  /** テキスト全体での行頭位置 */
  offset: number;
  type: 'lyric' | 'blank' | 'header';
  segments: Segment[];
  count: number;
  approx: boolean;
  unknown: number;
  vowels: Vowel[];
  /** 行末の母音2つ(例 "a-i")。韻の判定に使う */
  rhymeKey: string;
  /** 同じ行末の韻を持つ行どうしに A, B, C… */
  rhyme?: string;
  target?: number;
  diff?: number;
}

export interface Analysis {
  lines: LineResult[];
  lyricLines: number;
  totalCount: number;
  unknown: number;
  matched: number;
  compared: number;
  rhymeGroups: { letter: string; key: string; lines: number[] }[];
}

const RE_KANJI = /[\u3400-\u4dbf\u4e00-\u9fff\uf900-\ufaff々〆ヶヵ]/;
const RE_LATIN = /[A-Za-zＡ-Ｚａ-ｚ'’]/;
const RE_NUM = /[0-9０-９]/;
const RE_SPACE = /\s/;
const RE_HEADER = /^\s*(?:[[【［〔].*[\]】］〕]|#.*)\s*$/;
/** `漢字{よみ}` / `漢字《よみ》` / `|漢字《よみ》` の手入力の読み */
const NK = '[^\\s{}《》|｜ぁ-ゖァ-ヺー、。，．！？!?,.・「」『』（）()]';
const RE_MANUAL = new RegExp(`[|｜]([^|｜《》{}\\n]+?)(?:\\{([^{}\\n]*)\\}|《([^《》\\n]*)》)|(${NK}+[ぁ-ゖァ-ヺー]*)(?:\\{([^{}\\n]*)\\}|《([^《》\\n]*)》)`, 'g');
const RE_NK_CHAR = new RegExp(`^${NK}$`);
/** `{よみ}` だけで読みを付けられる形(漢字など+送りがな) */
const RE_PLAIN_SURFACE = new RegExp(`^${NK}+[ぁ-ゖァ-ヺー]*$`);

export function classify(c: string): SegKind {
  if (RE_SPACE.test(c)) return 'space';
  if (isKana(c)) return 'kana';
  if (RE_KANJI.test(c)) return 'kanji';
  if (RE_LATIN.test(c)) return 'latin';
  if (RE_NUM.test(c)) return 'num';
  return 'punct';
}

function makeSeg(surface: string, kind: SegKind, start: number, reading: string | null, manual = false, end = start + surface.length): Segment {
  let r = reading;
  if (kind === 'kana') r = toHiragana(surface);
  const moras = r ? splitMora(r) : [];
  const approx = kind === 'latin' && !manual ? surface.split(/[^A-Za-zＡ-Ｚａ-ｚ'’]+/).reduce((n, w) => n + englishSyllables(w.normalize('NFKC')), 0) : 0;
  return { surface, reading: kind === 'latin' && !manual ? null : r, kind, manual, start, surfaceEnd: start + surface.length, end, moras, approx };
}

/** 同じ種類の文字の並びで区切る(辞書なしのとき) */
function splitRuns(text: string, base: number): Segment[] {
  const out: Segment[] = [];
  let i = 0;
  const chars = [...text];
  let pos = 0;
  while (i < chars.length) {
    const k = classify(chars[i]);
    let j = i;
    let s = '';
    while (j < chars.length && classify(chars[j]) === k) {
      s += chars[j];
      j++;
    }
    out.push(makeSeg(s, k, base + pos, null));
    pos += s.length;
    i = j;
  }
  return out;
}

function tokenizeChunk(text: string, base: number, tok?: MiniTokenizer, afterNumber = false): Segment[] {
  if (!text) return [];
  if (!tok || !RE_KANJI.test(text)) return splitRuns(text, base);
  const out: Segment[] = [];
  let pos = 0;
  let toks = tok.tokenize(text);
  // 「2026{…}年」のように数字の直後で切れたときは、数字を前に付けて解析し「年=ねん」のように読ませる
  if (afterNumber) {
    const withNum = tok.tokenize('1' + text);
    if (withNum[0]?.surface_form === '1') toks = withNum.slice(1);
  }
  for (const t of toks) {
    const s = t.surface_form;
    const at = text.indexOf(s, pos);
    const start = at >= 0 ? at : pos;
    if (RE_KANJI.test(s)) {
      const reading = t.reading && t.reading !== '*' ? toHiragana(t.reading) : null;
      out.push(makeSeg(s, 'kanji', base + start, reading));
    } else {
      out.push(...splitRuns(s, base + start));
    }
    pos = start + s.length;
  }
  return out;
}

/** 1行をセグメントに分ける */
export function segmentLine(line: string, tok?: MiniTokenizer): Segment[] {
  const out: Segment[] = [];
  let last = 0;
  let afterNum = false;
  RE_MANUAL.lastIndex = 0;
  for (let m = RE_MANUAL.exec(line); m; m = RE_MANUAL.exec(line)) {
    const pipe = m[1] !== undefined;
    const start = m.index + (pipe ? 1 : 0);
    out.push(...tokenizeChunk(line.slice(last, m.index), last, tok, afterNum));
    const surface = pipe ? m[1] : m[4];
    const reading = toHiragana((pipe ? m[2] ?? m[3] : m[5] ?? m[6]) ?? '').trim();
    const kind = classify([...surface][0]);
    out.push(makeSeg(surface, kind === 'kana' ? 'kanji' : kind, start, reading, true, m.index + m[0].length));
    last = m.index + m[0].length;
    afterNum = kind === 'num';
  }
  out.push(...tokenizeChunk(line.slice(last), last, tok, afterNum));
  return out;
}

function countOf(moras: Mora[], mode: Mode): number {
  return mode === 'mora' ? moras.length : moras.filter((m) => !m.special).length;
}

export function analyzeLine(text: string, index: number, offset: number, tok: MiniTokenizer | undefined, mode: Mode): LineResult {
  const base: LineResult = { index, text, offset, type: 'lyric', segments: [], count: 0, approx: false, unknown: 0, vowels: [], rhymeKey: '' };
  if (!text.trim()) return { ...base, type: 'blank' };
  if (RE_HEADER.test(text)) return { ...base, type: 'header' };
  const segments = segmentLine(text, tok);
  let count = 0;
  let approx = false;
  let unknown = 0;
  const vowels: Vowel[] = [];
  for (const s of segments) {
    if (s.kind === 'space' || s.kind === 'punct') continue;
    if (s.kind === 'latin' && !s.manual) {
      count += s.approx;
      approx = true;
      continue;
    }
    if (s.reading === null) {
      unknown++;
      continue;
    }
    count += countOf(s.moras, mode);
    vowels.push(...s.moras.map((m) => m.vowel));
  }
  // 行末が英字なら日本語の韻は判定しない
  const lastSeg = [...segments].reverse().find((s) => s.kind !== 'space' && s.kind !== 'punct');
  const endsLatin = !!lastSeg && lastSeg.kind === 'latin' && !lastSeg.manual;
  const tail = vowels.filter((v) => v !== 'q');
  const rhymeKey = !endsLatin && tail.length >= 2 ? tail.slice(-2).join('-') : '';
  return { ...base, segments, count, approx, unknown, vowels, rhymeKey };
}

/** メロ側の1行: 数字ならその数、`5+7` なら合計、歌詞なら音数 */
export function parseTarget(line: string, tok: MiniTokenizer | undefined, mode: Mode): number | undefined {
  const t = line.normalize('NFKC').trim();
  if (!t || RE_HEADER.test(t)) return undefined;
  if (/^\d+(\s*[+＋]\s*\d+)*\s*(音|拍)?$/.test(t)) return t.replace(/[音拍]/g, '').split('+').reduce((n, x) => n + Number(x.trim()), 0);
  const r = analyzeLine(line, 0, 0, tok, mode);
  return r.type === 'lyric' ? r.count : undefined;
}

export function analyze(text: string, opts: { tokenizer?: MiniTokenizer; mode?: Mode; melody?: string } = {}): Analysis {
  const mode = opts.mode ?? 'mora';
  const lines: LineResult[] = [];
  let offset = 0;
  text.split('\n').forEach((t, i) => {
    lines.push(analyzeLine(t.replace(/\r$/, ''), i, offset, opts.tokenizer, mode));
    offset += t.length + 1;
  });
  const lyric = lines.filter((l) => l.type === 'lyric');

  // メロの音数(空行・見出しを飛ばして順番に対応させる)
  let matched = 0;
  let compared = 0;
  if (opts.melody && opts.melody.trim()) {
    const targets = opts.melody.split('\n').map((l) => parseTarget(l.replace(/\r$/, ''), opts.tokenizer, mode)).filter((n): n is number => n !== undefined);
    lyric.forEach((l, k) => {
      if (k >= targets.length) return;
      l.target = targets[k];
      l.diff = l.count - targets[k];
      compared++;
      if (l.diff === 0 && !l.unknown) matched++;
    });
  }

  // 行末の韻のグループ
  const byKey = new Map<string, number[]>();
  for (const l of lyric) if (l.rhymeKey) byKey.set(l.rhymeKey, [...(byKey.get(l.rhymeKey) ?? []), l.index]);
  const rhymeGroups: Analysis['rhymeGroups'] = [];
  for (const [key, idx] of byKey) {
    if (idx.length < 2) continue;
    const letter = rhymeGroups.length < 26 ? String.fromCharCode(65 + rhymeGroups.length) : `${rhymeGroups.length + 1}`;
    rhymeGroups.push({ letter, key, lines: idx });
    for (const i of idx) lines[i].rhyme = letter;
  }

  return {
    lines,
    lyricLines: lyric.length,
    totalCount: lyric.reduce((n, l) => n + l.count, 0),
    unknown: lyric.reduce((n, l) => n + l.unknown, 0),
    matched,
    compared,
    rhymeGroups,
  };
}

/** テキストの該当位置に読み `{よみ}` を入れる(手入力済みなら置き換え) */
export function setReading(text: string, line: LineResult, seg: Segment, reading: string): string {
  const r = reading.trim();
  const at = line.offset + seg.surfaceEnd;
  const end = line.offset + seg.end;
  if (seg.manual) return text.slice(0, at) + (r ? `{${r}}` : '') + text.slice(end);
  if (!r) return text;
  // 「見つめ合う」のように {よみ} だけでは範囲が決まらない語は |見つめ合う{よみ} にする
  const prev = text[line.offset + seg.start - 1] ?? '';
  const pipe = RE_PLAIN_SURFACE.test(seg.surface) && !RE_NK_CHAR.test(prev) ? '' : '|';
  const s = line.offset + seg.start;
  return text.slice(0, s) + pipe + text.slice(s, at) + `{${r}}` + text.slice(at);
}
