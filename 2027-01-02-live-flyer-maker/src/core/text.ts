// 画像と一緒に投稿する告知文(X・Instagram・LINE)と、X の文字数の数え方
import { dateJa, parseActs, priceJa, showTime, timeLine, venueLine, type LiveEvent } from './event';

export type PostKind = 'x' | 'insta' | 'line';

function actsText(e: LiveEvent, sep: string): { list: string; mine: string } {
  const acts = parseActs(e.acts, e.me);
  const list = acts.map((a) => a.name).join(sep);
  const m = acts.find((a) => a.mine);
  return { list, mine: m && m.time ? `${m.name} は ${showTime(m.time)}〜 の出番です` : '' };
}

/** 告知文を作る。空の項目の行は出さない */
export function buildPost(e: LiveEvent, kind: PostKind): string {
  const L: string[] = [];
  const when = dateJa(e.date);
  const where = venueLine(e);
  const title = e.title.trim();
  const time = timeLine(e);
  const price = priceJa(e);

  if (kind === 'x') {
    L.push('【ライブ告知】');
    L.push([when, where].filter(Boolean).join(' '));
    if (title) L.push(`「${title}」`);
    if (time) L.push(time);
    if (price) L.push(price);
    const a = actsText(e, ' / ');
    if (a.list) L.push(`出演: ${a.list}`);
    if (a.mine) L.push(a.mine);
    if (e.note.trim()) L.push(e.note.trim());
    if (e.ticketUrl) L.push(`ご予約 → ${e.ticketUrl}`);
    else if (e.ticketNote.trim()) L.push(e.ticketNote.trim());
    return L.join('\n');
  }

  if (kind === 'insta') {
    L.push(`📣 ライブ告知 ${when}`);
    L.push('');
    if (title) L.push(`「${title}」`);
    if (where) L.push(`📍 ${where}`);
    if (time) L.push(`🕖 ${time}`);
    if (price) L.push(`🎫 ${price}`);
    const a = actsText(e, '\n');
    if (a.list) {
      L.push('');
      L.push('出演');
      L.push(a.list);
    }
    if (a.mine) L.push('', a.mine);
    if (e.note.trim()) L.push('', e.note.trim());
    L.push('');
    L.push(e.ticketUrl ? 'ご予約はプロフィールのリンクから' : e.ticketNote.trim() || 'ご予約は DM で受付中');
    if (e.ticketUrl && e.ticketNote.trim()) L.push(e.ticketNote.trim());
    L.push('');
    L.push(hashtags(e).join(' '));
    return L.join('\n');
  }

  // LINE(グループ・個別にそのまま送れる形)
  L.push(`ライブのお知らせです!`);
  L.push('');
  L.push(`日時: ${when}${time ? ' ' + time : ''}`);
  if (where) L.push(`場所: ${where}`);
  if (title) L.push(`イベント: ${title}`);
  if (price) L.push(`料金: ${price}`);
  const a = actsText(e, '、');
  if (a.list) L.push(`出演: ${a.list}`);
  if (a.mine) L.push(a.mine);
  if (e.note.trim()) L.push('', e.note.trim());
  L.push('');
  if (e.ticketUrl) L.push(`予約: ${e.ticketUrl}`);
  L.push(e.ticketNote.trim() || 'このトークに返信してもらえれば取り置きします!');
  return L.join('\n');
}

const tag = (s: string) => '#' + s.normalize('NFKC').replace(/[\s#.,、。・!!??'"’()()「」\[\]/\\-]+/g, '');

export function hashtags(e: LiveEvent): string[] {
  const out = ['#ライブ', '#ライブ告知'];
  const add = (s: string) => {
    const t = tag(s);
    if (t.length > 1 && t.length <= 30 && !out.includes(t)) out.push(t);
  };
  if (e.area) add(e.area);
  if (e.venue) add(e.venue);
  if (e.me) add(e.me);
  out.push('#バンド', '#ライブハウス');
  return [...new Set(out)];
}

/**
 * X(旧 Twitter)の重み付き文字数。上限 280(全角は 2、半角は 1、URL は 23)。
 * 公式 twitter-text の範囲表の主要部分だけを実装した簡易版。
 */
export function xWeight(text: string): number {
  let w = 0;
  const urlRe = /https?:\/\/[^\s]+/g;
  const urls = text.match(urlRe) ?? [];
  w += urls.length * 23;
  const rest = text.replace(urlRe, '');
  for (const ch of rest.normalize('NFC')) {
    const c = ch.codePointAt(0)!;
    const light =
      (c >= 0x0000 && c <= 0x10ff) || (c >= 0x2000 && c <= 0x200d) || (c >= 0x2010 && c <= 0x201f) || (c >= 0x2032 && c <= 0x2037);
    w += light ? 1 : 2;
  }
  // 絵文字の異体字セレクタ(U+FE0F)は数えない
  w -= (rest.match(/\uFE0F/g) ?? []).length * 2;
  return w;
}

export const X_LIMIT = 280;
