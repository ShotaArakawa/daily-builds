import { describe, expect, it } from 'vitest';
import { camelot, compatibleKeys, keyJa, keyName, keyShort, relative, signed, transpose, transposeTable, type Key } from '../src/keys';
import { TapTempo } from '../src/tap';
import { confidenceLabel, fmtBpm, fmtTime, shareText, toCsv, type Row } from '../src/format';
import type { Analysis } from '../src/dsp/analyze';

const K = (tonic: number, mode: 'major' | 'minor' = 'major'): Key => ({ tonic, mode });

describe('キーの表記', () => {
  it('英語・日本語', () => {
    expect(keyShort(K(3))).toBe('E♭');
    expect(keyShort(K(1, 'minor'))).toBe('C♯m');
    expect(keyName(K(6))).toBe('F♯メジャー');
    expect(keyJa(K(3))).toBe('変ホ長調');
    expect(keyJa(K(9, 'minor'))).toBe('イ短調');
    expect(keyJa(K(8, 'minor'))).toBe('嬰ト短調');
  });

  it('Camelot 表記が 24 キーすべて正しい', () => {
    const major: Record<string, string> = { C: '8B', G: '9B', D: '10B', A: '11B', E: '12B', B: '1B', 'F♯': '2B', 'D♭': '3B', 'A♭': '4B', 'E♭': '5B', 'B♭': '6B', F: '7B' };
    const minor: Record<string, string> = { Am: '8A', Em: '9A', Bm: '10A', 'F♯m': '11A', 'C♯m': '12A', 'G♯m': '1A', 'E♭m': '2A', 'B♭m': '3A', Fm: '4A', Cm: '5A', Gm: '6A', Dm: '7A' };
    for (let t = 0; t < 12; t++) {
      expect(camelot(K(t))).toBe(major[keyShort(K(t))]);
      expect(camelot(K(t, 'minor'))).toBe(minor[keyShort(K(t, 'minor'))]);
    }
  });

  it('平行調・移調・ミックスしやすいキー', () => {
    expect(keyShort(relative(K(0)))).toBe('Am');
    expect(keyShort(relative(K(9, 'minor')))).toBe('C');
    expect(keyShort(transpose(K(11), 2))).toBe('D♭');
    expect(compatibleKeys(K(0)).map(camelot)).toEqual(['8A', '9B', '7B']);
  });

  it('カラオケのキー表は −6〜+6 の13行', () => {
    const t = transposeTable(K(0));
    expect(t).toHaveLength(13);
    expect(t[0].shift).toBe(-6);
    expect(keyShort(t[8].key)).toBe('D');
    expect(signed(0)).toBe('±0');
    expect(signed(3)).toBe('+3');
    expect(signed(-2)).toBe('−2');
  });
});

describe('タップテンポ', () => {
  it('500ms 間隔で 120 BPM', () => {
    const t = new TapTempo();
    expect(t.tap(0)).toBeNull();
    let b: number | null = null;
    for (let i = 1; i <= 8; i++) b = t.tap(i * 500);
    expect(b).toBe(120);
  });

  it('1回だけずれたタップは中央値で無視される', () => {
    const t = new TapTempo();
    [0, 600, 1200, 1500, 2400, 3000, 3600].forEach((ms) => t.tap(ms));
    expect(t.bpm()).toBe(100);
  });

  it('2秒あくとリセット', () => {
    const t = new TapTempo();
    t.tap(0);
    t.tap(500);
    t.tap(5000);
    expect(t.count).toBe(1);
    expect(t.bpm()).toBeNull();
  });
});

describe('書き出し', () => {
  const analysis: Analysis = {
    duration: 245.4,
    peakDb: -0.3,
    rmsDb: -12,
    tempo: { bpm: 128, confidence: 0.7, half: 64, double: 256, firstBeat: 0.1 },
    key: { key: { tonic: 3, mode: 'major', score: 0.8 }, others: [], confidence: 0.6, chroma: [], tuningHz: 440 },
  };
  const row: Row = { name: 'my "song", demo.wav', analysis, bpm: 128 };

  it('時間・BPM・信頼度の表示', () => {
    expect(fmtTime(245.4)).toBe('4:05');
    expect(fmtBpm(128)).toBe('128');
    expect(fmtBpm(127.5)).toBe('127.5');
    expect(fmtBpm(null)).toBe('—');
    expect(confidenceLabel(0.6)).toBe('高');
    expect(confidenceLabel(0.3)).toBe('中');
    expect(confidenceLabel(0.1)).toBe('低');
  });

  it('CSV は BOM 付きで、カンマ・引用符をエスケープ', () => {
    const csv = toCsv([row]);
    expect(csv.startsWith('﻿ファイル名,BPM')).toBe(true);
    expect(csv).toContain('"my ""song"", demo.wav",128,E♭,変ホ長調,5B,4:05,440,-0.3');
  });

  it('シェア文は拡張子を外す', () => {
    const s = shareText(row, 'https://keytempo.pages.dev');
    expect(s).toContain('♪ my "song", demo\n');
    expect(s).toContain('BPM 128 / Key E♭メジャー(5B)');
  });
});
