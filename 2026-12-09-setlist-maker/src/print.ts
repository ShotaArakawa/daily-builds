// ステージ足元用のセトリ(A4 縦)。曲数に合わせて文字をできるだけ大きくする
import { type Setlist, computeTimeline } from './setlist';

export interface PrintOpts {
  memo: boolean;
  mc: boolean;
  time: boolean;
}

const esc = (s: string) => s.replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!);

/** 曲の行を 1、MC・転換・アンコールの行を 0.5、見出しを 0.6 として、用紙の高さを割り振る */
export function printScale(weights: number[], usable: number, maxRow: number): number {
  const sum = weights.reduce((a, b) => a + b, 0) || 1;
  return Math.min(maxRow, usable / sum);
}

/**
 * mode = 'print' は mm 単位(A4 実寸)、'preview' はプレビュー枠の高さに対する % 単位(cqh)
 */
export function buildPrintSheet(sl: Setlist, opts: PrintOpts, mode: 'print' | 'preview'): string {
  const tl = computeTimeline(sl);
  const rows = tl.rows.filter((r) => r.item.kind === 'song' || r.item.kind === 'encore' || opts.mc);
  const head = [sl.title, sl.artist].filter(Boolean).join(' / ');
  // 用紙 297mm から余白 12mm×2 を引いた高さを、行の重みで分ける
  const H = mode === 'print' ? 297 : 100;
  const unit = mode === 'print' ? 'mm' : 'cqh';
  const usable = H * (273 / 297) * 0.97;
  const weights: number[] = rows.map((r) => (r.item.kind === 'song' ? 1 : 0.5));
  if (head) weights.push(0.6);
  const row = printScale(weights, usable, H * (34 / 297));
  const f = (x: number) => `${(x * row).toFixed(2)}${unit}`;

  const lines = rows.map((r) => {
    const it = r.item;
    const time = opts.time && r.clock ? `<span class="ps-time">${r.clock}</span>` : '';
    if (it.kind === 'encore') {
      return `<div class="ps-row ps-sub" style="height:${f(0.5)};font-size:${f(0.32)}">— ENCORE —${time}</div>`;
    }
    if (it.kind !== 'song') {
      const label = (it.kind === 'mc' ? 'MC' : '転換') + (it.title ? ` ${esc(it.title)}` : '');
      return `<div class="ps-row ps-sub" style="height:${f(0.5)};font-size:${f(0.3)}">${label}${time}</div>`;
    }
    // メモは曲名の下に小さく置き、曲名の幅を削らない
    const hasMemo = opts.memo && !!it.memo;
    const memo = hasMemo ? `<span class="ps-memo" style="font-size:${f(0.22)}">${esc(it.memo)}</span>` : '';
    return `<div class="ps-row" style="height:${f(1)};font-size:${f(hasMemo ? 0.52 : 0.62)}"><span class="ps-no">${r.no}</span><span class="ps-body"><span class="ps-title">${esc(it.title || '(無題)')}</span>${memo}</span>${time}</div>`;
  });
  const header = head ? `<div class="ps-head" style="height:${f(0.6)};font-size:${f(0.28)}">${esc(head)}</div>` : '';
  return header + lines.join('');
}
