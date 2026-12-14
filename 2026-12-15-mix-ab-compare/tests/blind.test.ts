import { describe, expect, it } from 'vitest';
import { chanceProbability, shuffledOrder, tally } from '../src/blind';
import { formatNotes } from '../src/notes';
import { isValidKey } from '../src/pro';
import { lcg } from './synth';

describe('ブラインドテスト', () => {
  it('シャッフルは全トラックを1回ずつ含む', () => {
    const rnd = lcg(42);
    for (let n = 2; n <= 8; n++) {
      const o = shuffledOrder(n, rnd);
      expect([...o].sort()).toEqual(Array.from({ length: n }, (_, i) => i));
    }
  });
  it('並びは偏りなく変わる(2曲で 1000 回中 A が先頭は 40〜60%)', () => {
    const rnd = lcg(1);
    let first = 0;
    for (let i = 0; i < 1000; i++) if (shuffledOrder(2, rnd)[0] === 0) first++;
    expect(first).toBeGreaterThan(400);
    expect(first).toBeLessThan(600);
  });
  it('表示番号ではなく元のトラックで集計する', () => {
    const t = tally(
      [
        { order: [1, 0], picked: 0 },
        { order: [0, 1], picked: 1 },
        { order: [1, 0], picked: 1 },
      ],
      2,
    );
    expect(t).toEqual([1, 2]);
  });
  it('偶然の確率(2曲・5回中5回 ≒ 3.1%、5回中3回 = 50%)', () => {
    expect(chanceProbability(5, 5, 2)).toBeCloseTo(0.03125, 5);
    expect(chanceProbability(3, 5, 2)).toBeCloseTo(0.5, 5);
    expect(chanceProbability(0, 5, 2)).toBe(1);
  });
});

describe('メモ書き出し', () => {
  it('数値とメモを Markdown にまとめる', () => {
    const s = formatNotes(
      [
        { label: 'A', name: 'mix_v3.wav', integrated: -9.24, peak: -0.1, gain: -4.8, offsetMs: 0, note: 'ボーカル前に出た\nサビが痛い' },
        { label: 'B', name: 'ref.mp3', integrated: -Infinity, peak: -1, gain: 0, offsetMs: 120, note: '' },
      ],
      'A を 4/5 回選択',
      new Date(2026, 11, 15),
    );
    expect(s).toContain('# 聴き比べメモ(2026-12-15)');
    expect(s).toContain('- ラウドネス: -9.2 LUFS / ピーク: -0.1 dBFS');
    expect(s).toContain('- 聴き比べ時のゲイン: -4.8 dB / 頭のずれ: 0 ms');
    expect(s).toContain('- メモ: ボーカル前に出た / サビが痛い');
    expect(s).toContain('— LUFS');
    expect(s).toContain('+0.0 dB / 頭のずれ: 120 ms');
    expect(s).toContain('A を 4/5 回選択');
  });
});

describe('Pro ライセンス', () => {
  it('KB- 形式とチェック文字', () => {
    expect(isValidKey('KB-AAAA-AAAA-AAAA')).toBe(false);
    expect(isValidKey('KT-5CZP-HATM-QQSD')).toBe(false);
    expect(isValidKey(' kb-bbh7-wea7-glr6 ')).toBe(true);
  });
});
