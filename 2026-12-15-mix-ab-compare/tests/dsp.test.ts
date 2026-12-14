import { describe, expect, it } from 'vitest';
import { estimateOffset, onsetEnvelope } from '../src/dsp/align';
import { kWeighting, measureLoudness } from '../src/dsp/loudness';
import { dbToGain, planGains } from '../src/dsp/match';
import { hits, lcg, sine } from './synth';

const gainAt = (f: number, fs: number) => {
  // 2段のバイクアッドの周波数応答(振幅)
  let mag = 1;
  for (const q of kWeighting(fs)) {
    const w = (2 * Math.PI * f) / fs;
    const re = (c: number[]) => c[0] + c[1] * Math.cos(w) + c[2] * Math.cos(2 * w);
    const im = (c: number[]) => -(c[1] * Math.sin(w) + c[2] * Math.sin(2 * w));
    const num = [q.b0, q.b1, q.b2];
    const den = [1, q.a1, q.a2];
    mag *= Math.hypot(re(num), im(num)) / Math.hypot(re(den), im(den));
  }
  return 20 * Math.log10(mag);
};

describe('K 特性フィルタ', () => {
  it('48kHz で規格の係数と一致する', () => {
    const [s, h] = kWeighting(48000);
    expect(s.b0).toBeCloseTo(1.53512485958697, 6);
    expect(s.a1).toBeCloseTo(-1.69065929318241, 6);
    expect(h.a1).toBeCloseTo(-1.99004745483398, 6);
    expect(h.a2).toBeCloseTo(0.99007225036621, 6);
  });
  it('44.1kHz でも高域は約 +4dB、低域は減衰する', () => {
    expect(gainAt(10000, 44100)).toBeCloseTo(4, 0);
    expect(gainAt(20, 44100)).toBeLessThan(-5);
    expect(Math.abs(gainAt(1000, 44100))).toBeLessThan(1);
  });
});

describe('統合ラウドネス', () => {
  it('EBU Tech 3341 の基準: 1kHz・-23dBFS のステレオサイン波は -23 LUFS', () => {
    for (const fs of [44100, 48000]) {
      const x = sine(1000, 20, fs, dbToGain(-23));
      const r = measureLoudness([x, x], fs);
      expect(r.integrated).toBeCloseTo(-23, 1);
      expect(r.peak).toBeCloseTo(-23, 1);
    }
  });
  it('音量を 6dB 下げると 6 LU 下がる', () => {
    const fs = 44100;
    const a = sine(440, 10, fs, 0.5);
    const b = a.map((v) => v * dbToGain(-6));
    const la = measureLoudness([a, a], fs).integrated;
    const lb = measureLoudness([b, b], fs).integrated;
    expect(la - lb).toBeCloseTo(6, 1);
  });
  it('無音部分は相対ゲートで除かれる(途中に長い無音があっても値が変わりにくい)', () => {
    const fs = 44100;
    const tone = sine(1000, 10, fs, dbToGain(-20));
    const withGap = new Float32Array(tone.length * 2);
    withGap.set(tone, 0);
    const l1 = measureLoudness([tone, tone], fs).integrated;
    const l2 = measureLoudness([withGap, withGap], fs).integrated;
    expect(Math.abs(l1 - l2)).toBeLessThan(0.2);
  });
  it('短すぎる・無音のファイルは -Infinity', () => {
    expect(measureLoudness([new Float32Array(1000)], 44100).integrated).toBe(-Infinity);
    expect(measureLoudness([new Float32Array(44100 * 3)], 44100).integrated).toBe(-Infinity);
  });
  it('モノラルはステレオより約 3 LU 小さい', () => {
    const fs = 48000;
    const x = sine(1000, 5, fs, 0.1);
    const m = measureLoudness([x], fs).integrated;
    const s = measureLoudness([x, x], fs).integrated;
    expect(s - m).toBeCloseTo(3.01, 1);
  });
  it('ホワイトノイズでも計算できる(低域カットで RMS 由来の値より少し大きい程度)', () => {
    const fs = 44100;
    const rnd = lcg(3);
    const x = new Float32Array(fs * 5).map(() => (rnd() * 2 - 1) * 0.2);
    const r = measureLoudness([x, x], fs);
    expect(r.integrated).toBeGreaterThan(-18);
    expect(r.integrated).toBeLessThan(-8);
  });
});

describe('音量合わせ', () => {
  const levels = [
    { integrated: -9.2, peak: -0.1 },
    { integrated: -14.0, peak: -1.0 },
    { integrated: -11.5, peak: -0.3 },
  ];
  it('いちばん小さい曲に合わせて下げる(上げないので歪まない)', () => {
    const p = planGains(levels, 'quietest');
    expect(p.target).toBe(-14);
    expect(p.gains).toEqual([-4.8, 0, -2.5]);
    expect(Math.max(...p.peaksAfter)).toBeLessThanOrEqual(0);
  });
  it('1曲目に合わせると上げる曲が出て、ピークが 0dB を超えることがある', () => {
    const p = planGains(levels, 'first');
    expect(p.gains).toEqual([0, 4.8, 2.3]);
    expect(p.peaksAfter[1]).toBe(3.8);
  });
  it('オフ・計測不能な曲はゲイン 0', () => {
    expect(planGains(levels, 'off').gains).toEqual([0, 0, 0]);
    const p = planGains([{ integrated: -Infinity, peak: -Infinity }, levels[1]], 'quietest');
    expect(p.gains).toEqual([0, 0]);
  });
  it('dB とリニアの変換', () => {
    expect(dbToGain(-6)).toBeCloseTo(0.501, 3);
    expect(dbToGain(0)).toBe(1);
  });
});

describe('頭合わせ', () => {
  const fs = 22050;
  it('無音が 0.35 秒多い版のずれを 1ms 単位で見つける', () => {
    const a = hits(12, fs, 5, 0);
    const b = hits(12, fs, 5, 0.35);
    const r = estimateOffset(onsetEnvelope([a], fs), onsetEnvelope([b], fs));
    expect(r.offset).toBeCloseTo(0.35, 2);
    expect(r.confidence).toBeGreaterThan(0.6);
  });
  it('逆向き(b の方が早い)も負の値で見つける', () => {
    const a = hits(12, fs, 9, 1.2);
    const b = hits(12, fs, 9, 0);
    expect(estimateOffset(onsetEnvelope([a], fs), onsetEnvelope([b], fs)).offset).toBeCloseTo(-1.2, 2);
  });
  it('音量や音色(ここでは音量 -9dB)が違っても合う', () => {
    const a = hits(12, fs, 11, 0);
    const b = hits(12, fs, 11, 0.08, dbToGain(-9));
    expect(estimateOffset(onsetEnvelope([a, a], fs), onsetEnvelope([b], fs)).offset).toBeCloseTo(0.08, 2);
  });
  it('まったく別の曲は信頼度が低い', () => {
    const a = hits(12, fs, 1, 0);
    const b = hits(12, fs, 99, 0);
    expect(estimateOffset(onsetEnvelope([a], fs), onsetEnvelope([b], fs)).confidence).toBeLessThan(0.45);
  });
});
