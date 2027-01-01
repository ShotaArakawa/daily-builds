// ライブ1公演ぶんの入力と、その整形(日付・出演者・料金の表記)。DOM に依存しない。

export interface LiveEvent {
  title: string; // イベント名
  date: string; // YYYY-MM-DD(空なら日付未定)
  venue: string; // 会場名
  area: string; // 地名(任意)
  open: string; // HH:MM
  start: string; // HH:MM
  adv: number | null; // 前売
  door: number | null; // 当日
  drink: number | null; // ドリンク代(別途)
  acts: string; // 出演者を1行に1組。「19:00 バンド名」のように時刻を前に付けてもよい
  me: string; // 自分の名前(出演者の中で強調する)
  ticketUrl: string; // 予約URL
  ticketNote: string; // 「取り置きはDMで」など
  note: string; // ひとこと(任意)
}

export interface Act {
  time: string; // "19:40" または ""
  name: string;
  mine: boolean;
}

export const LIMITS = {
  title: 60,
  venue: 40,
  area: 20,
  acts: 600,
  actsLines: 16,
  me: 40,
  ticketUrl: 300,
  ticketNote: 60,
  note: 80,
  price: 100_000,
} as const;

export function emptyEvent(): LiveEvent {
  return { title: '', date: '', venue: '', area: '', open: '', start: '', adv: null, door: null, drink: null, acts: '', me: '', ticketUrl: '', ticketNote: '', note: '' };
}

/** 初回に入っている例(日付は「今日から3週間後の土曜」) */
export function sampleEvent(today = new Date()): LiveEvent {
  const d = new Date(today.getFullYear(), today.getMonth(), today.getDate() + 21);
  d.setDate(d.getDate() + ((6 - d.getDay() + 7) % 7));
  return {
    title: 'NIGHT CIRCUIT vol.7',
    date: ymd(d),
    venue: 'LIVE HOUSE BASEMENT',
    area: '下北沢',
    open: '18:30',
    start: '19:00',
    adv: 2500,
    door: 3000,
    drink: 600,
    acts: '19:00 ハルカゼ\n19:40 the sleepwalkers\n20:20 ミナモ\n21:00 NEON TAPE',
    me: 'ミナモ',
    ticketUrl: 'https://example.com/ticket',
    ticketNote: '取り置きは DM でも受付中',
    note: '',
  };
}

export function ymd(d: Date): string {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

const DOW_EN = ['SUN', 'MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT'];
const DOW_JA = ['日', '月', '火', '水', '木', '金', '土'];

export interface DateParts {
  y: number;
  m: number;
  d: number;
  dowEn: string;
  dowJa: string;
  dow: number;
}

/** "2027-01-24" → 部品。存在しない日付は null */
export function dateParts(s: string): DateParts | null {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(s);
  if (!m) return null;
  const y = +m[1];
  const mo = +m[2];
  const d = +m[3];
  const dt = new Date(y, mo - 1, d);
  if (dt.getFullYear() !== y || dt.getMonth() !== mo - 1 || dt.getDate() !== d) return null;
  const dow = dt.getDay();
  return { y, m: mo, d, dow, dowEn: DOW_EN[dow], dowJa: DOW_JA[dow] };
}

/** 告知文用: "1/24(日)"。日付なしは "日程未定" */
export function dateJa(s: string): string {
  const p = dateParts(s);
  return p ? `${p.m}/${p.d}(${p.dowJa})` : '日程未定';
}

/** 画像用: "2027.1.24" と "SUN" */
export function dateBig(s: string): { main: string; year: string; md: string; dow: string } {
  const p = dateParts(s);
  if (!p) return { main: 'TBA', year: '', md: 'TBA', dow: '' };
  return { main: `${p.y}.${p.m}.${p.d}`, year: String(p.y), md: `${p.m}.${p.d}`, dow: p.dowEn };
}

const TIME_RE = /^(\d{1,2})[:：](\d{2})$/;

/** "9:5" などの崩れた時刻を "HH:MM" に。直せないものは空 */
export function normTime(s: string): string {
  const m = TIME_RE.exec(s.trim());
  if (!m) return '';
  const h = +m[1];
  const mi = +m[2];
  if (h > 29 || mi > 59) return ''; // 深夜イベントの 25:00 表記は許す
  return `${String(h).padStart(2, '0')}:${String(mi).padStart(2, '0')}`;
}

/** 表示用: "09:00" → "9:00" */
export function showTime(s: string): string {
  return s.replace(/^0(\d)/, '$1');
}

const norm = (s: string) => s.normalize('NFKC').toLowerCase().replace(/\s+/g, '');

/** 出演者の行を解析。時刻は行頭「19:00 名前」「19:00〜 名前」か行末「名前 19:00」 */
export function parseActs(raw: string, me: string): Act[] {
  const mine = norm(me);
  const out: Act[] = [];
  for (const line0 of raw.split(/\r?\n/)) {
    let line = line0.trim().replace(/^[-・*●○◎■□▶▷>]+\s*/, '');
    if (!line) continue;
    let time = '';
    const head = /^(\d{1,2}[:：]\d{2})\s*[〜~\-ー–]?\s*(?:\d{1,2}[:：]\d{2})?\s+(.+)$/.exec(line);
    const tail = /^(.+?)\s+[(（]?(\d{1,2}[:：]\d{2})\s*[〜~\-ー–]?\s*(?:\d{1,2}[:：]\d{2})?[)）]?$/.exec(line);
    if (head && normTime(head[1])) {
      time = normTime(head[1]);
      line = head[2].trim();
    } else if (tail && normTime(tail[2])) {
      time = normTime(tail[2]);
      line = tail[1].trim();
    }
    const name = line.slice(0, 40);
    out.push({ time, name, mine: mine.length > 0 && norm(name) === mine });
    if (out.length >= LIMITS.actsLines) break;
  }
  // 完全一致がなければ部分一致(「ミナモ(弾き語り)」など)
  if (mine && !out.some((a) => a.mine)) {
    const hit = out.find((a) => norm(a.name).includes(mine));
    if (hit) hit.mine = true;
  }
  return out;
}

export function yen(n: number): string {
  return '¥' + Math.round(n).toLocaleString('en-US');
}

/** 画像用の料金: "ADV ¥2,500 / DOOR ¥3,000" と "+1D ¥600"(無いものは省く) */
export function priceLines(e: LiveEvent): { main: string; drink: string } {
  const parts: string[] = [];
  if (e.adv !== null) parts.push(`ADV ${yen(e.adv)}`);
  if (e.door !== null) parts.push(`DOOR ${yen(e.door)}`);
  if (e.adv === 0 && e.door === null) parts.splice(0, parts.length, 'FREE');
  return { main: parts.join(' / '), drink: e.drink ? `+1D ${yen(e.drink)}` : '' };
}

/** 告知文用: "前売 ¥2,500 / 当日 ¥3,000(+1D ¥600)" */
export function priceJa(e: LiveEvent): string {
  const parts: string[] = [];
  if (e.adv !== null) parts.push(e.adv === 0 ? '前売 無料' : `前売 ${yen(e.adv)}`);
  if (e.door !== null) parts.push(e.door === 0 ? '当日 無料' : `当日 ${yen(e.door)}`);
  let s = parts.join(' / ');
  if (e.drink) s += `(+1D ${yen(e.drink)})`;
  return s;
}

/** "OPEN 18:30 / START 19:00" */
export function timeLine(e: LiveEvent): string {
  const p: string[] = [];
  if (e.open) p.push(`OPEN ${showTime(e.open)}`);
  if (e.start) p.push(`START ${showTime(e.start)}`);
  return p.join(' / ');
}

export function venueLine(e: LiveEvent): string {
  if (e.area && e.venue && !e.venue.includes(e.area)) return `${e.area} ${e.venue}`;
  return e.venue || e.area;
}

const str = (v: unknown, max: number) => (typeof v === 'string' ? v.slice(0, max) : '');
const price = (v: unknown): number | null => {
  if (v === null || v === '' || v === undefined) return null;
  const n = typeof v === 'number' ? v : Number(String(v).replace(/[,，¥円\s]/g, ''));
  if (!Number.isFinite(n) || n < 0) return null;
  return Math.min(LIMITS.price, Math.round(n));
};

/** 保存データや入力を安全な形にそろえる(壊れた値は空に) */
export function sanitize(o: unknown): LiveEvent {
  const e = emptyEvent();
  if (!o || typeof o !== 'object') return e;
  const r = o as Record<string, unknown>;
  e.title = str(r.title, LIMITS.title);
  e.date = typeof r.date === 'string' && dateParts(r.date) ? r.date : '';
  e.venue = str(r.venue, LIMITS.venue);
  e.area = str(r.area, LIMITS.area);
  e.open = normTime(str(r.open, 5));
  e.start = normTime(str(r.start, 5));
  e.adv = price(r.adv);
  e.door = price(r.door);
  e.drink = price(r.drink);
  e.acts = str(r.acts, LIMITS.acts);
  e.me = str(r.me, LIMITS.me);
  const url = str(r.ticketUrl, LIMITS.ticketUrl).trim();
  e.ticketUrl = /^https?:\/\/\S+$/i.test(url) ? url : '';
  e.ticketNote = str(r.ticketNote, LIMITS.ticketNote);
  e.note = str(r.note, LIMITS.note);
  return e;
}

/** 表示用に URL から https:// を省く */
export function shortUrl(u: string): string {
  return u.replace(/^https?:\/\//i, '').replace(/\/$/, '');
}
