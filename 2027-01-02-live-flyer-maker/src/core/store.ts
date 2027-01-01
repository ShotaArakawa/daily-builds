// 前回の内容を端末に保存(localStorage)。画像(背景写真・ロゴ)は容量を超えたら保存しない
import { sanitize, type LiveEvent } from './event';

export const SIZES = {
  square: { w: 1080, h: 1080, label: '正方形', hint: 'Instagram 投稿・X' },
  portrait: { w: 1080, h: 1350, label: '縦長 4:5', hint: 'Instagram 投稿' },
  story: { w: 1080, h: 1920, label: 'ストーリー 9:16', hint: 'Instagram・TikTok・LINE VOOM' },
  wide: { w: 1200, h: 675, label: '横長 16:9', hint: 'X・Facebook・YouTube' },
} as const;
export type SizeId = keyof typeof SIZES;

export const TEMPLATES = ['stage', 'paper', 'neon', 'pop', 'ticket'] as const;
export type TemplateId = (typeof TEMPLATES)[number];
export const FREE_TEMPLATES: readonly TemplateId[] = ['stage', 'paper'];

export const ACCENTS = ['#ff4d6d', '#ffb703', '#2ec4b6', '#4cc9f0', '#9b5de5', '#f15bb5', '#80ed99', '#ffffff'];

export interface Design {
  size: SizeId;
  template: TemplateId;
  accent: string;
  photoDim: number; // 背景写真の暗さ 0〜0.9
}

export interface Saved {
  event: LiveEvent;
  design: Design;
  tour: string;
}

export const DEFAULT_DESIGN: Design = { size: 'square', template: 'stage', accent: '#ff4d6d', photoDim: 0.55 };

const KEY = 'kokuchi.v1';

export function sanitizeDesign(o: unknown): Design {
  const d = { ...DEFAULT_DESIGN };
  if (!o || typeof o !== 'object') return d;
  const r = o as Record<string, unknown>;
  if (typeof r.size === 'string' && r.size in SIZES) d.size = r.size as SizeId;
  if (typeof r.template === 'string' && (TEMPLATES as readonly string[]).includes(r.template)) d.template = r.template as TemplateId;
  if (typeof r.accent === 'string' && /^#[0-9a-f]{6}$/i.test(r.accent)) d.accent = r.accent.toLowerCase();
  if (typeof r.photoDim === 'number' && Number.isFinite(r.photoDim)) d.photoDim = Math.min(0.9, Math.max(0, r.photoDim));
  return d;
}

export function parseSaved(json: string | null): Saved | null {
  if (!json) return null;
  try {
    const o = JSON.parse(json) as Record<string, unknown>;
    return { event: sanitize(o.event), design: sanitizeDesign(o.design), tour: typeof o.tour === 'string' ? o.tour.slice(0, 3000) : '' };
  } catch {
    return null;
  }
}

export function load(): Saved | null {
  try {
    return parseSaved(localStorage.getItem(KEY));
  } catch {
    return null;
  }
}

export function save(s: Saved): void {
  try {
    localStorage.setItem(KEY, JSON.stringify(s));
  } catch {
    /* 保存できない環境(プライベートモード等)では何もしない */
  }
}

/** 画像(data URL)は別のキーに。入りきらなければ false */
export function saveImage(kind: 'photo' | 'logo', dataUrl: string | null): boolean {
  try {
    if (dataUrl) localStorage.setItem(`${KEY}.${kind}`, dataUrl);
    else localStorage.removeItem(`${KEY}.${kind}`);
    return true;
  } catch {
    try {
      localStorage.removeItem(`${KEY}.${kind}`);
    } catch {
      /* 何もしない */
    }
    return false;
  }
}

export function loadImage(kind: 'photo' | 'logo'): string | null {
  try {
    const v = localStorage.getItem(`${KEY}.${kind}`);
    return v && v.startsWith('data:image/') ? v : null;
  } catch {
    return null;
  }
}

/** 保存用ファイル名: kokuchi-20270124-square.png(記号は省く) */
export function fileName(date: string, size: SizeId, suffix = ''): string {
  const d = date.replace(/-/g, '') || 'tba';
  return `kokuchi-${d}-${size}${suffix ? '-' + suffix.replace(/[^a-z0-9_-]/gi, '') : ''}.png`;
}
