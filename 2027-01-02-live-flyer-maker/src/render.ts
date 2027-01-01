// 告知画像の描画(Canvas)。テンプレートごとの配色・背景と、サイズに合わせた自動レイアウト
import { dateBig, dateParts, parseActs, priceLines, shortUrl, showTime, timeLine, venueLine, type LiveEvent } from './core/event';
import { SIZES, type SizeId, type TemplateId } from './core/store';
import type { TourRow } from './core/tour';
import { clipLine, wrapLines } from './core/wrap';

export type Img = CanvasImageSource & { width: number; height: number };

export interface RenderOpts {
  size: SizeId;
  template: TemplateId;
  accent: string;
  photo: Img | null;
  photoDim: number;
  logo: Img | null;
  credit: boolean;
}

const SANS = '"Hiragino Sans", "Noto Sans CJK JP", "Noto Sans JP", "Yu Gothic", "Meiryo", system-ui, sans-serif';
const SERIF = '"Hiragino Mincho ProN", "Noto Serif CJK JP", "Noto Serif JP", "Yu Mincho", serif';
export const CREDIT = 'kokuchi.pages.dev で作成';

interface Theme {
  fg: string;
  sub: string;
  accent: string; // 日付などの強調色
  onAccent: string; // 強調色の上に載せる文字色
  line: string;
  overlay: string; // 背景写真に重ねる色(rgb)
  titleFont: string;
  glow: boolean;
  bg(g: CanvasRenderingContext2D, W: number, H: number): void;
  decorate?(g: CanvasRenderingContext2D, W: number, H: number, card: Rect | null): void;
}

interface Rect {
  x: number;
  y: number;
  w: number;
  h: number;
}

function hexRgb(hex: string): [number, number, number] {
  const n = parseInt(hex.slice(1), 16);
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}
const rgba = (hex: string, a: number) => {
  const [r, g, b] = hexRgb(hex);
  return `rgba(${r},${g},${b},${a})`;
};
/** 背景色に対して読みやすい文字色(黒か白) */
export function contrastOn(hex: string): string {
  const [r, g, b] = hexRgb(hex).map((v) => {
    const c = v / 255;
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  });
  const L = 0.2126 * r + 0.7152 * g + 0.0722 * b;
  return L > 0.36 ? '#111111' : '#ffffff';
}

function theme(id: TemplateId, accent: string): Theme {
  const onAccent = contrastOn(accent);
  switch (id) {
    case 'paper': {
      // 白っぽい背景で白のアクセントは見えないので濃い色に
      const a = accent === '#ffffff' ? '#1a1a1a' : accent;
      return {
        fg: '#1b1b1b', sub: '#5b5650', accent: a, onAccent: contrastOn(a), line: 'rgba(0,0,0,0.18)', overlay: '244,239,230',
        titleFont: SERIF, glow: false,
        bg(g, W, H) {
          g.fillStyle = '#f4efe6';
          g.fillRect(0, 0, W, H);
        },
        decorate(g, W, H) {
          const m = Math.min(W, H) * 0.035;
          g.strokeStyle = '#1b1b1b';
          g.lineWidth = Math.max(2, m * 0.08);
          g.strokeRect(m, m, W - m * 2, H - m * 2);
          g.fillStyle = a;
          g.fillRect(m, m, W - m * 2, m * 0.35);
        },
      };
    }
    case 'neon':
      return {
        fg: '#ffffff', sub: '#c8c3e6', accent, onAccent, line: rgba(accent, 0.35), overlay: '7,6,13', titleFont: SANS, glow: true,
        bg(g, W, H) {
          g.fillStyle = '#07060d';
          g.fillRect(0, 0, W, H);
          const step = Math.min(W, H) / 14;
          g.strokeStyle = rgba(accent, 0.09);
          g.lineWidth = 1.5;
          for (let x = step / 2; x < W; x += step) {
            g.beginPath();
            g.moveTo(x, 0);
            g.lineTo(x, H);
            g.stroke();
          }
          for (let y = step / 2; y < H; y += step) {
            g.beginPath();
            g.moveTo(0, y);
            g.lineTo(W, y);
            g.stroke();
          }
          const r = g.createRadialGradient(W / 2, H, 0, W / 2, H, Math.max(W, H) * 0.8);
          r.addColorStop(0, rgba(accent, 0.28));
          r.addColorStop(1, 'rgba(0,0,0,0)');
          g.fillStyle = r;
          g.fillRect(0, 0, W, H);
        },
      };
    case 'pop': {
      const fg = onAccent;
      const light = fg === '#ffffff';
      return {
        fg, sub: light ? 'rgba(255,255,255,0.82)' : 'rgba(0,0,0,0.72)', accent: light ? '#ffffff' : '#111111', onAccent: accent,
        line: light ? 'rgba(255,255,255,0.35)' : 'rgba(0,0,0,0.25)', overlay: hexRgb(accent).join(','), titleFont: SANS, glow: false,
        bg(g, W, H) {
          g.fillStyle = accent;
          g.fillRect(0, 0, W, H);
          g.save();
          g.fillStyle = light ? 'rgba(255,255,255,0.08)' : 'rgba(0,0,0,0.06)';
          const s = Math.max(W, H) / 12;
          for (let x = -H; x < W + H; x += s * 2) {
            g.beginPath();
            g.moveTo(x, 0);
            g.lineTo(x + s, 0);
            g.lineTo(x + s + H, H);
            g.lineTo(x + H, H);
            g.closePath();
            g.fill();
          }
          g.restore();
        },
      };
    }
    case 'ticket':
      return {
        fg: '#1c1a17', sub: '#5f5a52', accent: accent === '#ffffff' ? '#1c1a17' : accent, onAccent: contrastOn(accent === '#ffffff' ? '#1c1a17' : accent),
        line: 'rgba(0,0,0,0.2)', overlay: '18,18,22', titleFont: SANS, glow: false,
        bg(g, W, H) {
          g.fillStyle = '#16161b';
          g.fillRect(0, 0, W, H);
        },
      };
    case 'stage':
    default:
      return {
        fg: '#ffffff', sub: '#bdbccb', accent, onAccent, line: 'rgba(255,255,255,0.18)', overlay: '11,11,18', titleFont: SANS, glow: false,
        bg(g, W, H) {
          g.fillStyle = '#0b0b12';
          g.fillRect(0, 0, W, H);
          const r = g.createRadialGradient(W * 0.5, -H * 0.1, 0, W * 0.5, -H * 0.1, Math.max(W, H) * 1.0);
          r.addColorStop(0, rgba(accent, 0.45));
          r.addColorStop(0.55, rgba(accent, 0.08));
          r.addColorStop(1, 'rgba(0,0,0,0)');
          g.fillStyle = r;
          g.fillRect(0, 0, W, H);
        },
      };
  }
}

interface Block {
  h: number;
  gap: number; // この塊の前の余白
  ok?: boolean; // false なら横幅に収まっていない(倍率を下げてやり直す)
  draw(y: number): void;
}

type Maker = (s: number, r: Rect) => Block | null;

function font(w: number, px: number, fam = SANS) {
  return `${w} ${Math.round(px)}px ${fam}`;
}

function setSpacing(g: CanvasRenderingContext2D, px: number) {
  if ('letterSpacing' in g) (g as unknown as { letterSpacing: string }).letterSpacing = `${px.toFixed(1)}px`;
}

function text(g: CanvasRenderingContext2D, t: Theme, s: string, x: number, y: number, color: string, glow = false) {
  if (glow && t.glow) {
    g.save();
    g.shadowColor = t.accent;
    g.shadowBlur = 24;
    g.fillStyle = color;
    g.fillText(s, x, y);
    g.restore();
  }
  g.fillStyle = color;
  g.fillText(s, x, y);
}

function roundRect(g: CanvasRenderingContext2D, x: number, y: number, w: number, h: number, r: number) {
  g.beginPath();
  g.moveTo(x + r, y);
  g.arcTo(x + w, y, x + w, y + h, r);
  g.arcTo(x + w, y + h, x, y + h, r);
  g.arcTo(x, y + h, x, y, r);
  g.arcTo(x, y, x + w, y, r);
  g.closePath();
}

/** 公演1件の各ブロック(描画位置は後で決まる) */
function makers(g: CanvasRenderingContext2D, t: Theme, e: LiveEvent) {
  const measure = (s: string) => g.measureText(s).width;
  const acts = parseActs(e.acts, e.me);
  const d = dateBig(e.date);

  const label: Maker = (s, r) => {
    const px = 30 * s;
    return {
      h: px,
      gap: 0,
      draw(y) {
        g.font = font(800, px);
        setSpacing(g, px * 0.35);
        g.textBaseline = 'top';
        text(g, t, 'LIVE INFORMATION', r.x, y, t.accent, true);
        setSpacing(g, 0);
      },
    };
  };

  const title: Maker = (s, r) => {
    if (!e.title.trim()) return null;
    const px = 78 * s;
    g.font = font(900, px, t.titleFont);
    const lines = wrapLines(measure, e.title.trim(), r.w, 2);
    const lh = px * 1.18;
    return {
      h: lh * lines.length - px * 0.18,
      gap: 22 * s,
      ok: wrapLines(measure, e.title.trim(), r.w).length <= 2,
      draw(y) {
        g.font = font(900, px, t.titleFont);
        g.textBaseline = 'top';
        lines.forEach((l, i) => text(g, t, l, r.x, y + i * lh, t.fg, true));
      },
    };
  };

  const date: Maker = (s, r) => {
    const big = 210 * s;
    const small = 40 * s;
    g.font = font(900, big);
    setSpacing(g, -big * 0.02);
    let mdW = measure(d.md);
    setSpacing(g, 0);
    let px = big;
    const room = r.w - small * 3.4;
    if (mdW > room) {
      px = (big * room) / mdW;
      mdW = room;
    }
    return {
      h: px * 0.78,
      gap: 30 * s,
      draw(y) {
        g.textBaseline = 'alphabetic';
        g.font = font(900, px);
        setSpacing(g, -px * 0.02);
        const base = y + px * 0.78;
        if (t.glow) {
          g.save();
          g.shadowColor = t.accent;
          g.shadowBlur = 40;
          g.strokeStyle = t.accent;
          g.lineWidth = px * 0.035;
          g.strokeText(d.md, r.x, base);
          g.restore();
          g.fillStyle = '#ffffff';
          g.fillText(d.md, r.x, base);
        } else text(g, t, d.md, r.x, base, t.accent);
        setSpacing(g, 0);
        const sx = r.x + mdW + small * 0.6;
        g.font = font(800, small);
        setSpacing(g, small * 0.12);
        text(g, t, d.dow, sx, base, t.fg);
        g.font = font(600, small * 0.78);
        text(g, t, d.year, sx, base - small * 1.25, t.sub);
        setSpacing(g, 0);
      },
    };
  };

  const venue: Maker = (s, r) => {
    const v = venueLine(e);
    if (!v) return null;
    const px = 52 * s;
    g.font = font(800, px);
    const lines = wrapLines(measure, '@ ' + v, r.w, 2);
    const lh = px * 1.22;
    return {
      h: lh * lines.length - px * 0.22,
      gap: 30 * s,
      ok: wrapLines(measure, '@ ' + v, r.w).length <= 2,
      draw(y) {
        g.font = font(800, px);
        g.textBaseline = 'top';
        lines.forEach((l, i) => text(g, t, l, r.x, y + i * lh, t.fg));
      },
    };
  };

  const time: Maker = (s, r) => {
    const tl = timeLine(e);
    if (!tl) return null;
    const px = 42 * s;
    g.font = font(700, px);
    return {
      h: px,
      gap: 20 * s,
      ok: measure(tl) <= r.w,
      draw(y) {
        g.font = font(700, px);
        g.textBaseline = 'top';
        setSpacing(g, px * 0.04);
        text(g, t, clipLine((x) => g.measureText(x).width, tl, r.w), r.x, y, t.fg);
        setSpacing(g, 0);
      },
    };
  };

  const price: Maker = (s, r) => {
    const p = priceLines(e);
    if (!p.main && !p.drink) return null;
    const px = 40 * s;
    const full = [p.main, p.drink].filter(Boolean).join('  ');
    g.font = font(700, px);
    const two = measure(full) > r.w;
    return {
      h: two ? px * 2.25 : px,
      gap: 14 * s,
      ok: measure(p.main) <= r.w,
      draw(y) {
        g.font = font(700, px);
        g.textBaseline = 'top';
        if (!two) {
          text(g, t, p.main, r.x, y, t.fg);
          if (p.drink) text(g, t, p.drink, r.x + (p.main ? measure(p.main + '  ') : 0), y, t.sub);
        } else {
          text(g, t, clipLine(measure, p.main, r.w), r.x, y, t.fg);
          text(g, t, p.drink, r.x, y + px * 1.25, t.sub);
        }
      },
    };
  };

  const actList: Maker = (s, r) => {
    if (!acts.length) return null;
    const px = (acts.length > 8 ? 36 : 44) * s;
    const lh = px * 1.55;
    const head = 28 * s;
    g.font = font(800, px);
    const timeW = acts.some((a) => a.time) ? measure('00:00') + px * 0.6 : 0;
    const cols = acts.length > 6 && r.w > 760 * s ? 2 : 1;
    const perCol = Math.ceil(acts.length / cols);
    const colW = (r.w - (cols - 1) * 30 * s) / cols;
    const widest = Math.max(...acts.map((a) => measure(a.name) + (a.mine ? px * 0.4 : 0)));
    return {
      h: head * 1.9 + perCol * lh,
      gap: 40 * s,
      // 長い名前が1つだけなら「…」で切る。全体の倍率を下げるのは 7 割以上の幅が足りないとき
      ok: widest <= (colW - timeW) * 1.3,
      draw(y) {
        g.textBaseline = 'top';
        g.font = font(800, head);
        setSpacing(g, head * 0.35);
        text(g, t, 'ACT', r.x, y, t.accent, true);
        setSpacing(g, 0);
        g.strokeStyle = t.line;
        g.lineWidth = Math.max(1.5, 2 * s);
        g.beginPath();
        g.moveTo(r.x + head * 3, y + head / 2);
        g.lineTo(r.x + r.w, y + head / 2);
        g.stroke();
        const y0 = y + head * 1.9;
        acts.forEach((a, i) => {
          const c = Math.floor(i / perCol);
          const x = r.x + c * (colW + 30 * s);
          const yy = y0 + (i % perCol) * lh;
          if (a.mine) {
            g.fillStyle = t.accent;
            roundRect(g, x - px * 0.3, yy - px * 0.2, colW + px * 0.3, px * 1.4, px * 0.25);
            g.fill();
          }
          const fg = a.mine ? t.onAccent : t.fg;
          const sub = a.mine ? t.onAccent : t.sub;
          if (a.time) {
            g.font = font(600, px * 0.86);
            g.fillStyle = sub;
            g.fillText(showTime(a.time), x, yy + px * 0.1);
          }
          g.font = font(800, px);
          g.fillStyle = fg;
          g.fillText(clipLine(measure, a.name, colW - timeW - (a.mine ? px * 0.4 : 0)), x + timeW, yy);
        });
      },
    };
  };

  const ticket: Maker = (s, r) => {
    const url = e.ticketUrl ? shortUrl(e.ticketUrl) : '';
    const note = e.ticketNote.trim();
    if (!url && !note) return null;
    const px = 32 * s;
    g.font = font(600, px);
    const need = Math.max(url ? measure('TICKET ' + url) : 0, note ? measure(note) : 0);
    return {
      h: (url && note ? 2 : 1) * px * 1.35,
      gap: 30 * s,
      ok: need <= r.w * 1.15,
      draw(y) {
        g.textBaseline = 'top';
        let yy = y;
        g.font = font(800, px);
        const lab = 'TICKET ';
        setSpacing(g, px * 0.15);
        text(g, t, lab, r.x, yy, t.accent);
        const lw = g.measureText(lab).width;
        setSpacing(g, 0);
        if (url) {
          g.font = font(600, px);
          text(g, t, clipLine(measure, url, r.w - lw), r.x + lw, yy, t.fg);
          yy += px * 1.35;
        }
        if (note) {
          g.font = font(500, px);
          text(g, t, clipLine(measure, note, r.w - (url ? 0 : lw)), r.x + (url ? 0 : lw), yy, url ? t.sub : t.fg);
        }
      },
    };
  };

  const note: Maker = (s, r) => {
    if (!e.note.trim()) return null;
    const px = 34 * s;
    g.font = font(700, px);
    const lines = wrapLines(measure, e.note.trim(), r.w, 2);
    return {
      h: lines.length * px * 1.3,
      gap: 24 * s,
      draw(y) {
        g.font = font(700, px);
        g.textBaseline = 'top';
        lines.forEach((l, i) => text(g, t, l, r.x, y + i * px * 1.3, t.accent));
      },
    };
  };

  return { label, title, date, venue, time, price, actList, ticket, note };
}

/** 各領域に収まる最大の倍率を探して、上下中央寄せで描く */
function place(regions: { r: Rect; ms: Maker[] }[], s0: number, align: 'center' | 'top' = 'center') {
  let s = s0;
  const build = (ms: Maker[], r: Rect) => ms.map((m) => m(s, r)).filter((b): b is Block => !!b);
  const total = (bs: Block[]) => bs.reduce((a, b, i) => a + b.h + (i ? b.gap : 0), 0);
  for (let k = 0; k < 40; k++) {
    if (
      regions.every(({ r, ms }) => {
        const bs = build(ms, r);
        return total(bs) <= r.h && bs.every((b) => b.ok !== false);
      }) ||
      s < s0 * 0.4
    )
      break;
    s *= 0.95;
  }
  for (const { r, ms } of regions) {
    const bs = build(ms, r);
    const used = total(bs);
    const gaps = bs.slice(1).reduce((a, b) => a + b.gap, 0);
    const spare = r.h - used;
    // 余った高さはまず余白を最大 1.8 倍まで広げ、残りは上下に分ける
    const grow = gaps > 0 ? Math.min(0.8, spare / gaps) : 0;
    const rest = spare - gaps * grow;
    let y = r.y + (align === 'center' ? rest / 2 : 0);
    bs.forEach((b, i) => {
      if (i) y += b.gap * (1 + grow);
      b.draw(y);
      y += b.h;
    });
  }
  return s;
}

function drawCover(g: CanvasRenderingContext2D, img: Img, W: number, H: number) {
  const k = Math.max(W / img.width, H / img.height);
  const w = img.width * k;
  const h = img.height * k;
  g.drawImage(img, (W - w) / 2, (H - h) / 2, w, h);
}

function ticketCard(g: CanvasRenderingContext2D, W: number, H: number, wide: boolean): { card: Rect; stub: Rect } {
  const m = Math.min(W, H) * 0.05;
  const card = { x: m, y: m, w: W - m * 2, h: H - m * 2 };
  const notch = Math.min(W, H) * 0.035;
  // 切り欠きは別のレイヤーで抜いてから重ねる(背景や写真が切り欠きから見えるように)
  const layer = document.createElement('canvas');
  layer.width = W;
  layer.height = H;
  const c = layer.getContext('2d')!;
  c.fillStyle = '#f3ead8';
  roundRect(c, card.x, card.y, card.w, card.h, notch * 0.8);
  c.fill();
  c.globalCompositeOperation = 'destination-out';
  const holes: [number, number][] = [];
  let line: [number, number, number, number];
  let stub: Rect;
  if (wide) {
    const sx = card.x + card.w * 0.7;
    holes.push([sx, card.y], [sx, card.y + card.h]);
    line = [sx, card.y + notch * 1.4, sx, card.y + card.h - notch * 1.4];
    stub = { x: sx, y: card.y, w: card.x + card.w - sx, h: card.h };
    card.w = sx - card.x;
  } else {
    const sy = card.y + card.h * 0.8;
    holes.push([card.x, sy], [card.x + card.w, sy]);
    line = [card.x + notch * 1.4, sy, card.x + card.w - notch * 1.4, sy];
    stub = { x: card.x, y: sy, w: card.w, h: card.y + card.h - sy };
    card.h = sy - card.y;
  }
  for (const [x, y] of holes) {
    c.beginPath();
    c.arc(x, y, notch, 0, Math.PI * 2);
    c.fill();
  }
  g.drawImage(layer, 0, 0);
  g.save();
  g.strokeStyle = 'rgba(0,0,0,0.35)';
  g.lineWidth = 3;
  g.setLineDash([notch * 0.45, notch * 0.45]);
  g.beginPath();
  g.moveTo(line[0], line[1]);
  g.lineTo(line[2], line[3]);
  g.stroke();
  g.restore();
  return { card, stub };
}

function footer(g: CanvasRenderingContext2D, t: Theme, o: RenderOpts, W: number, H: number, pad: number, onCard: boolean) {
  const u = Math.min(W, H) / 1080;
  if (o.logo) {
    const max = 120 * u;
    const k = Math.min(max / o.logo.height, (max * 2.4) / o.logo.width);
    const w = o.logo.width * k;
    const h = o.logo.height * k;
    g.drawImage(o.logo, W - pad - w, pad * 0.9, w, h);
  }
  if (o.credit) {
    const px = 24 * u;
    g.font = font(600, px);
    g.textBaseline = 'alphabetic';
    g.fillStyle = onCard ? 'rgba(255,255,255,0.75)' : t.sub;
    g.globalAlpha = 0.85;
    const w = g.measureText(CREDIT).width;
    g.fillText(CREDIT, W - pad * (onCard ? 0.5 : 1) - w, H - (onCard ? pad * 0.32 : o.template === 'paper' ? pad * 0.75 : pad * 0.45));
    g.globalAlpha = 1;
  }
}

function prepare(canvas: HTMLCanvasElement, o: RenderOpts) {
  const { w: W, h: H } = SIZES[o.size];
  canvas.width = W;
  canvas.height = H;
  const g = canvas.getContext('2d')!;
  const t = theme(o.template, o.accent);
  t.bg(g, W, H);
  if (o.photo) {
    drawCover(g, o.photo, W, H);
    g.fillStyle = `rgba(${t.overlay},${o.photoDim})`;
    g.fillRect(0, 0, W, H);
    if (o.template === 'stage' || o.template === 'neon') glowWash(g, W, H, t.accent);
  }
  return { g, t, W, H };
}

function glowWash(g: CanvasRenderingContext2D, W: number, H: number, accent: string) {
  const r = g.createLinearGradient(0, 0, 0, H);
  r.addColorStop(0, rgba(accent, 0.18));
  r.addColorStop(1, 'rgba(0,0,0,0.25)');
  g.fillStyle = r;
  g.fillRect(0, 0, W, H);
}

/** 公演1件の告知画像 */
export function render(canvas: HTMLCanvasElement, e: LiveEvent, o: RenderOpts): void {
  const { g, t, W, H } = prepare(canvas, o);
  const wide = W > H * 1.2;
  const u = Math.min(W, H) / 1080;
  const pad = (wide ? 64 : 84) * u * (W / H > 0.7 ? 1 : 1.1);
  const M = makers(g, t, e);
  const footH = o.credit ? 40 * u : 0;
  const topH = o.logo ? 130 * u : 0;
  const s0 = o.size === 'story' ? 1.2 : o.size === 'portrait' ? 1.08 : wide ? 0.95 : 1;

  if (o.template === 'ticket') {
    const { card, stub } = ticketCard(g, W, H, wide);
    const ip = Math.min(W, H) * 0.05;
    const main = { x: card.x + ip, y: card.y + ip + (o.logo ? topH * 0.8 : 0), w: card.w - ip * 2, h: card.h - ip * 2 - (o.logo ? topH * 0.8 : 0) };
    const st = { x: stub.x + ip * 0.8, y: stub.y + ip * 0.6, w: stub.w - ip * 1.6, h: stub.h - ip * 1.2 };
    const regions = wide
      ? [
          { r: { ...main, w: main.w * 0.52 }, ms: [M.label, M.title, M.date, M.venue, M.time] },
          { r: { ...main, x: main.x + main.w * 0.57, w: main.w * 0.43 }, ms: [M.actList, M.note] },
          { r: st, ms: [M.price, M.ticket] },
        ]
      : [
          { r: main, ms: [M.label, M.title, M.date, M.venue, M.time, M.actList, M.note] },
          { r: st, ms: [M.price, M.ticket] },
        ];
    place(regions, s0 * (wide ? 0.9 : 1));
    footer(g, t, o, W, H, Math.min(W, H) * 0.05, true);
    return;
  }

  t.decorate?.(g, W, H, null);
  const area = { x: pad, y: pad + topH, w: W - pad * 2, h: H - pad * 2 - topH - footH };
  if (wide) {
    const lw = area.w * 0.52;
    place(
      [
        { r: { ...area, w: lw }, ms: [M.label, M.title, M.date, M.venue, M.time, M.price] },
        { r: { ...area, x: area.x + lw + area.w * 0.06, w: area.w * 0.42 }, ms: [M.actList, M.ticket, M.note] },
      ],
      s0,
    );
  } else {
    place([{ r: area, ms: [M.label, M.title, M.date, M.venue, M.time, M.price, M.actList, M.ticket, M.note] }], s0);
  }
  footer(g, t, o, W, H, pad, false);
}

/** ツアー日程まとめ画像(Pro): 全公演の日付・会場・時刻を1枚に */
export function renderTour(canvas: HTMLCanvasElement, base: LiveEvent, rows: TourRow[], o: RenderOpts): void {
  const { g, t, W, H } = prepare(canvas, o);
  t.decorate?.(g, W, H, null);
  const u = Math.min(W, H) / 1080;
  const pad = 80 * u;
  const measure = (s: string) => g.measureText(s).width;
  const topH = o.logo ? 130 * u : 0;
  const area = { x: pad, y: pad + topH, w: W - pad * 2, h: H - pad * 2 - topH - (o.credit ? 40 * u : 0) };
  const onCard = o.template === 'ticket';
  if (onCard) {
    const m = Math.min(W, H) * 0.05;
    g.fillStyle = '#f3ead8';
    roundRect(g, m, m, W - m * 2, H - m * 2, m * 0.5);
    g.fill();
  }

  const headM: Maker = (s, r) => {
    const px = 30 * s;
    const tpx = 76 * s;
    g.font = font(900, tpx, t.titleFont);
    const lines = wrapLines(measure, base.title.trim() || 'TOUR SCHEDULE', r.w, 2);
    return {
      h: px * 1.6 + lines.length * tpx * 1.15,
      gap: 0,
      draw(y) {
        g.textBaseline = 'top';
        g.font = font(800, px);
        setSpacing(g, px * 0.35);
        text(g, t, 'TOUR SCHEDULE', r.x, y, t.accent, true);
        setSpacing(g, 0);
        g.font = font(900, tpx, t.titleFont);
        lines.forEach((l, i) => text(g, t, l, r.x, y + px * 1.6 + i * tpx * 1.15, t.fg, true));
      },
    };
  };
  const rowsM: Maker = (s, r) => {
    const n = rows.length;
    const cols = n > 10 && r.w > 900 * s ? 2 : 1;
    const per = Math.ceil(n / cols);
    const px = (n > 12 ? 34 : 42) * s;
    const lh = px * 1.75;
    const colW = (r.w - (cols - 1) * 40 * s) / cols;
    return {
      h: per * lh,
      gap: 46 * s,
      draw(y) {
        g.textBaseline = 'top';
        rows.forEach((row, i) => {
          const c = Math.floor(i / per);
          const x = r.x + c * (colW + 40 * s);
          const yy = y + (i % per) * lh;
          const p = dateParts(row.date);
          const md = p ? `${p.m}.${p.d}` : '';
          g.font = font(900, px * 1.1);
          text(g, t, md, x, yy - px * 0.08, t.accent);
          g.font = font(700, px * 0.6);
          text(g, t, p ? p.dowEn : '', x + px * 3.3, yy + px * 0.35, t.sub);
          const vx = x + px * 5.7;
          const times = [row.open ? `OPEN ${showTime(row.open)}` : '', row.start ? `START ${showTime(row.start)}` : ''].filter(Boolean).join(' / ');
          g.font = font(600, px * 0.62);
          const tw = times ? measure(times) : 0;
          const showTimes = times && colW - (vx - x) - tw > px * 4;
          g.font = font(800, px);
          text(g, t, clipLine(measure, row.venue, colW - (vx - x) - (showTimes ? tw + px * 0.6 : 0)), vx, yy, t.fg);
          if (showTimes) {
            g.font = font(600, px * 0.62);
            text(g, t, times, x + colW - tw, yy + px * 0.3, t.sub);
          }
          g.strokeStyle = t.line;
          g.lineWidth = 1.5;
          g.beginPath();
          g.moveTo(x, yy + lh - px * 0.4);
          g.lineTo(x + colW, yy + lh - px * 0.4);
          g.stroke();
        });
      },
    };
  };
  const M = makers(g, t, base);
  place([{ r: area, ms: [headM, rowsM, M.price, M.ticket] }], o.size === 'story' ? 1.15 : 1);
  footer(g, t, o, W, H, pad, false);
}
