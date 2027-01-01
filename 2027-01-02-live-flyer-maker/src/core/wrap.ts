// Canvas に日本語を折り返して描くための行分け(禁則つき)。measure は文字列の幅を返す関数

// 行頭に来てはいけない文字
const NO_START = new Set('、。，．,.)）]」』】〉》!?！？ーぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮヵヶ々・:;：；〜'.split(''));
// 行末に来てはいけない文字
const NO_END = new Set('(（[「『【〈《'.split(''));

/** 英単語はまとめて1つの塊、それ以外は1文字ずつ */
function tokens(s: string): string[] {
  return s.match(/[A-Za-z0-9'’&.\-]+\s*|\s+|./gu) ?? [];
}

export function wrapLines(measure: (s: string) => number, text: string, maxWidth: number, maxLines = 99): string[] {
  const out: string[] = [];
  for (const para of text.split(/\n/)) {
    let line = '';
    const toks = tokens(para);
    for (let i = 0; i < toks.length; i++) {
      const t = toks[i];
      const next = line + t;
      if (measure(next.trimEnd()) <= maxWidth || line === '') {
        // 1塊だけで幅を超える長い英単語は文字で割る
        if (line === '' && measure(t.trimEnd()) > maxWidth && t.length > 1) {
          let part = '';
          for (const ch of t) {
            if (measure(part + ch) > maxWidth && part) {
              out.push(part);
              part = '';
            }
            part += ch;
          }
          line = part;
        } else line = next;
        continue;
      }
      // 禁則: 行頭禁止文字は前の行に追い込む、行末禁止文字は次の行へ送る
      if (NO_START.has(t[0])) {
        line = next;
        continue;
      }
      let carry = '';
      while (line.length > 1 && NO_END.has(line[line.length - 1])) {
        carry = line[line.length - 1] + carry;
        line = line.slice(0, -1);
      }
      out.push(line.trimEnd());
      line = (carry + t).trimStart();
    }
    out.push(line.trimEnd());
  }
  if (out.length > maxLines) {
    const cut = out.slice(0, maxLines);
    let last = cut[maxLines - 1];
    while (last.length > 0 && measure(last + '…') > maxWidth) last = last.slice(0, -1);
    cut[maxLines - 1] = last + '…';
    return cut;
  }
  return out;
}

/** 1行に収まるよう末尾を「…」で切る */
export function clipLine(measure: (s: string) => number, s: string, maxWidth: number): string {
  if (measure(s) <= maxWidth) return s;
  let t = s;
  while (t.length > 1 && measure(t + '…') > maxWidth) t = t.slice(0, -1);
  return t + '…';
}
