// 公演の記録(年間収支)。端末内(localStorage)にだけ保存する。
import { calc, normalize, type Inputs } from './calc';

export interface Show {
  id: string;
  /** YYYY-MM-DD */
  date: string;
  title: string;
  inputs: Inputs;
}

export const FREE_SHOW_LIMIT = 3;

export interface YearSummary {
  year: string;
  shows: number;
  net: number;
  perMember: number;
  audience: number;
  avgAudience: number;
  /** 黒字(収支 0 以上)だった公演数 */
  profitable: number;
}

export function parseShows(json: string | null): Show[] {
  if (!json) return [];
  try {
    const a = JSON.parse(json);
    if (!Array.isArray(a)) return [];
    return a
      .filter((s) => s && typeof s === 'object' && /^\d{4}-\d{2}-\d{2}$/.test(String(s.date)))
      .map((s) => ({
        id: String(s.id ?? Math.random().toString(36).slice(2)),
        date: String(s.date),
        title: String(s.title ?? '').slice(0, 60),
        inputs: normalize(s.inputs),
      }));
  } catch {
    return [];
  }
}

/** 年ごとの合計(新しい年から) */
export function summarize(shows: Show[]): YearSummary[] {
  const by = new Map<string, Show[]>();
  for (const s of shows) {
    const y = s.date.slice(0, 4);
    by.set(y, [...(by.get(y) ?? []), s]);
  }
  return [...by.entries()]
    .sort((a, b) => b[0].localeCompare(a[0]))
    .map(([year, list]) => {
      let net = 0;
      let perMember = 0;
      let audience = 0;
      let profitable = 0;
      for (const s of list) {
        const r = calc(s.inputs);
        net += r.net;
        perMember += r.perMember;
        audience += s.inputs.audience;
        if (r.net >= 0) profitable++;
      }
      return { year, shows: list.length, net, perMember, audience, avgAudience: audience / list.length, profitable };
    });
}

function cell(v: string | number): string {
  const s = String(v);
  return /[",\n]/.test(s) ? '"' + s.replace(/"/g, '""') + '"' : s;
}

/** Excel でそのまま開ける CSV(先頭に BOM) */
export function toCsv(shows: Show[]): string {
  const head = ['日付', '公演名', 'チケット代', 'ノルマ枚数', '集客数', 'メンバー数', 'ノルマ不足', 'チャージバック', '出演者ドリンク', '経費', '物販売上', '物販粗利', 'バンド収支', '1人あたり'];
  const rows = [...shows]
    .sort((a, b) => a.date.localeCompare(b.date))
    .map((s) => {
      const r = calc(s.inputs);
      return [s.date, s.title, s.inputs.ticket, s.inputs.quota, s.inputs.audience, s.inputs.members, -r.shortfall, r.back, -r.drinks, -r.costs, r.merchSales, r.merchProfit, r.net, Math.round(r.perMember)];
    });
  return '\ufeff' + [head, ...rows].map((row) => row.map(cell).join(',')).join('\r\n') + '\r\n';
}
