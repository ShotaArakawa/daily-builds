// テキストの TAB 譜(掲示板・X・メモ帳に貼れる形)
import { type Score, noteName, stringNames } from './model';

export const cellText = (c: { f: number; t?: string } | null) =>
  !c ? '' : (c.f < 0 ? 'x' : String(c.f)) + (c.t ?? '');

/** 長さに応じて列の横幅(ハイフンの数)を変え、リズムがなんとなく見えるようにする */
function colWidth(d: number, textLen: number): number {
  const pad = d >= 8 ? 4 : d >= 4 ? 3 : d >= 2 ? 2 : 1;
  return textLen + pad;
}

export function toAscii(sc: Score, opts: { perLine?: number; credit?: string } = {}): string {
  const perLine = opts.perLine ?? 4;
  const names = stringNames(sc.tuning);
  const w = Math.max(...names.map((n) => n.length));
  const out: string[] = [];
  if (sc.title) out.push(sc.title + (sc.artist ? ` / ${sc.artist}` : ''));
  out.push(`BPM ${sc.bpm}  ${sc.beats}/4  Tuning: ${sc.tuning.map(noteName).reverse().join(' ')}`);
  out.push('');
  for (let start = 0; start < sc.measures.length; start += perLine) {
    const lines = names.map((n) => n.padEnd(w, ' ') + '|');
    for (const meas of sc.measures.slice(start, start + perLine)) {
      for (const col of meas.cols) {
        const texts = col.n.map(cellText);
        const len = Math.max(1, ...texts.map((t) => t.length));
        const width = colWidth(col.d, len);
        texts.forEach((t, i) => {
          lines[i] += '-' + t.padEnd(width - 1, '-');
        });
      }
      for (let i = 0; i < lines.length; i++) lines[i] += '-|';
    }
    out.push(...lines, '');
  }
  if (opts.credit) out.push(opts.credit);
  return out.join('\n').replace(/\n+$/, '') + '\n';
}
