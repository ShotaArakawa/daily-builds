import { describe, expect, it } from 'vitest';
import { FAMOUS } from '../src/data/famous';
import { GENRES, MOODS, generate, rerollChord, rng } from '../src/generator';
import { parseProgression, parseRoman } from '../src/theory';

const beats = (s: { beats: number }[]) => s.reduce((a, b) => a + b.beats, 0);

describe('生成', () => {
  it('全テンプレート・定番進行が読める', () => {
    for (const g of GENRES) for (const t of g.templates) expect(() => parseProgression(t.p)).not.toThrow();
    for (const f of FAMOUS) expect(() => parseProgression(f.p)).not.toThrow();
  });
  it('同じシードなら同じ結果', () => {
    const o = { genre: 'jpop', mood: 'sad' as const, bars: 4 as const, spice: 2, seed: 42 };
    expect(generate(o)).toEqual(generate(o));
  });
  it('全ジャンル×雰囲気×長さで指定小節ぴったり', () => {
    for (const g of GENRES)
      for (const m of MOODS)
        for (const bars of [4, 8] as const)
          for (let seed = 0; seed < 30; seed++) {
            const p = generate({ genre: g.id, mood: m.id, bars, spice: seed % 4, seed });
            expect(beats(p)).toBe(bars * 4);
            expect(p.length).toBeGreaterThan(0);
          }
  });
  it('スパイス0のロックは7thが付かない', () => {
    for (let seed = 0; seed < 50; seed++) {
      const p = generate({ genre: 'rock', mood: 'cool', bars: 4, spice: 0, seed });
      expect(p.every((s) => !s.chord.quality.includes('7'))).toBe(true);
    }
  });
  it('差し替えは別のコードになる', () => {
    const c = parseRoman('IV');
    for (let seed = 0; seed < 20; seed++) expect(rerollChord(c, seed)).not.toEqual(c);
  });
  it('乱数は0以上1未満', () => {
    const r = rng(1);
    for (let i = 0; i < 1000; i++) {
      const x = r();
      expect(x).toBeGreaterThanOrEqual(0);
      expect(x).toBeLessThan(1);
    }
  });
  it('無料ジャンルが5つ以上ある', () => {
    expect(GENRES.filter((g) => !g.pro).length).toBeGreaterThanOrEqual(5);
  });
});
