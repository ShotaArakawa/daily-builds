// 共有URL・保存用のコンパクトな文字列化。
// 小節は「|」、列は「 」、列の中は「長さ:1弦,2弦,...」(空は空文字、ミュートは x、奏法は後ろに1文字)
import {
  type Cell,
  type Col,
  INSTRUMENTS,
  type InstId,
  MAX_FRET,
  MAX_MEASURES,
  type Score,
  TECHS,
  type Tech,
  VALID_DURS,
  emptyMeasure,
} from './model';
import { cellText } from './ascii';

export function serializeBody(sc: Score): string {
  return sc.measures
    .map((m) => m.cols.map((c) => `${c.d}:${c.n.map(cellText).join(',')}`).join(' '))
    .join('|');
}

function parseCell(t: string): Cell | null {
  if (!t) return null;
  const m = /^(x|\d{1,2})([hp/\\b~]?)$/.exec(t);
  if (!m) return null;
  const f = m[1] === 'x' ? -1 : Number(m[1]);
  if (f > MAX_FRET) return null;
  const tech = m[2] as Tech;
  return f >= 0 && tech && TECHS.includes(tech) ? { f, t: tech } : { f };
}

export function parseBody(body: string, strings: number) {
  const measures = body
    .split('|')
    .slice(0, MAX_MEASURES)
    .map((ms) => {
      const cols: Col[] = ms
        .split(' ')
        .filter(Boolean)
        .slice(0, 64)
        .map((cs) => {
          const [ds, rest = ''] = cs.split(':');
          const d = VALID_DURS.has(Number(ds)) ? Number(ds) : 4;
          const parts = rest.split(',');
          const n = Array.from({ length: strings }, (_, i) => parseCell(parts[i] ?? ''));
          return { d, n };
        });
      return cols.length ? { cols } : emptyMeasure(strings);
    });
  return measures.length ? measures : [emptyMeasure(strings)];
}

interface Packed {
  v: 1;
  t: string;
  a: string;
  b: number;
  i: InstId;
  u: number[];
  m: number;
  s: string;
}

export function pack(sc: Score): string {
  const p: Packed = { v: 1, t: sc.title, a: sc.artist, b: sc.bpm, i: sc.inst, u: sc.tuning, m: sc.beats, s: serializeBody(sc) };
  return JSON.stringify(p);
}

const str = (v: unknown, max: number) => (typeof v === 'string' ? v.slice(0, max) : '');
const num = (v: unknown, lo: number, hi: number, def: number) =>
  typeof v === 'number' && Number.isFinite(v) ? Math.max(lo, Math.min(hi, Math.round(v))) : def;

/** 外から来た文字列を読む。型・範囲を確かめ、おかしな値は捨てる */
export function unpack(json: string): Score | null {
  let p: Partial<Packed>;
  try {
    p = JSON.parse(json);
  } catch {
    return null;
  }
  if (!p || typeof p !== 'object' || p.v !== 1 || typeof p.s !== 'string') return null;
  const inst: InstId = p.i && p.i in INSTRUMENTS ? p.i : 'guitar';
  const def = INSTRUMENTS[inst].tunings[0].notes;
  const tuning =
    Array.isArray(p.u) && p.u.length === def.length && p.u.every((n) => Number.isInteger(n) && n >= 12 && n <= 100)
      ? p.u
      : [...def];
  return {
    title: str(p.t, 120),
    artist: str(p.a, 120),
    bpm: num(p.b, 30, 300, 100),
    inst,
    tuning,
    beats: num(p.m, 1, 12, 4),
    measures: parseBody(p.s.slice(0, 200_000), tuning.length),
  };
}

// base64url(UTF-8)。URL の # 以降に入れるのでサーバーには届かない
export function toB64Url(s: string): string {
  const bytes = new TextEncoder().encode(s);
  let bin = '';
  for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

export function fromB64Url(s: string): string | null {
  try {
    const bin = atob(s.replace(/-/g, '+').replace(/_/g, '/'));
    return new TextDecoder().decode(Uint8Array.from(bin, (c) => c.charCodeAt(0)));
  } catch {
    return null;
  }
}

export const shareHash = (sc: Score) => '#t=' + toB64Url(pack(sc));

export function fromHash(hash: string): Score | null {
  const m = /^#t=([A-Za-z0-9_-]+)$/.exec(hash);
  if (!m) return null;
  const json = fromB64Url(m[1]);
  return json ? unpack(json) : null;
}
