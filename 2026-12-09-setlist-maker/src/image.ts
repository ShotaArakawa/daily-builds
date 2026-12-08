// SNS 投稿用のセトリ画像(1080×1350 の縦長)を canvas で描く
import { type Setlist, computeTimeline } from './setlist';

export interface Theme {
  id: string;
  name: string;
  pro: boolean;
  bg: string[];
  fg: string;
  sub: string;
  accent: string;
  line: string;
}

export const THEMES: Theme[] = [
  { id: 'night', name: 'ナイト', pro: false, bg: ['#121018', '#221a33'], fg: '#f6f2ff', sub: '#a99fc6', accent: '#ff5d8f', line: '#3a3150' },
  { id: 'paper', name: 'ペーパー', pro: false, bg: ['#f7f3ea', '#efe8d8'], fg: '#1f1b16', sub: '#7a6f60', accent: '#c2410c', line: '#d9cfbb' },
  { id: 'neon', name: 'ネオン', pro: true, bg: ['#04121a', '#0b2530'], fg: '#e7fdff', sub: '#7fb8c4', accent: '#22e3ff', line: '#174250' },
  { id: 'sakura', name: 'さくら', pro: true, bg: ['#fff1f4', '#ffe0e8'], fg: '#3b1d2a', sub: '#9c6b7e', accent: '#e8457a', line: '#f6c3d2' },
  { id: 'mono', name: 'モノクロ', pro: true, bg: ['#ffffff', '#ffffff'], fg: '#000000', sub: '#555555', accent: '#000000', line: '#dddddd' },
];

export const W = 1080;
export const H = 1350;
const PAD = 84;
const FONT = `'Hiragino Sans','Noto Sans JP','Yu Gothic',system-ui,sans-serif`;

/** 曲リスト部分の行の高さと文字サイズ。行が多いほど小さく、最大 64px */
export function fitRows(rowCount: number, areaHeight: number): { lineH: number; font: number } {
  const n = Math.max(1, rowCount);
  const lineH = Math.min(84, areaHeight / n);
  return { lineH, font: Math.max(18, Math.floor(lineH * 0.62)) };
}

function ellipsize(ctx: CanvasRenderingContext2D, text: string, maxW: number): string {
  if (ctx.measureText(text).width <= maxW) return text;
  let t = text;
  while (t.length > 1 && ctx.measureText(t + '…').width > maxW) t = t.slice(0, -1);
  return t + '…';
}

export function drawSetlist(canvas: HTMLCanvasElement, sl: Setlist, theme: Theme, opts: { watermark: boolean; mc: boolean }) {
  canvas.width = W;
  canvas.height = H;
  const ctx = canvas.getContext('2d')!;
  const g = ctx.createLinearGradient(0, 0, W, H);
  g.addColorStop(0, theme.bg[0]);
  g.addColorStop(1, theme.bg[1]);
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, W, H);
  ctx.textBaseline = 'alphabetic';

  let y = PAD + 20;
  ctx.fillStyle = theme.accent;
  ctx.font = `800 30px ${FONT}`;
  ctx.fillText('SETLIST', PAD, y);
  y += 64;
  ctx.fillStyle = theme.fg;
  ctx.font = `800 52px ${FONT}`;
  ctx.fillText(ellipsize(ctx, sl.title || 'セットリスト', W - PAD * 2), PAD, y);
  const sub = [sl.artist, sl.date ? sl.date.replace(/-/g, '.') : '', sl.venue].filter(Boolean).join('  /  ');
  if (sub) {
    y += 48;
    ctx.fillStyle = theme.sub;
    ctx.font = `500 30px ${FONT}`;
    ctx.fillText(ellipsize(ctx, sub, W - PAD * 2), PAD, y);
  }
  y += 34;
  ctx.fillStyle = theme.accent;
  ctx.fillRect(PAD, y, 120, 6);
  y += 40;

  const tl = computeTimeline(sl);
  const rows = tl.rows.filter((r) => r.item.kind === 'song' || r.item.kind === 'encore' || (opts.mc && r.item.kind !== 'change'));
  const bottom = H - PAD - (opts.watermark ? 40 : 0);
  const { lineH, font } = fitRows(rows.length, bottom - y);
  const noW = font * 2.6;
  for (const r of rows) {
    const base = y + lineH * 0.72;
    const it = r.item;
    if (it.kind === 'encore') {
      ctx.fillStyle = theme.accent;
      ctx.font = `800 ${Math.round(font * 0.8)}px ${FONT}`;
      ctx.fillText('— ENCORE —', PAD, base);
    } else if (it.kind === 'song') {
      ctx.fillStyle = theme.accent;
      ctx.font = `800 ${Math.round(font * 0.78)}px ${FONT}`;
      ctx.fillText(r.no, PAD, base);
      ctx.fillStyle = theme.fg;
      ctx.font = `700 ${font}px ${FONT}`;
      ctx.fillText(ellipsize(ctx, it.title || '(無題)', W - PAD * 2 - noW), PAD + noW, base);
    } else {
      ctx.fillStyle = theme.sub;
      ctx.font = `500 ${Math.round(font * 0.7)}px ${FONT}`;
      ctx.fillText(ellipsize(ctx, `${it.kind === 'mc' ? 'MC' : ''}${it.title ? ' ' + it.title : ''}`, W - PAD * 2 - noW), PAD + noW, base);
    }
    y += lineH;
    ctx.fillStyle = theme.line;
    ctx.fillRect(PAD, y - 1, W - PAD * 2, 1);
  }

  if (opts.watermark) {
    ctx.fillStyle = theme.sub;
    ctx.font = `500 24px ${FONT}`;
    ctx.textAlign = 'right';
    ctx.fillText('setori.pages.dev でセトリ作成', W - PAD, H - PAD + 20);
    ctx.textAlign = 'left';
  }
}
