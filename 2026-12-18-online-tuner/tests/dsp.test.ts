import { describe, expect, it } from 'vitest';
import { autocorrelation } from '../src/dsp/fft';
import { detectPitch } from '../src/dsp/pitch';
import { pluck } from '../src/dsp/pluck';
import { centsBetween } from '../src/music/notes';

const SR = 48000;
const N = 4096;

function tone(freq: number, harmonics: number[] = [1], opts: { noise?: number; seed?: number; n?: number; sr?: number } = {}) {
  const { noise = 0, n = N, sr = SR } = opts;
  let s = opts.seed ?? 7;
  const x = new Float32Array(n);
  for (let i = 0; i < n; i++) {
    let v = 0;
    harmonics.forEach((a, h) => (v += a * Math.sin((2 * Math.PI * freq * (h + 1) * i) / sr + h)));
    s = (s * 1103515245 + 12345) >>> 0;
    x[i] = 0.3 * v + noise * ((s / 0xffffffff) * 2 - 1);
  }
  return x;
}

describe('自己相関(FFT)', () => {
  it('素朴な計算と一致する', () => {
    const x = tone(440, [1, 0.5], { n: 300, noise: 0.1 });
    const r = autocorrelation(x, 120);
    for (const tau of [0, 1, 37, 120]) {
      let s = 0;
      for (let j = 0; j + tau < x.length; j++) s += x[j] * x[j + tau];
      expect(r[tau]).toBeCloseTo(s, 6);
    }
  });
});

describe('ピッチ検出(MPM)', () => {
  it.each([41.2, 55, 82.41, 110, 146.83, 196, 246.94, 329.63, 440, 880, 1318.5])('正弦波 %f Hz を ±1 セントで検出', (f) => {
    const n = f < 60 ? 8192 : N;
    const r = detectPitch(tone(f, [1], { n }), SR, { minFreq: 27 });
    expect(r).not.toBeNull();
    expect(Math.abs(centsBetween(r!.freq, f))).toBeLessThan(1);
  });

  it('5弦ベースの Low-B(30.87Hz)も 8192 サンプルなら検出できる', () => {
    const r = detectPitch(tone(30.87, [1, 0.8, 0.5], { n: 8192 }), SR, { minFreq: 27 });
    expect(Math.abs(centsBetween(r!.freq, 30.87))).toBeLessThan(2);
  });

  it('2倍音が基音より強いギターの6弦(E2)でもオクターブを間違えない', () => {
    const r = detectPitch(tone(82.41, [0.4, 1, 0.7, 0.5, 0.3], { noise: 0.02 }), SR);
    expect(Math.abs(centsBetween(r!.freq, 82.41))).toBeLessThan(2);
  });

  it('ノイズが乗っても ±3 セント以内', () => {
    const r = detectPitch(tone(196, [1, 0.6, 0.3], { noise: 0.08 }), SR);
    expect(Math.abs(centsBetween(r!.freq, 196))).toBeLessThan(3);
  });

  it('44.1kHz でも検出できる', () => {
    const r = detectPitch(tone(110, [1, 0.5], { sr: 44100 }), 44100);
    expect(Math.abs(centsBetween(r!.freq, 110))).toBeLessThan(1);
  });

  it('無音とホワイトノイズは null', () => {
    expect(detectPitch(new Float32Array(N), SR)).toBeNull();
    expect(detectPitch(tone(0, [0], { noise: 0.5 }), SR)).toBeNull();
  });

  it('範囲外の音は null', () => {
    expect(detectPitch(tone(1800), SR, { maxFreq: 1200 })).toBeNull();
  });
});

describe('基準音(Karplus-Strong)', () => {
  it.each([82.41, 110, 196, 329.63, 392])('%f Hz の音程が ±3 セント以内', (f) => {
    const y = pluck(f, SR, 1.5);
    const seg = y.subarray(SR * 0.2, SR * 0.2 + N);
    const r = detectPitch(seg, SR);
    expect(Math.abs(centsBetween(r!.freq, f))).toBeLessThan(3);
  });

  it('音量が 0.6 以内で、だんだん減衰する', () => {
    const y = pluck(110, SR, 2);
    const peak = (a: Float32Array) => a.reduce((m, v) => Math.max(m, Math.abs(v)), 0);
    expect(peak(y)).toBeLessThanOrEqual(0.6001);
    expect(peak(y.subarray(SR * 1.6))).toBeLessThan(peak(y.subarray(0, SR * 0.2)) * 0.5);
  });
});
