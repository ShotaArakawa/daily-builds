// 共有URL: 入力値を短い配列にして base64url で #s= に入れる(サーバーには何も送らない)。
import { normalize, type Inputs } from './calc';

export interface ShareData {
  title: string;
  inputs: Inputs;
}

const MODES = ['none', 'percent', 'fixed'] as const;

function toB64url(text: string): string {
  const bytes = new TextEncoder().encode(text);
  let bin = '';
  for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function fromB64url(s: string): string {
  const b64 = s.replace(/-/g, '+').replace(/_/g, '/');
  const bin = atob(b64 + '='.repeat((4 - (b64.length % 4)) % 4));
  const bytes = Uint8Array.from(bin, (c) => c.charCodeAt(0));
  return new TextDecoder().decode(bytes);
}

export function encodeShare(d: ShareData): string {
  const i = d.inputs;
  const arr = [
    1,
    d.title.slice(0, 60),
    i.ticket,
    i.quota,
    MODES.indexOf(i.backMode),
    i.backFrom,
    i.backValue,
    i.audience,
    i.members,
    i.memberDrink,
    i.costs.map((c) => [c.label, c.amount]),
    i.merchPerHead,
    i.merchCostRate,
  ];
  return toB64url(JSON.stringify(arr));
}

/** 壊れた・古い・改ざんされた値なら null */
export function decodeShare(s: string): ShareData | null {
  try {
    const a = JSON.parse(fromB64url(s));
    if (!Array.isArray(a) || a[0] !== 1 || a.length < 13) return null;
    const costs = Array.isArray(a[10])
      ? a[10].filter(Array.isArray).map((c: unknown[]) => ({ label: String(c[0] ?? ''), amount: Number(c[1]) }))
      : undefined;
    const inputs = normalize({
      ticket: a[2],
      quota: a[3],
      backMode: MODES[a[4]] ?? 'percent',
      backFrom: a[5],
      backValue: a[6],
      audience: a[7],
      members: a[8],
      memberDrink: a[9],
      costs,
      merchPerHead: a[11],
      merchCostRate: a[12],
    });
    return { title: String(a[1] ?? '').slice(0, 60), inputs };
  } catch {
    return null;
  }
}
