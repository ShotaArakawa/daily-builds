// TAB譜を SVG 文字列にする(画面表示・PNG/PDF 書き出しで共通)
import { type Pos, type Score, measureFill, noteName, stringNames } from './model';
import { cellText } from './ascii';

export interface Theme {
  bg: string;
  ink: string;
  line: string;
  sub: string;
  accent: string;
  cursor: string;
  warn: string;
}

export const PRINT_THEME: Theme = {
  bg: '#ffffff',
  ink: '#111418',
  line: '#8a929c',
  sub: '#5d6670',
  accent: '#1f6feb',
  cursor: 'rgba(31,111,235,0.18)',
  warn: '#d1242f',
};

export interface RenderOpts {
  width: number;
  theme?: Theme;
  cursor?: Pos | null;
  playing?: { m: number; c: number } | null;
  credit?: string;
  showHeader?: boolean;
}

export interface ColBox {
  m: number;
  c: number;
  x: number; // 列の中心
  w: number;
  top: number; // 1弦の y
  gap: number;
}

export interface Rendered {
  svg: string;
  width: number;
  height: number;
  boxes: ColBox[];
  rows: number[][]; // 行ごとの小節番号
}

const GAP = 14;
const PAD = 24;
const PREFIX = 34;
const LEAD = 12;
const TAIL = 6;
const RHYTHM = 34;
const ROW_GAP = 26;

export const colWeight = (d: number) => 18 + Math.sqrt(d) * 9;
export const measureNatural = (sc: Score, m: number) =>
  LEAD + TAIL + sc.measures[m].cols.reduce((a, c) => a + colWeight(c.d), 0);

/** 小節を行に詰める(横幅に入るだけ、最低1小節) */
export function packRows(sc: Score, width: number): number[][] {
  const avail = width - PAD * 2 - PREFIX;
  const rows: number[][] = [];
  let cur: number[] = [];
  let used = 0;
  sc.measures.forEach((_, m) => {
    const w = measureNatural(sc, m);
    if (cur.length && used + w > avail) {
      rows.push(cur);
      cur = [];
      used = 0;
    }
    cur.push(m);
    used += w;
  });
  if (cur.length) rows.push(cur);
  return rows;
}

const esc = (s: string) => s.replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
const baseDur = (d: number) => ({ 12: 8, 6: 4, 3: 2 })[d] ?? d;
const isDotted = (d: number) => d === 12 || d === 6 || d === 3;
const flags = (d: number) => (d <= 1 ? 2 : d <= 2 ? 1 : 0);

export function renderSvg(sc: Score, o: RenderOpts): Rendered {
  const th = o.theme ?? PRINT_THEME;
  const W = Math.max(320, Math.round(o.width));
  const n = sc.tuning.length;
  const names = stringNames(sc.tuning);
  const avail = W - PAD * 2 - PREFIX;
  const rows = packRows(sc, W);
  const parts: string[] = [];
  const boxes: ColBox[] = [];
  const font = `font-family="system-ui,-apple-system,'Hiragino Sans','Noto Sans JP',sans-serif"`;
  let y = PAD;

  if (o.showHeader !== false) {
    if (sc.title) {
      parts.push(`<text x="${W / 2}" y="${y + 18}" text-anchor="middle" font-size="22" font-weight="700" fill="${th.ink}">${esc(sc.title)}</text>`);
      y += 30;
    }
    if (sc.artist) {
      parts.push(`<text x="${W / 2}" y="${y + 12}" text-anchor="middle" font-size="13" fill="${th.sub}">${esc(sc.artist)}</text>`);
      y += 20;
    }
    const tun = sc.tuning.map(noteName).reverse().join(' ');
    parts.push(`<text x="${PAD}" y="${y + 14}" font-size="12" xml:space="preserve" fill="${th.sub}">♩=${sc.bpm}  ·  ${sc.beats}/4  ·  Tuning: ${esc(tun)}</text>`);
    y += 30;
  }

  rows.forEach((row, ri) => {
    const top = y + 14;
    const bottom = top + (n - 1) * GAP;
    const natural = row.reduce((a, m) => a + measureNatural(sc, m), 0);
    const isLast = ri === rows.length - 1;
    const scale = natural > avail || !isLast || natural > avail * 0.6 ? avail / natural : 1;
    const x0 = PAD + PREFIX;

    // 左端: 弦名と TAB
    names.forEach((nm, i) => {
      parts.push(`<text x="${PAD + 4}" y="${top + i * GAP + 4}" font-size="10" fill="${th.sub}">${esc(nm)}</text>`);
    });
    const mid = (top + bottom) / 2;
    ['T', 'A', 'B'].forEach((ch, k) => {
      parts.push(`<text x="${PAD + 22}" y="${mid - 10 + k * 11 + 4}" font-size="11" font-weight="800" text-anchor="middle" fill="${th.ink}">${ch}</text>`);
    });

    // 先に列の位置を全部決める(奏法の線を次の列までつなぐため)
    type Slot = { m: number; c: number; x: number; w: number };
    const slots: Slot[] = [];
    const bars: number[] = [x0];
    let x = x0;
    for (const m of row) {
      let cx = x + LEAD * scale;
      sc.measures[m].cols.forEach((col, c) => {
        const w = colWeight(col.d) * scale;
        slots.push({ m, c, x: cx + w / 2, w });
        cx += w;
      });
      x += measureNatural(sc, m) * scale;
      bars.push(x);
    }
    const rowEnd = x;

    // 再生中・カーソルの帯(線より下に描く)
    for (const sl of slots) {
      if (o.playing && o.playing.m === sl.m && o.playing.c === sl.c) {
        parts.push(`<rect x="${sl.x - sl.w / 2}" y="${top - 10}" width="${sl.w}" height="${bottom - top + 20}" fill="${th.cursor}" rx="3"/>`);
      }
      if (o.cursor && o.cursor.m === sl.m && o.cursor.c === sl.c) {
        parts.push(`<rect x="${sl.x - sl.w / 2}" y="${top - 10}" width="${sl.w}" height="${bottom - top + 20}" fill="${th.cursor}" opacity="0.55" rx="3"/>`);
        parts.push(`<rect class="cur" x="${sl.x - 10}" y="${top + o.cursor.s * GAP - 8}" width="20" height="16" fill="none" stroke="${th.accent}" stroke-width="2" rx="3"/>`);
      }
    }

    // 弦と小節線
    for (let i = 0; i < n; i++) {
      parts.push(`<line x1="${x0}" y1="${top + i * GAP}" x2="${rowEnd}" y2="${top + i * GAP}" stroke="${th.line}" stroke-width="1"/>`);
    }
    bars.forEach((bx, k) => {
      const end = k === bars.length - 1 && row[row.length - 1] === sc.measures.length - 1;
      parts.push(`<line x1="${bx}" y1="${top}" x2="${bx}" y2="${bottom}" stroke="${th.ink}" stroke-width="${end ? 3 : 1.2}"/>`);
    });
    row.forEach((m, k) => {
      const { used, cap } = measureFill(sc, m);
      const ok = used === cap;
      parts.push(`<text x="${bars[k] + 2}" y="${top - 8}" font-size="9" fill="${ok ? th.sub : th.warn}">${m + 1}${ok ? '' : used < cap ? ' ・拍が足りません' : ' ・拍が多すぎます'}</text>`);
    });

    // 音符(フレット番号)と奏法
    slots.forEach((sl, k) => {
      const col = sc.measures[sl.m].cols[sl.c];
      const next = slots[k + 1];
      col.n.forEach((cell, s) => {
        if (!cell) return;
        const cy = top + s * GAP;
        const t = cellText({ f: cell.f });
        const tw = t.length * 7 + 4;
        parts.push(`<rect x="${sl.x - tw / 2}" y="${cy - 6}" width="${tw}" height="12" fill="${th.bg}"/>`);
        parts.push(`<text x="${sl.x}" y="${cy + 4}" font-size="12" font-weight="600" text-anchor="middle" fill="${th.ink}">${t}</text>`);
        if (!cell.t) return;
        const nx = next && next.m >= 0 ? next.x : sl.x + 18;
        const midx = (sl.x + nx) / 2;
        if (cell.t === 'h' || cell.t === 'p') {
          parts.push(`<path d="M${sl.x + 4} ${cy - 8} Q${midx} ${cy - 16} ${nx - 4} ${cy - 8}" fill="none" stroke="${th.sub}" stroke-width="1"/>`);
          parts.push(`<text x="${midx}" y="${cy - 14}" font-size="9" text-anchor="middle" fill="${th.sub}">${cell.t.toUpperCase()}</text>`);
        } else if (cell.t === '/' || cell.t === '\\') {
          const up = cell.t === '/';
          parts.push(`<line x1="${sl.x + tw / 2 + 1}" y1="${cy + (up ? 4 : -4)}" x2="${nx - 7}" y2="${cy + (up ? -4 : 4)}" stroke="${th.ink}" stroke-width="1.2"/>`);
        } else if (cell.t === 'b') {
          const bx = sl.x + tw / 2;
          parts.push(`<path d="M${bx} ${cy} Q${bx + 9} ${cy} ${bx + 9} ${cy - 11}" fill="none" stroke="${th.ink}" stroke-width="1.2"/>`);
          parts.push(`<path d="M${bx + 6} ${cy - 8} L${bx + 9} ${cy - 12} L${bx + 12} ${cy - 8}" fill="none" stroke="${th.ink}" stroke-width="1.2"/>`);
        } else if (cell.t === '~') {
          const bx = sl.x - 8;
          parts.push(`<path d="M${bx} ${cy - 11} q2 -3 4 0 t4 0 t4 0 t4 0" fill="none" stroke="${th.ink}" stroke-width="1.2"/>`);
        }
      });
    });

    // リズム(弦の下に符幹・旗・連桁)
    const sy = bottom + 9;
    const groups: Slot[][] = [];
    let pos = 0;
    let lastM = -1;
    let group: Slot[] = [];
    let groupBeat = -1;
    const flush = () => {
      if (group.length) groups.push(group);
      group = [];
    };
    for (const sl of slots) {
      if (sl.m !== lastM) {
        pos = 0;
        lastM = sl.m;
        flush();
      }
      const col = sc.measures[sl.m].cols[sl.c];
      const has = col.n.some((c) => c);
      const beat = Math.floor(pos / 4);
      if (!has) {
        flush();
        // 休符: 小さな記号
        const rx = sl.x;
        if (col.d >= 8) parts.push(`<rect x="${rx - 5}" y="${sy + 6}" width="10" height="4" fill="${th.ink}"/>`);
        else if (col.d >= 4) parts.push(`<path d="M${rx - 2} ${sy + 2} l4 5 l-4 4 l4 5" fill="none" stroke="${th.ink}" stroke-width="1.4"/>`);
        else parts.push(`<path d="M${rx - 3} ${sy + 6} q3 2 6 -2 l-4 12" fill="none" stroke="${th.ink}" stroke-width="1.3"/>${flags(col.d) > 1 ? `<path d="M${rx - 4} ${sy + 11} q3 2 6 -2" fill="none" stroke="${th.ink}" stroke-width="1.3"/>` : ''}`);
      } else {
        const b = baseDur(col.d);
        const len = b >= 8 ? 10 : 18;
        if (b < 16) parts.push(`<line x1="${sl.x}" y1="${sy}" x2="${sl.x}" y2="${sy + len}" stroke="${th.ink}" stroke-width="1.2"/>`);
        if (isDotted(col.d)) parts.push(`<circle cx="${sl.x + 4}" cy="${sy + len - 2}" r="1.6" fill="${th.ink}"/>`);
        if (b <= 2 && beat === groupBeat && group.length) group.push(sl);
        else {
          flush();
          if (b <= 2) {
            group = [sl];
            groupBeat = beat;
          }
        }
      }
      pos += col.d;
    }
    flush();
    for (const g of groups) {
      const fl = (sl: Slot) => flags(baseDur(sc.measures[sl.m].cols[sl.c].d));
      if (g.length === 1) {
        const sl = g[0];
        for (let f = 0; f < fl(sl); f++) {
          parts.push(`<path d="M${sl.x} ${sy + 18 - f * 5} q6 -2 7 -8" fill="none" stroke="${th.ink}" stroke-width="1.3"/>`);
        }
        continue;
      }
      parts.push(`<line x1="${g[0].x}" y1="${sy + 18}" x2="${g[g.length - 1].x}" y2="${sy + 18}" stroke="${th.ink}" stroke-width="3"/>`);
      // 16分の2本目の桁: 続いている16分どうしをつなぐ。孤立した16分は短い桁
      g.forEach((sl, i) => {
        if (fl(sl) < 2) return;
        const nx = g[i + 1];
        if (nx && fl(nx) >= 2) {
          parts.push(`<line x1="${sl.x}" y1="${sy + 13}" x2="${nx.x}" y2="${sy + 13}" stroke="${th.ink}" stroke-width="3"/>`);
        } else if (!(i > 0 && fl(g[i - 1]) >= 2)) {
          const dir = i === g.length - 1 ? -1 : 1;
          parts.push(`<line x1="${sl.x}" y1="${sy + 13}" x2="${sl.x + dir * 7}" y2="${sy + 13}" stroke="${th.ink}" stroke-width="3"/>`);
        }
      });
    }

    for (const sl of slots) boxes.push({ m: sl.m, c: sl.c, x: sl.x, w: sl.w, top, gap: GAP });
    y = bottom + RHYTHM + ROW_GAP;
  });

  if (o.credit) {
    parts.push(`<text x="${W - PAD}" y="${y}" font-size="11" text-anchor="end" fill="${th.sub}">${esc(o.credit)}</text>`);
    y += 14;
  }
  const H = Math.round(y + PAD / 2);
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${W}" height="${H}" viewBox="0 0 ${W} ${H}" ${font}><rect width="${W}" height="${H}" fill="${th.bg}"/>${parts.join('')}</svg>`;
  return { svg, width: W, height: H, boxes, rows };
}

/** 画面上のクリック位置(SVG 座標)から、列と弦を求める */
export function hitTest(boxes: ColBox[], strings: number, x: number, y: number): Pos | null {
  for (const b of boxes) {
    if (Math.abs(x - b.x) > b.w / 2) continue;
    const s = Math.round((y - b.top) / b.gap);
    if (s >= 0 && s < strings && Math.abs(y - (b.top + s * b.gap)) <= b.gap / 2 + 2) return { m: b.m, c: b.c, s };
    // 弦の少し上下(リズム欄など)をクリックしたら近い弦へ
    if (y > b.top - 16 && y < b.top + (strings - 1) * b.gap + 16) return { m: b.m, c: b.c, s: Math.max(0, Math.min(strings - 1, s)) };
  }
  return null;
}
