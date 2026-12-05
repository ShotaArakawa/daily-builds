import { describe, expect, it } from 'vitest';
import { bassNote, chordFunction, chordName, parseProgression, parseRoman, progressionToText, romanLabel, toRoman, voiceChord } from '../src/theory';

describe('度数表記', () => {
  it('基本の度数を読める', () => {
    expect(parseRoman('I')).toEqual({ root: 0, quality: '' });
    expect(parseRoman('IVM7')).toEqual({ root: 5, quality: 'M7' });
    expect(parseRoman('VIm7')).toEqual({ root: 9, quality: 'm7' });
    expect(parseRoman('VIIm7b5')).toEqual({ root: 11, quality: 'm7b5' });
    expect(parseRoman('bVII')).toEqual({ root: 10, quality: '' });
    expect(parseRoman('V/VII')).toEqual({ root: 7, quality: '', bass: 11 });
    expect(parseRoman('VImM7')).toEqual({ root: 9, quality: 'mM7' });
    expect(parseRoman('bIIIdim7')).toEqual({ root: 3, quality: 'dim7' });
  });
  it('不正な表記は例外', () => {
    expect(() => parseRoman('VIII')).toThrow();
    expect(() => parseRoman('IVxyz')).toThrow();
    expect(() => parseRoman('<script>')).toThrow();
  });
  it('往復変換できる', () => {
    const text = 'IVM7 III7 VIm7 Vm7:2 I7:2 V/VII bVII IIm7/V';
    expect(progressionToText(parseProgression(text))).toBe(text);
  });
  it('表示用の度数', () => {
    expect(romanLabel(parseRoman('bVIIM7'))).toBe('♭VIIM7');
    expect(romanLabel(parseRoman('VIIm7b5'))).toBe('VIIm7(♭5)');
  });
});

describe('コード名', () => {
  const names = (p: string, key: number) => parseProgression(p).map((s) => chordName(s.chord, key));
  it('王道進行 キーC', () => {
    expect(names('IVM7 V7 IIIm7 VIm', 0)).toEqual(['FM7', 'G7', 'Em7', 'Am']);
  });
  it('キーG・キーE♭', () => {
    expect(names('IV V IIIm VIm', 7)).toEqual(['C', 'D', 'Bm', 'Em']);
    expect(names('IV V IIIm VIm', 3)).toEqual(['A♭', 'B♭', 'Gm', 'Cm']);
  });
  it('♭系の度数は♭で書く', () => {
    expect(names('bVII bVI', 0)).toEqual(['B♭', 'A♭']);
    expect(names('bVI', 7)).toEqual(['E♭']);
  });
  it('分数コード', () => {
    expect(names('V/VII I/III', 0)).toEqual(['G/B', 'C/E']);
  });
});

describe('ボイシング', () => {
  it('構成音が正しく音域内', () => {
    const v = voiceChord(parseRoman('IM7'), 0);
    expect(v.map((n) => n % 12).sort((a, b) => a - b)).toEqual([0, 4, 7, 11]);
    expect(v[0]).toBeGreaterThanOrEqual(52);
    expect(v[v.length - 1]).toBeLessThanOrEqual(84);
  });
  it('前の和音から近い転回形を選ぶ', () => {
    let prev: number[] | undefined;
    for (const s of parseProgression('I V VIm IIIm IV I IV V')) {
      const v = voiceChord(s.chord, 0, prev);
      if (prev) {
        const move = Math.abs(v.reduce((a, b) => a + b) / v.length - prev.reduce((a, b) => a + b) / prev.length);
        expect(move).toBeLessThanOrEqual(5);
      }
      prev = v;
    }
  });
  it('全キー・全種類でボイシングが作れる', () => {
    const qs = ['', 'm', '7', 'M7', 'm7', 'mM7', 'dim', 'dim7', 'm7b5', 'aug', 'sus4', '7sus4', 'add9', '6', 'm6', '9', 'm9', 'M9'];
    for (let key = 0; key < 12; key++)
      for (const q of qs) expect(voiceChord(parseRoman('V' + q), key).length).toBeGreaterThanOrEqual(3);
  });
  it('ベースは分数コードの音', () => {
    expect(bassNote(parseRoman('V/VII'), 0) % 12).toBe(11);
    expect(bassNote(parseRoman('I'), 0)).toBeGreaterThanOrEqual(40);
    expect(bassNote(parseRoman('I'), 0)).toBeLessThanOrEqual(51);
  });
  it('機能の分類', () => {
    expect(chordFunction(parseRoman('V7'))).toBe('D');
    expect(chordFunction(parseRoman('IIm7'))).toBe('SD');
    expect(chordFunction(parseRoman('VIm'))).toBe('T');
    expect(chordFunction(parseRoman('III7'))).toBe('D');
  });
  it('toRoman', () => {
    expect(toRoman({ root: 6, quality: 'm7b5' })).toBe('#IVm7b5');
  });
});
