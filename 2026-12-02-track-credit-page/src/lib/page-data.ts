// 1曲分のページデータ。保存・URL共有・表示すべてこの型を通す。
export interface TrackLink {
  url: string;
  label?: string; // 空ならサービス名を自動表示
}

export interface Credit {
  role: string; // 例: Vocal / Music / Lyrics / Mix / Illust / Movie
  name: string;
  url?: string;
}

export interface PageData {
  title: string;
  artist: string;
  coverUrl?: string;
  releaseDate?: string; // YYYY-MM-DD
  description?: string;
  accent: string; // #RRGGBB
  links: TrackLink[];
  credits: Credit[];
}

export const LIMITS = {
  title: 80,
  artist: 80,
  description: 280,
  url: 500,
  label: 40,
  role: 30,
  name: 60,
  links: 15,
  credits: 30,
} as const;

export const EMPTY_PAGE: PageData = {
  title: "",
  artist: "",
  coverUrl: "",
  releaseDate: "",
  description: "",
  accent: "#7C5CFF",
  links: [{ url: "" }],
  credits: [{ role: "Vocal", name: "" }],
};

const clip = (v: unknown, max: number): string =>
  typeof v === "string" ? v.trim().slice(0, max) : "";

export function isSafeUrl(v: string): boolean {
  try {
    const u = new URL(v);
    return u.protocol === "https:" || u.protocol === "http:";
  } catch {
    return false;
  }
}

const safeUrl = (v: unknown): string | undefined => {
  const s = clip(v, LIMITS.url);
  return s && isSafeUrl(s) ? s : undefined;
};

/**
 * 外部入力(フォーム/API/URL)を安全な PageData に整える。
 * 空リンク・空クレジットは落とし、javascript: などのURLは捨てる。
 */
export function normalizePage(input: unknown): PageData {
  const o = (input && typeof input === "object" ? input : {}) as Record<string, unknown>;
  const accentRaw = clip(o.accent, 7);
  const date = clip(o.releaseDate, 10);

  const links = (Array.isArray(o.links) ? o.links : [])
    .map((l): TrackLink | null => {
      const r = (l ?? {}) as Record<string, unknown>;
      const url = safeUrl(r.url);
      if (!url) return null;
      const label = clip(r.label, LIMITS.label);
      return label ? { url, label } : { url };
    })
    .filter((l): l is TrackLink => l !== null)
    .slice(0, LIMITS.links);

  const credits = (Array.isArray(o.credits) ? o.credits : [])
    .map((c): Credit | null => {
      const r = (c ?? {}) as Record<string, unknown>;
      const name = clip(r.name, LIMITS.name);
      if (!name) return null;
      const url = safeUrl(r.url);
      const credit: Credit = { role: clip(r.role, LIMITS.role), name };
      if (url) credit.url = url;
      return credit;
    })
    .filter((c): c is Credit => c !== null)
    .slice(0, LIMITS.credits);

  return {
    title: clip(o.title, LIMITS.title),
    artist: clip(o.artist, LIMITS.artist),
    coverUrl: safeUrl(o.coverUrl),
    releaseDate: /^\d{4}-\d{2}-\d{2}$/.test(date) ? date : undefined,
    description: clip(o.description, LIMITS.description) || undefined,
    accent: /^#[0-9a-fA-F]{6}$/.test(accentRaw) ? accentRaw : EMPTY_PAGE.accent,
    links,
    credits,
  };
}

export function validatePage(p: PageData): string[] {
  const errors: string[] = [];
  if (!p.title) errors.push("曲名を入力してください");
  if (!p.artist) errors.push("アーティスト名を入力してください");
  if (p.links.length === 0 && p.credits.length === 0)
    errors.push("リンクかクレジットを1つ以上入力してください");
  return errors;
}

// ---- URL共有モード用: JSON を base64url に詰める(DB不要で公開できる) ----

function toBase64Url(bytes: Uint8Array): string {
  let bin = "";
  for (const b of bytes) bin += String.fromCharCode(b);
  return btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function fromBase64Url(s: string): Uint8Array {
  const b64 = s.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((s.length + 3) % 4);
  const bin = atob(b64);
  return Uint8Array.from(bin, (c) => c.charCodeAt(0));
}

// キーを短縮してURLを短くする
export function encodePage(p: PageData): string {
  const compact = {
    t: p.title,
    a: p.artist,
    c: p.coverUrl,
    r: p.releaseDate,
    d: p.description,
    x: p.accent,
    l: p.links.map((l) => (l.label ? [l.url, l.label] : [l.url])),
    k: p.credits.map((c) => (c.url ? [c.role, c.name, c.url] : [c.role, c.name])),
  };
  return toBase64Url(new TextEncoder().encode(JSON.stringify(compact)));
}

export function decodePage(s: string): PageData | null {
  try {
    const j = JSON.parse(new TextDecoder().decode(fromBase64Url(s)));
    const page = normalizePage({
      title: j.t,
      artist: j.a,
      coverUrl: j.c,
      releaseDate: j.r,
      description: j.d,
      accent: j.x,
      links: (j.l ?? []).map((l: string[]) => ({ url: l[0], label: l[1] })),
      credits: (j.k ?? []).map((c: string[]) => ({ role: c[0], name: c[1], url: c[2] })),
    });
    return page.title ? page : null;
  } catch {
    return null;
  }
}
