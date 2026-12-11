import { describe, expect, it } from 'vitest';
import { analyze } from '../src/dsp/analyze';
import { estimateKey } from '../src/dsp/key';
import { estimateTempo, onsetEnvelope } from '../src/dsp/tempo';
import { keyShort } from '../src/keys';
import { SR, chordSong, drumLoop, minorProgression, mix, popProgression } from './synth';

const tempoOf = (sig: Float32Array) => estimateTempo(onsetEnvelope(sig, SR));

describe('テンポ推定', () => {
  for (const bpm of [72, 85, 95, 120, 128, 140, 160]) {
    it(`${bpm} BPM のドラムループ`, () => {
      const r = tempoOf(drumLoop(bpm, 30, { offset: 0.37 }))!;
      expect(r).not.toBeNull();
      expect(Math.abs(r.bpm - bpm)).toBeLessThanOrEqual(0.3);
    });
  }

  it('174 BPM(ドラムンベース等)は 174 か半分の 87 を返し、もう一方を候補に出す', () => {
    const r = tempoOf(drumLoop(174, 30))!;
    const near = (a: number, b: number) => Math.abs(a - b) <= 0.3;
    expect(near(r.bpm, 174) || near(r.bpm, 87)).toBe(true);
    expect(near(r.double, 174) || near(r.half, 87)).toBe(true);
  });

  it('範囲を 100〜180 にすると 174 を返す(Pro の範囲指定)', () => {
    const r = estimateTempo(onsetEnvelope(drumLoop(174, 30), SR), { minBpm: 100, maxBpm: 180 })!;
    expect(Math.abs(r.bpm - 174)).toBeLessThanOrEqual(0.3);
  });

  it('範囲を 60〜100 にすると 72 の曲は 72 のまま', () => {
    const r = estimateTempo(onsetEnvelope(drumLoop(72, 30), SR), { minBpm: 60, maxBpm: 100 })!;
    expect(Math.abs(r.bpm - 72)).toBeLessThanOrEqual(0.3);
  });

  it('小数のテンポ(123.5)も 0.3 以内', () => {
    const r = tempoOf(drumLoop(123.5, 40))!;
    expect(Math.abs(r.bpm - 123.5)).toBeLessThanOrEqual(0.3);
  });

  it('人間らしい揺れ(±10ms)があっても判定できる', () => {
    const r = tempoOf(drumLoop(110, 30, { swingJitter: 0.02, seed: 7 }))!;
    expect(Math.abs(r.bpm - 110)).toBeLessThanOrEqual(0.5);
  });

  it('半分・倍のテンポ候補を返す', () => {
    const r = tempoOf(drumLoop(100, 20))!;
    expect(r.half).toBeCloseTo(r.bpm / 2, 1);
    expect(r.double).toBeCloseTo(r.bpm * 2, 1);
  });

  it('最初の拍の位置を ±15ms で推定する', () => {
    const r = tempoOf(drumLoop(120, 20, { offset: 0.21 }))!;
    const beat = 60 / r.bpm;
    const diff = ((r.firstBeat - 0.21) % beat + beat) % beat;
    expect(Math.min(diff, beat - diff)).toBeLessThan(0.015);
  });

  it('短すぎる音声(4秒未満)は null', () => {
    expect(tempoOf(drumLoop(120, 3))).toBeNull();
  });

  it('無音は null', () => {
    expect(tempoOf(new Float32Array(SR * 10))).toBeNull();
  });
});

describe('キー推定', () => {
  const cases: [string, number[][]][] = [
    ['C', popProgression(0)],
    ['G', popProgression(7)],
    ['E♭', popProgression(3)],
    ['A', popProgression(9)],
    ['Am', minorProgression(0)],
    ['Em', minorProgression(7)],
    ['F♯m', minorProgression(9)],
    ['Cm', minorProgression(3)],
  ];
  for (const [name, prog] of cases) {
    it(`${name} の進行`, () => {
      const r = estimateKey(chordSong(prog, 2, 4), SR)!;
      expect(keyShort(r.key)).toBe(name);
      expect(r.others).toHaveLength(3);
    });
  }

  it('24キーすべて(ドラムつき)で正しく判定する', () => {
    const wrong: string[] = [];
    for (let t = 0; t < 12; t++) {
      const bpm = 76 + t * 7;
      const maj = estimateKey(mix(drumLoop(bpm, 24), chordSong(popProgression(t), (60 / bpm) * 4, 2)), SR)!;
      if (maj.key.tonic !== t || maj.key.mode !== 'major') wrong.push(`${t} major → ${keyShort(maj.key)}`);
      const min = estimateKey(mix(drumLoop(bpm, 24), chordSong(minorProgression(t), 2, 3)), SR)!;
      if (min.key.tonic !== (t + 9) % 12 || min.key.mode !== 'minor') wrong.push(`${t} minor → ${keyShort(min.key)}`);
    }
    expect(wrong).toEqual([]);
  }, 60000);

  it('A=442Hz のチューニングを推定し、キーも当てる', () => {
    const r = estimateKey(chordSong(popProgression(2), 2, 4, 442), SR)!;
    expect(keyShort(r.key)).toBe('D');
    expect(Math.abs(r.tuningHz - 442)).toBeLessThan(1);
  });

  it('A=440 は 440 前後', () => {
    const r = estimateKey(chordSong(popProgression(5), 2, 4), SR)!;
    expect(Math.abs(r.tuningHz - 440)).toBeLessThan(1);
  });

  it('無音は null', () => {
    expect(estimateKey(new Float32Array(SR * 10), SR)).toBeNull();
  });
});

describe('まとめて解析', () => {
  it('ドラム+コードの曲で BPM とキーの両方を出す', () => {
    const song = mix(drumLoop(132, 32, { offset: 0.1 }), chordSong(popProgression(4), 60 / 132 * 4, 4));
    const r = analyze(song, SR);
    expect(Math.abs(r.tempo!.bpm - 132)).toBeLessThanOrEqual(0.3);
    expect(keyShort(r.key!.key)).toBe('E');
    expect(r.duration).toBeCloseTo(32, 0);
    expect(r.peakDb).toBeLessThanOrEqual(6);
  });
});
