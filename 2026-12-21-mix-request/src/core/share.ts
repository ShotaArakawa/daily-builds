// 共有URL。中身は URL の # 以降にだけ入れる(サーバーに送られない)
import type { PriceTable } from './estimate';
import { defaultForm, MATERIALS, type Mixer, type RequestForm } from './request';

const toB64url = (s: string) => {
  const bytes = new TextEncoder().encode(s);
  let bin = '';
  for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
};

const fromB64url = (s: string) => {
  const bin = atob(s.replace(/-/g, '+').replace(/_/g, '/'));
  return new TextDecoder().decode(Uint8Array.from(bin, (c) => c.charCodeAt(0)));
};

const str = (v: unknown, max = 500) => (typeof v === 'string' ? v.slice(0, max) : '');
const num = (v: unknown, lo: number, hi: number, d: number) =>
  typeof v === 'number' && Number.isFinite(v) ? Math.min(hi, Math.max(lo, v)) : d;
const oneOf = <T extends string>(v: unknown, list: readonly T[], d: T): T => (list.includes(v as T) ? (v as T) : d);
const safeUrl = (v: unknown) => {
  const s = str(v, 400).trim();
  return /^https:\/\/[^\s"'<>]+$/.test(s) ? s : '';
};

export function encodeForm(f: RequestForm): string {
  return toB64url(JSON.stringify(f));
}

/** 外から来たデータなので型と長さを全部確かめてから使う */
export function decodeForm(s: string): RequestForm | null {
  try {
    const o = JSON.parse(fromB64url(s)) as Record<string, unknown>;
    if (!o || typeof o !== 'object') return null;
    const d = defaultForm();
    const ids = MATERIALS.map((m) => m.id) as string[];
    return {
      title: str(o.title, 120),
      original: str(o.original, 120),
      originalUrl: safeUrl(o.originalUrl),
      refUrl: safeUrl(o.refUrl),
      bpm: str(o.bpm, 10),
      key: str(o.key, 20),
      lengthSec: num(o.lengthSec, 0, 3600, d.lengthSec),
      mainTracks: Math.round(num(o.mainTracks, 1, 8, 1)),
      harmonyTracks: Math.round(num(o.harmonyTracks, 0, 40, 0)),
      pitch: oneOf(o.pitch, ['none', 'light', 'full'] as const, d.pitch),
      timing: o.timing === true,
      inst: oneOf(o.inst, ['2mix', 'stems'] as const, d.inst),
      short: o.short === true,
      deadline: oneOf(o.deadline, ['normal', 'rush', 'express'] as const, d.deadline),
      dueDate: /^\d{4}-\d{2}-\d{2}$/.test(str(o.dueDate, 10)) ? str(o.dueDate, 10) : '',
      format: oneOf(o.format, ['wav48', 'wav44', 'mp3'] as const, d.format),
      notes: str(o.notes, 2000),
      singer: str(o.singer, 60),
      contact: str(o.contact, 120),
      materials: Array.isArray(o.materials) ? o.materials.filter((x): x is string => ids.includes(x as string)) : [],
    };
  } catch {
    return null;
  }
}

const TABLE_KEYS: (keyof PriceTable)[] = ['base', 'extraMain', 'harmony', 'pitchLight', 'pitchFull', 'timing', 'stems', 'short', 'lengthPct', 'rushPct', 'expressPct'];

export function encodeMixer(m: Mixer): string {
  // 料金表・ロゴは Pro のときだけ入れる
  const o = { name: m.name, contact: m.contact, message: m.message, pro: m.pro, logo: m.pro ? m.logo : '', table: m.pro && m.table ? TABLE_KEYS.map((k) => m.table![k]) : null };
  return toB64url(JSON.stringify(o));
}

export function decodeMixer(s: string): Mixer | null {
  try {
    const o = JSON.parse(fromB64url(s)) as Record<string, unknown>;
    if (!o || typeof o !== 'object') return null;
    const pro = o.pro === true;
    let table: PriceTable | null = null;
    if (pro && Array.isArray(o.table) && o.table.length === TABLE_KEYS.length) {
      const arr = o.table as unknown[];
      const t = {} as PriceTable;
      TABLE_KEYS.forEach((k, i) => (t[k] = num(arr[i], 0, k.endsWith('Pct') ? 300 : 1_000_000, 0)));
      table = t;
    }
    return { name: str(o.name, 40), contact: str(o.contact, 120), message: str(o.message, 300), logo: pro ? safeUrl(o.logo) : '', table, pro };
  } catch {
    return null;
  }
}

/** location.hash("#f=..&r=..")を読む */
export function parseHash(hash: string): { mixer: Mixer | null; form: RequestForm | null } {
  const p = new URLSearchParams(hash.replace(/^#/, ''));
  const f = p.get('f');
  const r = p.get('r');
  return { mixer: f ? decodeMixer(f) : null, form: r ? decodeForm(r) : null };
}

export function buildHash(mixer: Mixer | null, form: RequestForm | null): string {
  const parts: string[] = [];
  if (mixer) parts.push(`f=${encodeMixer(mixer)}`);
  if (form) parts.push(`r=${encodeForm(form)}`);
  return parts.length ? `#${parts.join('&')}` : '';
}
