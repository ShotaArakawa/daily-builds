import { describe, expect, it } from 'vitest';
import { midiToFreq, noteName, parseNote, readNote } from '../src/music/notes';
import { INSTRUMENTS, getInstrument, getTuning, nearestString, stringNumber, targetsOf } from '../src/music/tunings';
import { PitchSmoother, TuneProgress } from '../src/tracker';
import { isValidKey } from '../src/pro';

describe('音名', () => {
  it('A4=440 / E2=82.41 / 基準ピッチ 442', () => {
    expect(midiToFreq(69)).toBe(440);
    expect(midiToFreq(parseNote('E2'))).toBeCloseTo(82.407, 2);
    expect(midiToFreq(69, 442)).toBe(442);
  });
  it('シャープ・フラットの読み取り', () => {
    expect(parseNote('F#3')).toBe(parseNote('Gb3'));
    expect(parseNote('B0')).toBe(23);
    expect(() => parseNote('H2')).toThrow();
  });
  it('セントのずれと日本語表記', () => {
    const r = readNote(445);
    expect(r.name).toBe('A');
    expect(r.octave).toBe(4);
    expect(r.cents).toBeCloseTo(19.56, 1);
    expect(readNote(261.63, 440, 'ja').name).toBe('ド');
    expect(noteName(66, 'ja')).toBe('ファ♯');
    expect(readNote(440, 442).cents).toBeCloseTo(-7.85, 1);
  });
});

describe('チューニング表', () => {
  it('全チューニングの音名が読めて、弦の数が楽器ごとにそろっている', () => {
    const counts: Record<string, number> = { guitar: 6, bass4: 4, bass5: 5, ukulele: 4 };
    for (const inst of INSTRUMENTS.filter((i) => i.id !== 'chromatic')) {
      for (const t of inst.tunings) {
        expect(t.notes).toHaveLength(counts[inst.id]);
        for (const tg of targetsOf(t)) {
          expect(tg.freq).toBeGreaterThan(inst.minFreq);
          expect(tg.freq).toBeLessThan(inst.maxFreq);
        }
      }
      expect(inst.tunings[0].pro).toBeFalsy();
    }
  });
  it('ギター・ベースは低い弦から高い弦へ並んでいる', () => {
    for (const id of ['guitar', 'bass4', 'bass5']) {
      for (const t of getInstrument(id).tunings) {
        const f = targetsOf(t).map((x) => x.freq);
        for (let i = 1; i < f.length; i++) expect(f[i]).toBeGreaterThan(f[i - 1]);
      }
    }
  });
  it('一番近い弦を選ぶ・弦番号', () => {
    const t = targetsOf(getTuning(getInstrument('guitar'), 'standard')!);
    expect(nearestString(83, t).target.index).toBe(0);
    expect(nearestString(250, t).target.index).toBe(4);
    expect(nearestString(250, t).cents).toBeCloseTo(21.3, 0);
    expect(stringNumber(0, 6)).toBe(6);
    expect(stringNumber(5, 6)).toBe(1);
  });
  it('Pro のカスタム(半音ずらし)と知らない ID', () => {
    const t = targetsOf(getTuning(getInstrument('guitar'), 'standard')!, 440, [-2]);
    expect(t[0].midi).toBe(parseNote('D2'));
    expect(getInstrument('xxx').id).toBe('chromatic');
    expect(getTuning(getInstrument('guitar'), 'nope')!.id).toBe('standard');
  });
  it('無料で使えるのはギターのレギュラー・半音下げ・ドロップD', () => {
    const free = getInstrument('guitar').tunings.filter((t) => !t.pro).map((t) => t.id);
    expect(free).toEqual(['standard', 'half-down', 'drop-d']);
  });
});

describe('なめらか化と完了判定', () => {
  it('外れ値を中央値で抑え、別の音には即追従する', () => {
    const s = new PitchSmoother();
    let v = 0;
    for (let i = 0; i < 10; i++) v = s.push(i === 5 ? 160 : 110, i * 20)!;
    expect(v).toBeCloseTo(110, 1);
    v = s.push(220, 300)!;
    v = s.push(220, 320)!;
    expect(v).toBeCloseTo(220, 0);
  });
  it('無音がしばらく続くとリセット', () => {
    const s = new PitchSmoother();
    s.push(110, 0);
    expect(s.push(null, 100)).toBeCloseTo(110);
    expect(s.push(null, 400)).toBeNull();
  });
  it('±3セント以内が 0.5 秒続いたら完了、途中で外れたらやり直し', () => {
    const p = new TuneProgress(2);
    expect(p.update(0, 1, 0)).toBeNull();
    expect(p.update(0, 8, 300)).toBeNull();
    expect(p.update(0, 2, 400)).toBeNull();
    expect(p.update(0, -2, 800)).toBeNull();
    expect(p.update(0, -1, 900)).toBe(0);
    expect(p.update(0, 0, 1000)).toBeNull();
    expect(p.allDone).toBe(false);
    p.update(1, 0, 1100);
    expect(p.update(1, 0, 1600)).toBe(1);
    expect(p.allDone).toBe(true);
  });
});

describe('Pro キー', () => {
  it('形式とチェック文字', () => {
    expect(isValidKey('TN-RMWN-4YYW-7CEN')).toBe(true);
    expect(isValidKey('tn-rmwn-4yyw-7cen')).toBe(true);
    expect(isValidKey('TN-RMWN-4YYW-7CEM')).toBe(false);
    expect(isValidKey('KB-RMWN-4YYW-7CEN')).toBe(false);
  });
});
