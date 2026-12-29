// 歌詞の保存(端末の localStorage)。無料は3件まで、Pro は無制限。
export interface Saved {
  id: string;
  title: string;
  lyrics: string;
  melody: string;
  updated: number;
}

const KEY = 'otokazu.saves';
export const FREE_LIMIT = 3;

export function loadSaves(store: Pick<Storage, 'getItem'> = localStorage): Saved[] {
  try {
    const a = JSON.parse(store.getItem(KEY) ?? '[]');
    if (!Array.isArray(a)) return [];
    return a
      .filter((x) => x && typeof x.id === 'string' && typeof x.lyrics === 'string')
      .map((x) => ({ id: x.id, title: String(x.title ?? '').slice(0, 80), lyrics: x.lyrics, melody: String(x.melody ?? ''), updated: Number(x.updated) || 0 }))
      .sort((a, b) => b.updated - a.updated);
  } catch {
    return [];
  }
}

export function writeSaves(list: Saved[], store: Pick<Storage, 'setItem'> = localStorage): void {
  try {
    store.setItem(KEY, JSON.stringify(list));
  } catch {
    /* 容量オーバーなどは無視 */
  }
}

/** 保存(同じ id は上書き)。上限なら null */
export function upsert(list: Saved[], item: Omit<Saved, 'updated'>, pro: boolean, now = Date.now()): Saved[] | null {
  const exists = list.some((s) => s.id === item.id);
  if (!exists && !pro && list.length >= FREE_LIMIT) return null;
  const next = list.filter((s) => s.id !== item.id);
  next.unshift({ ...item, updated: now });
  return next;
}

export function newId(): string {
  return Math.random().toString(36).slice(2, 10) + Date.now().toString(36).slice(-4);
}
