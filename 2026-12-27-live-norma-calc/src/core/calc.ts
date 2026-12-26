// ライブ1公演ぶんの収支計算(画面から切り離した純粋な関数だけ)。
// 金額はすべて円の整数で扱い、表示の直前まで丸めない。

export type BackMode = 'none' | 'percent' | 'fixed';

export interface Cost {
  label: string;
  amount: number;
}

export interface Inputs {
  /** チケット代(前売り・ドリンク代別) */
  ticket: number;
  /** ノルマ枚数(0 ならノルマなし) */
  quota: number;
  /** チャージバックの方式 */
  backMode: BackMode;
  /** 何枚目からバックされるか(1 = 1枚目から。ノルマ超過分だけなら ノルマ+1) */
  backFrom: number;
  /** percent: チケット代の何%か / fixed: 1枚あたり何円か */
  backValue: number;
  /** 予想(または実際)の集客数 = 自分たちの扱いで入ったお客さん */
  audience: number;
  /** 出演メンバー数 */
  members: number;
  /** 出演者が払うドリンク代(1人あたり、無ければ 0) */
  memberDrink: number;
  /** 交通費・スタジオ代など、バンドで割り勘する経費 */
  costs: Cost[];
  /** お客さん1人あたりの物販売上の平均 */
  merchPerHead: number;
  /** 物販の原価率(%) */
  merchCostRate: number;
}

export interface Result {
  /** ノルマに届かなかったぶんの支払い */
  shortfall: number;
  /** チャージバック(バンドへの戻り) */
  back: number;
  /** 出演者ドリンク代の合計 */
  drinks: number;
  /** 経費の合計 */
  costs: number;
  /** 物販の粗利(売上 − 原価) */
  merchProfit: number;
  merchSales: number;
  /** バンド全体の収支(+ なら黒字) */
  net: number;
  /** メンバー1人あたり(+ なら受け取り、− なら持ち出し) */
  perMember: number;
}

export const DEFAULT_COSTS: Cost[] = [
  { label: '交通費', amount: 0 },
  { label: 'リハのスタジオ代', amount: 0 },
  { label: '機材・その他', amount: 0 },
];

export const DEFAULTS: Inputs = {
  ticket: 2500,
  quota: 20,
  backMode: 'percent',
  backFrom: 21,
  backValue: 50,
  audience: 12,
  members: 4,
  memberDrink: 600,
  costs: [
    { label: '交通費', amount: 4000 },
    { label: 'リハのスタジオ代', amount: 6000 },
    { label: '機材・その他', amount: 0 },
  ],
  merchPerHead: 300,
  merchCostRate: 40,
};

const LIMITS = {
  money: 10_000_000,
  count: 5000,
};

function num(v: unknown, min: number, max: number, fallback: number): number {
  const n = typeof v === 'number' ? v : Number(v);
  if (!Number.isFinite(n)) return fallback;
  return Math.min(max, Math.max(min, Math.round(n)));
}

/** 画面や共有URLから来た値を安全な範囲に丸める */
export function normalize(raw: Partial<Inputs> | null | undefined): Inputs {
  const r = raw ?? {};
  const d = DEFAULTS;
  const backMode: BackMode = r.backMode === 'none' || r.backMode === 'fixed' || r.backMode === 'percent' ? r.backMode : d.backMode;
  const costs = Array.isArray(r.costs)
    ? r.costs.slice(0, 12).map((c) => ({
        label: String(c?.label ?? '').slice(0, 30),
        amount: num(c?.amount, 0, LIMITS.money, 0),
      }))
    : d.costs.map((c) => ({ ...c }));
  return {
    ticket: num(r.ticket, 0, LIMITS.money, d.ticket),
    quota: num(r.quota, 0, LIMITS.count, d.quota),
    backMode,
    backFrom: num(r.backFrom, 1, LIMITS.count, d.backFrom),
    backValue: num(r.backValue, 0, backMode === 'percent' ? 100 : LIMITS.money, d.backValue),
    audience: num(r.audience, 0, LIMITS.count, d.audience),
    members: num(r.members, 1, 50, d.members),
    memberDrink: num(r.memberDrink, 0, LIMITS.money, d.memberDrink),
    costs,
    merchPerHead: num(r.merchPerHead, 0, LIMITS.money, d.merchPerHead),
    merchCostRate: num(r.merchCostRate, 0, 100, d.merchCostRate),
  };
}

/** 集客数 audience のときのチャージバック額 */
export function backAmount(i: Inputs, audience: number): number {
  if (i.backMode === 'none') return 0;
  const count = Math.max(0, audience - (i.backFrom - 1));
  if (i.backMode === 'percent') return Math.floor((count * i.ticket * i.backValue) / 100);
  return count * i.backValue;
}

export function calc(i: Inputs, audience = i.audience): Result {
  const shortfall = Math.max(0, i.quota - audience) * i.ticket;
  const back = backAmount(i, audience);
  const drinks = i.memberDrink * i.members;
  const costs = i.costs.reduce((s, c) => s + c.amount, 0);
  const merchSales = audience * i.merchPerHead;
  const merchProfit = Math.round(merchSales * (1 - i.merchCostRate / 100));
  const net = back - shortfall - drinks - costs + merchProfit;
  return { shortfall, back, drinks, costs, merchSales, merchProfit, net, perMember: net / i.members };
}

/**
 * 何人呼べば持ち出しがゼロ以上になるか。どれだけ呼んでも赤字なら null。
 * 集客が増えると収支は単調に増える(減らない)ので、上限まで順に調べれば十分。
 */
export function breakEven(i: Inputs, max = LIMITS.count): number | null {
  for (let n = 0; n <= max; n++) {
    if (calc(i, n).net >= 0) return n;
    // ノルマもバック開始も越えたあとは、1人増えるごとの増え方が一定。増えないならこの先も赤字
    if (n >= i.quota && n >= i.backFrom - 1 && perHeadGain(i) <= 0) return null;
  }
  return null;
}

/** ノルマとバック開始を越えたあと、お客さんが1人増えるごとに増える額 */
export function perHeadGain(i: Inputs): number {
  const back = i.backMode === 'percent' ? (i.ticket * i.backValue) / 100 : i.backMode === 'fixed' ? i.backValue : 0;
  return back + i.merchPerHead * (1 - i.merchCostRate / 100);
}

/** 集客数ごとの収支の早見表(0人〜) */
export function table(i: Inputs, rows: number[]): { audience: number; net: number; perMember: number }[] {
  return rows.map((n) => {
    const r = calc(i, n);
    return { audience: n, net: r.net, perMember: r.perMember };
  });
}

/** 早見表に出す集客数の行(ノルマ・損益分岐の前後を含む、重複なし・昇順) */
export function tableRows(i: Inputs, be: number | null): number[] {
  const set = new Set<number>([0, 5, 10, 15, 20, 30, 40, i.quota, i.audience]);
  if (be !== null) set.add(be);
  if (i.backMode !== 'none') set.add(i.backFrom + 9);
  return [...set].filter((n) => n >= 0 && n <= LIMITS.count).sort((a, b) => a - b).slice(0, 14);
}

const fmt = new Intl.NumberFormat('ja-JP');

/** ¥1,234 / −¥1,234 の形 */
export function yen(n: number): string {
  const r = Math.round(n);
  return (r < 0 ? '−' : '') + '¥' + fmt.format(Math.abs(r));
}

/** LINE などに貼る用のまとめ文 */
export function summaryText(i: Inputs, r: Result, be: number | null, title: string): string {
  const lines = [
    `【${title || 'ライブ収支'}】`,
    `集客 ${i.audience}人 / ノルマ ${i.quota}枚 × ${yen(i.ticket)}`,
    `ノルマ不足 ${yen(-r.shortfall)}`,
    `チャージバック ${yen(r.back)}`,
    `出演者ドリンク ${yen(-r.drinks)}`,
    `経費 ${yen(-r.costs)}`,
    `物販(粗利) ${yen(r.merchProfit)}`,
    `―――`,
    `バンド全体 ${yen(r.net)}`,
    `1人あたり ${r.perMember < 0 ? '持ち出し ' + yen(-r.perMember) : '受け取り ' + yen(r.perMember)}`,
    be === null ? '※この条件だと何人呼んでも赤字' : `黒字ライン: ${be}人`,
  ];
  return lines.join('\n');
}
