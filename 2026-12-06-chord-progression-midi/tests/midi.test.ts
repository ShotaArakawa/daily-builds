import { describe, expect, it } from 'vitest';
import { PPQ, buildMidi, vlq } from '../src/midi';
import { parseProgression } from '../src/theory';

function readTracks(b: Uint8Array) {
  const tracks: Uint8Array[] = [];
  let i = 14;
  while (i < b.length) {
    expect(String.fromCharCode(...b.slice(i, i + 4))).toBe('MTrk');
    const len = (b[i + 4] << 24) | (b[i + 5] << 16) | (b[i + 6] << 8) | b[i + 7];
    tracks.push(b.slice(i + 8, i + 8 + len));
    i += 8 + len;
  }
  return tracks;
}

/** トラックを走査して note on の数と最終tickを返す */
function scan(t: Uint8Array) {
  let i = 0;
  let tick = 0;
  let ons = 0;
  let offs = 0;
  while (i < t.length) {
    let d = 0;
    let byte: number;
    do {
      byte = t[i++];
      d = (d << 7) | (byte & 0x7f);
    } while (byte & 0x80);
    tick += d;
    const st = t[i++];
    if (st === 0xff) {
      i++;
      const len = t[i++];
      i += len;
    } else if ((st & 0xf0) === 0xc0) i += 1;
    else {
      if ((st & 0xf0) === 0x90) ons++;
      if ((st & 0xf0) === 0x80) offs++;
      i += 2;
    }
  }
  return { tick, ons, offs };
}

describe('MIDI', () => {
  it('VLQ', () => {
    expect(vlq(0)).toEqual([0x00]);
    expect(vlq(0x7f)).toEqual([0x7f]);
    expect(vlq(0x80)).toEqual([0x81, 0x00]);
    expect(vlq(480)).toEqual([0x83, 0x60]);
    expect(vlq(0x0fffffff)).toEqual([0xff, 0xff, 0xff, 0x7f]);
  });
  it('ヘッダとトラック構成', () => {
    const b = buildMidi(parseProgression('IV V IIIm VIm'), { key: 0, tempo: 120 });
    expect(String.fromCharCode(...b.slice(0, 4))).toBe('MThd');
    expect(b[9]).toBe(1); // format 1
    expect(b[11]).toBe(3); // 3 tracks
    expect((b[12] << 8) | b[13]).toBe(PPQ);
    expect(readTracks(b)).toHaveLength(3);
  });
  it('テンポ120 = 500000µs', () => {
    const b = buildMidi(parseProgression('I'), { key: 0, tempo: 120 });
    const conductor = readTracks(b)[0];
    const idx = conductor.findIndex((x, i) => x === 0xff && conductor[i + 1] === 0x51);
    expect((conductor[idx + 3] << 16) | (conductor[idx + 4] << 8) | conductor[idx + 5]).toBe(500000);
  });
  it('白玉: ノート数と長さ', () => {
    const steps = parseProgression('IM7 VIm7 IIm7 V7');
    const [, chords, bass] = readTracks(buildMidi(steps, { key: 0, tempo: 100, loops: 2 }));
    const c = scan(chords);
    expect(c.ons).toBe(4 * 4 * 2);
    expect(c.offs).toBe(c.ons);
    const bs = scan(bass);
    expect(bs.ons).toBe(8);
    expect(bs.tick).toBeLessThanOrEqual(16 * PPQ * 2);
    expect(bs.tick).toBeGreaterThan(16 * PPQ * 2 - PPQ);
  });
  it('アルペジオと4分刻み', () => {
    const steps = parseProgression('I IV');
    expect(scan(readTracks(buildMidi(steps, { key: 0, tempo: 100, pattern: 'arp' }))[1]).ons).toBe(16);
    expect(scan(readTracks(buildMidi(steps, { key: 0, tempo: 100, pattern: 'pop' }))[1]).ons).toBe(4 * 3 * 2);
  });
});
