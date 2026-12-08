// 端末内の保存(セトリ一覧・持ち曲リスト・編集中の下書き)。localStorage が使えない環境でも落ちない
import type { Setlist } from './setlist';

export interface Saved {
  id: string;
  savedAt: number;
  data: Setlist;
}

export interface Song {
  title: string;
  sec: number;
  memo: string;
}

type KV = Pick<Storage, 'getItem' | 'setItem'>;

const K_LIB = 'setori.library';
const K_DRAFT = 'setori.draft';

function store(): KV | null {
  try {
    return typeof localStorage === 'undefined' ? null : localStorage;
  } catch {
    return null;
  }
}

function read<T>(kv: KV | null, key: string, fallback: T): T {
  try {
    const raw = kv?.getItem(key);
    return raw ? (JSON.parse(raw) as T) : fallback;
  } catch {
    return fallback;
  }
}

function write(kv: KV | null, key: string, v: unknown): boolean {
  try {
    kv?.setItem(key, JSON.stringify(v));
    return !!kv;
  } catch {
    return false;
  }
}

export function listSaved(kv = store()): Saved[] {
  const v = read<Saved[]>(kv, K_LIB, []);
  return Array.isArray(v) ? v.sort((a, b) => b.savedAt - a.savedAt) : [];
}

/**
 * 保存する。同じ id があれば上書き。上限を超える新規保存は 'limit' を返す
 */
export function saveSetlist(id: string, data: Setlist, limit: number, kv = store()): 'ok' | 'limit' | 'error' {
  const all = listSaved(kv);
  const i = all.findIndex((s) => s.id === id);
  if (i < 0 && all.length >= limit) return 'limit';
  const entry = { id, savedAt: Date.now(), data };
  if (i >= 0) all[i] = entry;
  else all.push(entry);
  return write(kv, K_LIB, all) ? 'ok' : 'error';
}

export function removeSaved(id: string, kv = store()) {
  write(kv, K_LIB, listSaved(kv).filter((s) => s.id !== id));
}

/** 保存済みセトリに出てきた曲を、最後に使った長さ・メモつきで重複なく返す(入力補完用) */
export function repertoire(kv = store()): Song[] {
  const map = new Map<string, Song>();
  for (const s of [...listSaved(kv)].reverse()) {
    for (const it of s.data.items) {
      const t = it.title.trim();
      if (it.kind !== 'song' || !t) continue;
      map.set(t, { title: t, sec: it.sec, memo: it.memo });
    }
  }
  return [...map.values()].sort((a, b) => a.title.localeCompare(b.title, 'ja'));
}

export function saveDraft(id: string, data: Setlist, kv = store()) {
  write(kv, K_DRAFT, { id, data });
}

export function loadDraft(kv = store()): { id: string; data: Setlist } | null {
  const v = read<{ id: string; data: Setlist } | null>(kv, K_DRAFT, null);
  return v && v.data && Array.isArray(v.data.items) ? v : null;
}
