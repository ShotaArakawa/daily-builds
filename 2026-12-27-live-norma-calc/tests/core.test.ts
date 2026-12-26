import { describe, expect, it } from 'vitest';
import { breakEven, calc, DEFAULTS, normalize, perHeadGain, summaryText, tableRows, yen, type Inputs } from '../src/core/calc';
import { decodeShare, encodeShare } from '../src/core/share';
import { checkChar, isValidKey } from '../src/core/license';
import { FREE_SHOW_LIMIT, parseShows, summarize, toCsv, type Show } from '../src/core/shows';

const base = (o: Partial<Inputs> = {}): Inputs =>
  normalize({
    ticket: 2000,
    quota: 20,
    backMode: 'none',
    backFrom: 21,
    backValue: 0,
    audience: 10,
    members: 4,
    memberDrink: 0,
    costs: [],
    merchPerHead: 0,
    merchCostRate: 0,
    ...o,
  });

describe('calc', () => {
  it('ノルマ不足ぶんを払う', () => {
    const r = calc(base());
    expect(r.shortfall).toBe(20000);
    expect(r.net).toBe(-20000);
    expect(r.perMember).toBe(-5000);
  });

  it('ノルマちょうどなら 0、超えても不足は負にならない', () => {
    expect(calc(base({ audience: 20 })).net).toBe(0);
    expect(calc(base({ audience: 30 })).shortfall).toBe(0);
  });

  it('ノルマ超過分の 50% バック', () => {
    const r = calc(base({ audience: 30, backMode: 'percent', backFrom: 21, backValue: 50 }));
    expect(r.back).toBe(10 * 1000);
    expect(r.net).toBe(10000);
  });

  it('1枚目から 1枚 500円バック(ノルマなし)', () => {
    const r = calc(base({ quota: 0, audience: 7, backMode: 'fixed', backFrom: 1, backValue: 500 }));
    expect(r.back).toBe(3500);
    expect(r.shortfall).toBe(0);
  });

  it('ドリンク・経費・物販が入る', () => {
    const r = calc(
      base({
        audience: 20,
        memberDrink: 600,
        costs: [{ label: '交通費', amount: 4000 }, { label: 'スタジオ', amount: 6000 }],
        merchPerHead: 500,
        merchCostRate: 40,
      }),
    );
    expect(r.drinks).toBe(2400);
    expect(r.costs).toBe(10000);
    expect(r.merchSales).toBe(10000);
    expect(r.merchProfit).toBe(6000);
    expect(r.net).toBe(-2400 - 10000 + 6000);
  });

  it('集客を引数で差し替えられる', () => {
    const i = base();
    expect(calc(i, 0).shortfall).toBe(40000);
    expect(calc(i, 20).shortfall).toBe(0);
  });
});

describe('breakEven', () => {
  it('経費なしならノルマ枚数ちょうど', () => {
    expect(breakEven(base())).toBe(20);
  });

  it('経費があってバックも物販もないと null(何人呼んでも赤字)', () => {
    expect(breakEven(base({ costs: [{ label: 'x', amount: 1000 }] }))).toBeNull();
  });

  it('経費があってもバックがあればいつか黒字', () => {
    // 21人目から 1人 1000円 → 経費 5000 を 5人で回収 = 25人
    expect(breakEven(base({ costs: [{ label: 'x', amount: 5000 }], backMode: 'percent', backValue: 50 }))).toBe(25);
  });

  it('読みもの /chargeback/ の計算例と一致(28人で収支ゼロ)', () => {
    const i = base({ ticket: 2500, backMode: 'percent', backValue: 50, costs: [{ label: 'x', amount: 10000 }] });
    expect(calc(i, 15).perMember).toBe(-5625);
    expect(calc(i, 20).net).toBe(-10000);
    expect(breakEven(i)).toBe(28);
  });

  it('物販だけでも回収できる', () => {
    // ノルマ0・経費3000・1人あたり粗利 300 → 10人
    expect(breakEven(base({ quota: 0, costs: [{ label: 'x', amount: 3000 }], merchPerHead: 500, merchCostRate: 40 }))).toBe(10);
  });

  it('端数がでるバックでも途中で打ち切らない', () => {
    // 1枚 1円の 50% → 2人で 1円。経費 3円 → 6人
    const i = base({ ticket: 1, quota: 0, backMode: 'percent', backFrom: 1, backValue: 50, costs: [{ label: 'x', amount: 3 }] });
    expect(perHeadGain(i)).toBe(0.5);
    expect(breakEven(i)).toBe(6);
  });

  it('ノルマ未達でも物販で先に黒字になることがある', () => {
    // ノルマ 10 × 1000円、1人あたり粗利 1500円 → 4人: 不足6000、物販6000 → 0
    expect(breakEven(base({ ticket: 1000, quota: 10, merchPerHead: 1500, merchCostRate: 0 }))).toBe(4);
  });
});

describe('normalize', () => {
  it('負の数・NaN・小数・範囲外を丸める', () => {
    const i = normalize({ ticket: -5, quota: Number.NaN, members: 0, backValue: 999, backMode: 'percent', audience: 3.6 } as Partial<Inputs>);
    expect(i.ticket).toBe(0);
    expect(i.quota).toBe(DEFAULTS.quota);
    expect(i.members).toBe(1);
    expect(i.backValue).toBe(100);
    expect(i.audience).toBe(4);
  });

  it('知らない backMode は既定に', () => {
    expect(normalize({ backMode: 'xx' as never }).backMode).toBe(DEFAULTS.backMode);
  });

  it('経費は 12 行まで', () => {
    const costs = Array.from({ length: 20 }, (_, k) => ({ label: 'c' + k, amount: 1 }));
    expect(normalize({ costs }).costs).toHaveLength(12);
  });
});

describe('表示用', () => {
  it('yen', () => {
    expect(yen(1234)).toBe('¥1,234');
    expect(yen(-5000)).toBe('−¥5,000');
    expect(yen(0)).toBe('¥0');
  });

  it('早見表の行は昇順・重複なしでノルマと損益分岐を含む', () => {
    const i = base({ quota: 18, audience: 12 });
    const rows = tableRows(i, 23);
    expect(rows).toEqual([...rows].sort((a, b) => a - b));
    expect(new Set(rows).size).toBe(rows.length);
    expect(rows).toContain(18);
    expect(rows).toContain(23);
    expect(rows).toContain(12);
  });

  it('まとめ文に 1人あたりと黒字ラインが入る', () => {
    const i = base();
    const t = summaryText(i, calc(i), breakEven(i), '12/27 下北沢');
    expect(t).toContain('【12/27 下北沢】');
    expect(t).toContain('持ち出し ¥5,000');
    expect(t).toContain('黒字ライン: 20人');
  });
});

describe('共有URL', () => {
  it('往復で同じ値に戻る(日本語の公演名・経費名も)', () => {
    const inputs = normalize({ ...DEFAULTS, costs: [{ label: '高速代', amount: 3200 }] });
    const s = encodeShare({ title: '年末ワンマン', inputs });
    expect(s).toMatch(/^[A-Za-z0-9_-]+$/);
    expect(decodeShare(s)).toEqual({ title: '年末ワンマン', inputs });
  });

  it('壊れた値は null', () => {
    expect(decodeShare('!!!')).toBeNull();
    expect(decodeShare(btoa('[2,"x"]'))).toBeNull();
    expect(decodeShare(btoa('{"a":1}'))).toBeNull();
  });

  it('改ざんされた値は範囲に丸める', () => {
    const arr = [1, 't', -100, 1e12, 9, 0, 500, 3, 0, 0, 'x', 0, 0];
    const d = decodeShare(btoa(JSON.stringify(arr)))!;
    expect(d.inputs.ticket).toBe(0);
    expect(d.inputs.quota).toBe(5000);
    expect(d.inputs.backMode).toBe('percent');
    expect(d.inputs.backValue).toBe(100);
    expect(d.inputs.members).toBe(1);
  });
});

describe('公演の記録', () => {
  const show = (date: string, audience: number, title = 'live'): Show => ({ id: date, date, title, inputs: base({ audience }) });

  it('年ごとに合計して新しい年から', () => {
    const y = summarize([show('2025-11-01', 20), show('2026-01-10', 10), show('2026-03-03', 30)]);
    expect(y.map((s) => s.year)).toEqual(['2026', '2025']);
    expect(y[0].shows).toBe(2);
    expect(y[0].net).toBe(-20000 + 0);
    expect(y[0].profitable).toBe(1);
    expect(y[0].avgAudience).toBe(20);
  });

  it('CSV は BOM 付き・日付順・カンマ入りの名前を囲む', () => {
    const csv = toCsv([show('2026-02-01', 20, 'B, "2"'), show('2026-01-01', 10, 'A')]);
    expect(csv.startsWith('\ufeff日付,')).toBe(true);
    const lines = csv.trim().split('\r\n');
    expect(lines).toHaveLength(3);
    expect(lines[1].startsWith('2026-01-01,A,')).toBe(true);
    expect(lines[2]).toContain('"B, ""2"""');
    expect(lines[1].endsWith(',-20000,-5000')).toBe(true);
  });

  it('壊れた保存データは無視', () => {
    expect(parseShows('nope')).toEqual([]);
    expect(parseShows('[{"date":"bad"},null]')).toEqual([]);
    expect(parseShows(JSON.stringify([show('2026-01-01', 5)]))).toHaveLength(1);
  });

  it('無料版の記録上限', () => {
    expect(FREE_SHOW_LIMIT).toBe(3);
  });
});

describe('ライセンス', () => {
  it('チェック文字が合うキーだけ通る', () => {
    const body = 'ABCDEFGHJKL';
    const s = body + checkChar(body);
    const key = `NC-${s.slice(0, 4)}-${s.slice(4, 8)}-${s.slice(8, 12)}`;
    expect(isValidKey(key)).toBe(true);
    expect(isValidKey(key.toLowerCase())).toBe(true);
    expect(isValidKey(key.slice(0, -1) + (key.endsWith('A') ? 'B' : 'A'))).toBe(false);
    expect(isValidKey('TK-' + key.slice(3))).toBe(false);
  });
});
