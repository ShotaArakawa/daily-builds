// 音数つき歌詞のテキスト/CSV 書き出し
import type { Analysis } from './analyze';

export function toText(a: Analysis, title = ''): string {
  const out: string[] = [];
  if (title) out.push(`# ${title}`, '');
  for (const l of a.lines) {
    if (l.type !== 'lyric') {
      out.push(l.text);
      continue;
    }
    const count = `${l.approx ? '約' : ''}${l.count}${l.unknown ? '+?' : ''}`;
    const tgt = l.target !== undefined ? ` / メロ${l.target}${l.diff ? (l.diff > 0 ? ` (+${l.diff})` : ` (${l.diff})`) : ' ✓'}` : '';
    const rhyme = l.rhyme ? ` 韻${l.rhyme}` : '';
    out.push(`${l.text}　［${count}音${tgt}${rhyme}］`);
  }
  out.push('', `合計 ${a.totalCount} 音 / ${a.lyricLines} 行 — 音数カウント オトカズ https://otokazu-dzs.pages.dev/`);
  return out.join('\n');
}

const q = (s: string | number) => {
  const v = String(s);
  return /[",\n]/.test(v) ? `"${v.replace(/"/g, '""')}"` : v;
};

export function toCSV(a: Analysis): string {
  const rows = [['行', '歌詞', 'よみ', '音数', 'メロの音数', '差', '行末の母音', '韻'].join(',')];
  a.lines.forEach((l) => {
    if (l.type !== 'lyric') return;
    const yomi = l.segments.map((s) => (s.kind === 'space' ? ' ' : s.kind === 'punct' ? '' : s.reading ?? (s.kind === 'latin' ? s.surface : '?'))).join('');
    rows.push([l.index + 1, q(l.text), q(yomi), l.count, l.target ?? '', l.diff ?? '', l.rhymeKey, l.rhyme ?? ''].join(','));
  });
  return '\ufeff' + rows.join('\r\n') + '\r\n';
}
