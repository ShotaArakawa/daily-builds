import { describe, expect, it } from 'vitest';
import { checkChar, isValidKey } from '../src/pro';
import { decodeState, encodeState } from '../src/state';
import { parseProgression } from '../src/theory';

describe('URL共有', () => {
  it('往復できる', () => {
    const s = { key: 7, tempo: 98, genre: 'citypop', steps: parseProgression('IVM7 III7 VIm7 Vm7:2 I7:2') };
    const d = decodeState('#' + encodeState(s));
    expect(d).toEqual(s);
  });
  it('不正な値は無視・拒否', () => {
    expect(decodeState('#k=3')).toBeNull();
    expect(decodeState('#p=%3Cscript%3E')).toBeNull();
    const d = decodeState('#k=99&t=9999&g=<x>&p=I,V');
    expect(d?.key).toBeUndefined();
    expect(d?.tempo).toBeUndefined();
    expect(d?.genre).toBeUndefined();
    expect(d?.steps).toHaveLength(2);
  });
});

describe('ライセンスキー', () => {
  it('チェック文字が合うキーだけ通る', () => {
    const body = 'ABCD2345XYZ';
    const s = body + checkChar(body);
    const key = `CR-${s.slice(0, 4)}-${s.slice(4, 8)}-${s.slice(8)}`;
    expect(isValidKey(key)).toBe(true);
    expect(isValidKey(key.toLowerCase())).toBe(true);
    const wrong = key.slice(0, -1) + (key.endsWith('A') ? 'B' : 'A');
    expect(isValidKey(wrong)).toBe(false);
    expect(isValidKey('CR-1234')).toBe(false);
  });
});
