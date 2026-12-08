// URL の # にセトリを埋め込んで共有する(サーバー不要)
import { type Item, type Kind, type Setlist, makeItem, parseClock } from './setlist';

const KINDS: Kind[] = ['song', 'mc', 'change', 'encore'];

type Packed = {
  v: 1;
  t?: string;
  a?: string;
  p?: string;
  d?: string;
  s?: string;
  g?: number;
  i: [number, string, number, string?][];
};

function toB64Url(bytes: Uint8Array): string {
  let bin = '';
  for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function fromB64Url(s: string): Uint8Array {
  const b64 = s.replace(/-/g, '+').replace(/_/g, '/') + '==='.slice((s.length + 3) % 4);
  const bin = atob(b64);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

export function encodeSetlist(sl: Setlist): string {
  const p: Packed = {
    v: 1,
    i: sl.items.map((it) => {
      const row: [number, string, number, string?] = [KINDS.indexOf(it.kind), it.title, it.sec];
      if (it.memo) row.push(it.memo);
      return row;
    }),
  };
  if (sl.title) p.t = sl.title;
  if (sl.artist) p.a = sl.artist;
  if (sl.venue) p.p = sl.venue;
  if (sl.date) p.d = sl.date;
  if (sl.start) p.s = sl.start;
  if (sl.target) p.g = sl.target;
  return 's1.' + toB64Url(new TextEncoder().encode(JSON.stringify(p)));
}

const str = (x: unknown, max: number) => (typeof x === 'string' ? x.slice(0, max) : '');
const num = (x: unknown, max: number) => (typeof x === 'number' && Number.isFinite(x) ? Math.min(max, Math.max(0, Math.round(x))) : 0);

/** 壊れた・改ざんされた入力でも例外を出さず null を返す */
export function decodeSetlist(hash: string): Setlist | null {
  const s = hash.replace(/^#/, '');
  if (!s.startsWith('s1.')) return null;
  try {
    const p = JSON.parse(new TextDecoder().decode(fromB64Url(s.slice(3)))) as Packed;
    if (!p || p.v !== 1 || !Array.isArray(p.i)) return null;
    const items: Item[] = p.i.slice(0, 200).map((r) => {
      const kind = KINDS[num(r?.[0], 3)] ?? 'song';
      return makeItem(kind, str(r?.[1], 120), num(r?.[2], 4 * 3600), str(r?.[3], 200));
    });
    const date = str(p.d, 10);
    const start = str(p.s, 5);
    return {
      title: str(p.t, 120),
      artist: str(p.a, 120),
      venue: str(p.p, 120),
      date: /^\d{4}-\d{2}-\d{2}$/.test(date) ? date : '',
      start: parseClock(start) !== null ? start : '',
      target: num(p.g, 600),
      items,
    };
  } catch {
    return null;
  }
}
