// ツアー一括作成(Pro): 1行1公演の日程表から、公演ごとの LiveEvent を作る
import { normTime, ymd, type LiveEvent } from './event';

export interface TourRow {
  date: string; // YYYY-MM-DD
  venue: string;
  open: string;
  start: string;
  line: number; // 元の行番号(1始まり)
}

export interface TourParse {
  rows: TourRow[];
  errors: { line: number; text: string }[];
}

export const TOUR_MAX = 30;

const DATE_RE = /^(?:(\d{4})\s*[/.\-年]\s*)?(\d{1,2})\s*[/.\-月]\s*(\d{1,2})\s*日?\s*(?:[(（][^)）]{0,4}[)）])?\s*(.*)$/;
const TIME_TAIL = /\s*(?:OPEN|open|開場)?\s*(\d{1,2}[:：]\d{2})\s*(?:[/／\s]\s*(?:START|start|開演)?\s*(\d{1,2}[:：]\d{2}))?\s*$/;

/**
 * 例: 「1/24 下北沢 BASEMENT 18:30/19:00」「2027.2.7(日) 名古屋 CLUB Q 17:30 18:00」
 * カンマ・タブ区切り(日付,会場,OPEN,START)でもよい。
 * 年が無い日付は ref(今日)以降になるように年を決め、前の行より前に戻ったら翌年にする。
 */
export function parseTour(raw: string, ref = new Date()): TourParse {
  const rows: TourRow[] = [];
  const errors: { line: number; text: string }[] = [];
  let prev: Date | null = null;
  const refDay = new Date(ref.getFullYear(), ref.getMonth(), ref.getDate());
  raw.split(/\r?\n/).forEach((text0, i) => {
    const text = text0.normalize('NFKC').trim();
    if (!text || text.startsWith('#')) return;
    if (rows.length >= TOUR_MAX) {
      errors.push({ line: i + 1, text: `${TOUR_MAX}公演までです` });
      return;
    }
    let dateStr = text;
    let fields: string[] | null = null;
    if (/[,\t]/.test(text)) {
      fields = text.split(/\s*[,\t]\s*/);
      dateStr = fields[0] + ' ' + (fields[1] ?? '');
    }
    const m = DATE_RE.exec(dateStr);
    if (!m) {
      errors.push({ line: i + 1, text: '日付が読めません(例: 1/24 会場名 18:30/19:00)' });
      return;
    }
    const mo = +m[2];
    const d = +m[3];
    let y = m[1] ? +m[1] : refDay.getFullYear();
    let dt = new Date(y, mo - 1, d);
    if (dt.getMonth() !== mo - 1 || dt.getDate() !== d) {
      errors.push({ line: i + 1, text: 'ありえない日付です' });
      return;
    }
    if (!m[1]) {
      const floor = prev ?? new Date(refDay.getTime() - 60 * 86400_000);
      while (dt < floor) {
        y += 1;
        dt = new Date(y, mo - 1, d);
      }
    }
    prev = dt;
    let venue: string;
    let open = '';
    let start = '';
    if (fields) {
      venue = (fields[1] ?? '').trim();
      open = normTime(fields[2] ?? '');
      start = normTime(fields[3] ?? '');
    } else {
      venue = m[4];
      const t = TIME_TAIL.exec(venue);
      if (t && normTime(t[1])) {
        open = normTime(t[1]);
        start = t[2] ? normTime(t[2]) : '';
        venue = venue.slice(0, t.index).trim();
      }
    }
    if (!venue) {
      errors.push({ line: i + 1, text: '会場名がありません' });
      return;
    }
    rows.push({ date: ymd(dt), venue: venue.slice(0, 40), open, start, line: i + 1 });
  });
  return { rows, errors };
}

/** 元の公演(出演者・料金・予約など)を引き継いで、日付・会場・時刻だけ差し替える */
export function tourEvents(base: LiveEvent, rows: TourRow[]): LiveEvent[] {
  return rows.map((r) => ({ ...base, date: r.date, venue: r.venue, area: '', open: r.open || base.open, start: r.start || base.start }));
}
