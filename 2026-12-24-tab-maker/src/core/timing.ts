// 再生用のタイミング計算と MIDI 書き出し
import { INSTRUMENTS, type Score } from './model';

export interface NoteEvent {
  time: number; // 秒
  dur: number; // 秒
  midi: number;
  tech?: string;
}

export interface ColTime {
  m: number;
  c: number;
  time: number;
  dur: number;
}

const sixteenthSec = (bpm: number) => 60 / bpm / 4;

export function schedule(sc: Score): { notes: NoteEvent[]; cols: ColTime[]; total: number } {
  const step = sixteenthSec(sc.bpm);
  const notes: NoteEvent[] = [];
  const cols: ColTime[] = [];
  let t = 0;
  sc.measures.forEach((meas, m) => {
    meas.cols.forEach((col, c) => {
      const dur = col.d * step;
      cols.push({ m, c, time: t, dur });
      col.n.forEach((cell, s) => {
        if (cell && cell.f >= 0) notes.push({ time: t, dur, midi: sc.tuning[s] + cell.f, ...(cell.t ? { tech: cell.t } : {}) });
      });
      t += dur;
    });
  });
  return { notes, cols, total: t };
}

// ---- Standard MIDI File(フォーマット0・1トラック)----
const PPQ = 480;

function vlq(n: number): number[] {
  const bytes = [n & 0x7f];
  while ((n >>= 7)) bytes.unshift((n & 0x7f) | 0x80);
  return bytes;
}

const u32 = (n: number) => [(n >>> 24) & 255, (n >>> 16) & 255, (n >>> 8) & 255, n & 255];
const ascii = (s: string) => Array.from(s, (c) => c.charCodeAt(0));

export function toMidi(sc: Score): Uint8Array {
  const tick16 = PPQ / 4;
  type Ev = { tick: number; order: number; bytes: number[] };
  const evs: Ev[] = [];
  const mpq = Math.round(60_000_000 / sc.bpm);
  evs.push({ tick: 0, order: 0, bytes: [0xff, 0x51, 0x03, (mpq >> 16) & 255, (mpq >> 8) & 255, mpq & 255] });
  evs.push({ tick: 0, order: 0, bytes: [0xff, 0x58, 0x04, sc.beats, 2, 24, 8] });
  evs.push({ tick: 0, order: 0, bytes: [0xc0, INSTRUMENTS[sc.inst].program] });
  let tick = 0;
  for (const meas of sc.measures) {
    for (const col of meas.cols) {
      const len = col.d * tick16;
      col.n.forEach((cell, s) => {
        if (!cell || cell.f < 0) return;
        const note = Math.max(0, Math.min(127, sc.tuning[s] + cell.f));
        evs.push({ tick, order: 2, bytes: [0x90, note, 96] });
        evs.push({ tick: tick + Math.max(1, len - 10), order: 1, bytes: [0x80, note, 0] });
      });
      tick += len;
    }
  }
  evs.sort((a, b) => a.tick - b.tick || a.order - b.order);
  const track: number[] = [];
  let last = 0;
  for (const e of evs) {
    track.push(...vlq(e.tick - last), ...e.bytes);
    last = e.tick;
  }
  track.push(0, 0xff, 0x2f, 0x00);
  const header = [...ascii('MThd'), ...u32(6), 0, 0, 0, 1, (PPQ >> 8) & 255, PPQ & 255];
  return new Uint8Array([...header, ...ascii('MTrk'), ...u32(track.length), ...track]);
}
