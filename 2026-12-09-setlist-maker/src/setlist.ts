// セトリのデータ構造と計算(DOM に依存しない純粋なロジック。テスト対象)

export type Kind = 'song' | 'mc' | 'change' | 'encore';

export interface Item {
  id: string;
  kind: Kind;
  title: string;
  /** 長さ(秒)。encore は 0 */
  sec: number;
  /** キー・カポ・チューニング・BPM・持ち替えなどのメモ */
  memo: string;
}

export interface Setlist {
  title: string;
  artist: string;
  venue: string;
  /** YYYY-MM-DD または空 */
  date: string;
  /** 開演(出番)時刻 HH:MM または空 */
  start: string;
  /** 持ち時間(分)。0 なら指定なし */
  target: number;
  items: Item[];
}

export const KIND_LABEL: Record<Kind, string> = {
  song: '曲',
  mc: 'MC',
  change: '転換',
  encore: 'アンコール',
};

let seq = 0;
export function newId(): string {
  seq = (seq + 1) % 1_000_000;
  return Date.now().toString(36) + seq.toString(36) + Math.random().toString(36).slice(2, 5);
}

export function makeItem(kind: Kind, title = '', sec = 0, memo = ''): Item {
  return { id: newId(), kind, title, sec: kind === 'encore' ? 0 : sec, memo };
}

export function emptySetlist(): Setlist {
  return { title: '', artist: '', venue: '', date: '', start: '', target: 0, items: [] };
}

export function sampleSetlist(): Setlist {
  return {
    title: 'ワンマンライブ「はじまりの夜」',
    artist: 'バンド名',
    venue: '下北沢 ○○',
    date: '',
    start: '19:00',
    target: 30,
    items: [
      makeItem('song', '1曲目のタイトル', 240, 'Key=E / BPM 168'),
      makeItem('song', '2曲目のタイトル', 210, 'カポ2'),
      makeItem('mc', '自己紹介', 90, ''),
      makeItem('song', 'バラード', 300, 'Gt 持ち替え(アコギ)'),
      makeItem('song', '新曲', 225, '半音下げ'),
      makeItem('mc', '物販告知', 60, ''),
      makeItem('song', 'ラストの曲', 270, ''),
      makeItem('encore', '', 0, ''),
      makeItem('song', 'アンコール曲', 240, ''),
    ],
  };
}

/**
 * 長さの入力を秒に変換する。
 * "4:30" → 270 / "4" → 240(分) / "4.5" → 270 / "1:02:03" → 3723 / "90s" → 90。読めなければ null
 */
export function parseDuration(raw: string): number | null {
  const s = raw.trim().replace(/[：]/g, ':').replace(/[０-９]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 0xfee0));
  if (s === '') return 0;
  let m = /^(\d+)\s*(s|秒)$/i.exec(s);
  if (m) return Number(m[1]);
  m = /^(\d+(?:\.\d+)?)\s*(分|m|min)?$/i.exec(s);
  if (m) return Math.round(Number(m[1]) * 60);
  m = /^(\d+):([0-5]?\d)$/.exec(s);
  if (m) return Number(m[1]) * 60 + Number(m[2]);
  m = /^(\d+):([0-5]\d):([0-5]\d)$/.exec(s);
  if (m) return Number(m[1]) * 3600 + Number(m[2]) * 60 + Number(m[3]);
  return null;
}

/** 秒 → "m:ss"(1時間以上は "h:mm:ss") */
export function formatDuration(sec: number): string {
  const t = Math.max(0, Math.round(sec));
  const h = Math.floor(t / 3600);
  const m = Math.floor((t % 3600) / 60);
  const s = t % 60;
  const ss = String(s).padStart(2, '0');
  return h > 0 ? `${h}:${String(m).padStart(2, '0')}:${ss}` : `${m}:${ss}`;
}

/** "19:00" → 分(0〜1439)。読めなければ null */
export function parseClock(raw: string): number | null {
  const m = /^(\d{1,2}):(\d{2})$/.exec(raw.trim());
  if (!m) return null;
  const h = Number(m[1]);
  const mi = Number(m[2]);
  if (h > 29 || mi > 59) return null; // 深夜帯の 25:00 表記も許す
  return h * 60 + mi;
}

/** 開演からの経過秒を時計表示に(秒は切り捨て) */
export function clockAt(startMin: number, offsetSec: number): string {
  const total = startMin + Math.floor(offsetSec / 60);
  const h = Math.floor(total / 60) % 24;
  return `${String(h).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
}

export interface Row {
  item: Item;
  /** 曲番号ラベル(M1, M2… / アンコール後は EN1, EN2…)。曲以外は '' */
  no: string;
  /** 開始の経過秒 */
  at: number;
  /** 開始時刻(開演時刻が指定されているとき) */
  clock: string;
}

export interface Timeline {
  rows: Row[];
  totalSec: number;
  songCount: number;
  songSec: number;
  talkSec: number;
  /** 持ち時間との差(秒)。+ ならオーバー。持ち時間なしなら null */
  diffSec: number | null;
  endClock: string;
}

export function computeTimeline(sl: Setlist): Timeline {
  const start = parseClock(sl.start);
  let at = 0;
  let n = 0;
  let en = 0;
  let encore = false;
  let songSec = 0;
  let talkSec = 0;
  const rows: Row[] = [];
  for (const item of sl.items) {
    let no = '';
    if (item.kind === 'encore') encore = true;
    else if (item.kind === 'song') no = encore ? `EN${++en}` : `M${++n}`;
    rows.push({ item, no, at, clock: start === null ? '' : clockAt(start, at) });
    if (item.kind === 'song') songSec += item.sec;
    else talkSec += item.sec;
    at += item.sec;
  }
  return {
    rows,
    totalSec: at,
    songCount: n + en,
    songSec,
    talkSec,
    diffSec: sl.target > 0 ? at - sl.target * 60 : null,
    endClock: start === null ? '' : clockAt(start, at),
  };
}

/** SNS・概要欄に貼る用のテキスト */
export function toText(sl: Setlist, opts: { mc?: boolean; memo?: boolean } = {}): string {
  const tl = computeTimeline(sl);
  const head: string[] = [];
  if (sl.title) head.push(sl.title);
  const sub = [sl.date ? sl.date.replace(/-/g, '/') : '', sl.venue].filter(Boolean).join(' ');
  if (sub) head.push(sub);
  if (sl.artist) head.push(sl.artist);
  const lines: string[] = [];
  for (const r of tl.rows) {
    const it = r.item;
    if (it.kind === 'encore') lines.push('-- ENCORE --');
    else if (it.kind === 'song') lines.push(`${r.no}. ${it.title || '(無題)'}${opts.memo && it.memo ? ` (${it.memo})` : ''}`);
    else if (opts.mc) lines.push(`  ${KIND_LABEL[it.kind]}${it.title ? `:${it.title}` : ''}`);
  }
  return [...head, ...(head.length ? [''] : []), ...lines].join('\n');
}

/**
 * YouTube のチャプター(概要欄にタイムスタンプを貼ると自動で区切られる)。
 * offsetSec: 配信アーカイブで1曲目が始まるまでの秒数。YouTube の条件(0:00 始まり)を満たすよう先頭を補う
 */
export function toChapters(sl: Setlist, opts: { offsetSec?: number; mc?: boolean } = {}): string {
  const off = Math.max(0, Math.round(opts.offsetSec ?? 0));
  const tl = computeTimeline(sl);
  const out: string[] = [];
  for (const r of tl.rows) {
    const it = r.item;
    if (it.kind === 'encore') continue;
    if (it.kind !== 'song' && !opts.mc) continue;
    const label = it.kind === 'song' ? `${r.no}. ${it.title || '(無題)'}` : `${KIND_LABEL[it.kind]}${it.title ? `:${it.title}` : ''}`;
    out.push(`${formatDuration(off + r.at)} ${label}`);
  }
  if (out.length === 0) return '';
  if (!out[0].startsWith('0:00 ')) out.unshift('0:00 オープニング');
  return out.join('\n');
}

/** 持ち時間オーバー・曲の重複・長さ未入力を知らせる */
export function checkWarnings(sl: Setlist): string[] {
  const w: string[] = [];
  const tl = computeTimeline(sl);
  if (tl.diffSec !== null && tl.diffSec > 0) w.push(`持ち時間を ${formatDuration(tl.diffSec)} オーバーしています`);
  const titles = sl.items.filter((i) => i.kind === 'song' && i.title.trim()).map((i) => i.title.trim());
  const dup = titles.filter((t, i) => titles.indexOf(t) !== i);
  if (dup.length) w.push(`同じ曲が2回入っています: ${[...new Set(dup)].join('、')}`);
  const noLen = sl.items.filter((i) => i.kind === 'song' && i.sec === 0).length;
  if (noLen) w.push(`長さが未入力の曲が ${noLen} 曲あります`);
  return w;
}
