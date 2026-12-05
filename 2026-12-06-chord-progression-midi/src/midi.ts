// 標準MIDIファイル(SMF Format 1)を依存ライブラリなしで書き出す
import { bassNote, voiceChord, type Step } from './theory';

export const PPQ = 480;

export type Pattern = 'block' | 'arp' | 'pop';

export interface MidiOptions {
  key: number;
  tempo: number;
  pattern?: Pattern; // block: 全音符で白玉 / arp: 8分アルペジオ / pop: 4分刻み
  loops?: number; // 何周書き出すか
}

/** 可変長数値(VLQ) */
export function vlq(n: number): number[] {
  if (n < 0) throw new Error('負の値はVLQにできません');
  const bytes = [n & 0x7f];
  n >>>= 7;
  while (n > 0) {
    bytes.unshift((n & 0x7f) | 0x80);
    n >>>= 7;
  }
  return bytes;
}

interface NoteEvent {
  tick: number;
  on: boolean;
  note: number;
  vel: number;
}

function track(name: string, channel: number, program: number | null, events: NoteEvent[], extra: number[] = []): number[] {
  const data: number[] = [];
  const nameBytes = Array.from(new TextEncoder().encode(name));
  data.push(0x00, 0xff, 0x03, ...vlq(nameBytes.length), ...nameBytes);
  data.push(...extra);
  if (program !== null) data.push(0x00, 0xc0 | channel, program);
  // 同じtickでは note off を先に
  events.sort((a, b) => a.tick - b.tick || Number(a.on) - Number(b.on));
  let last = 0;
  for (const e of events) {
    data.push(...vlq(e.tick - last), (e.on ? 0x90 : 0x80) | channel, e.note & 0x7f, e.on ? e.vel : 0x40);
    last = e.tick;
  }
  data.push(0x00, 0xff, 0x2f, 0x00);
  const len = data.length;
  return [0x4d, 0x54, 0x72, 0x6b, (len >>> 24) & 0xff, (len >>> 16) & 0xff, (len >>> 8) & 0xff, len & 0xff, ...data];
}

function note(events: NoteEvent[], n: number, start: number, len: number, vel: number) {
  events.push({ tick: start, on: true, note: n, vel }, { tick: start + Math.max(1, len), on: false, note: n, vel: 0 });
}

/** コード進行 → MIDIファイルのバイト列 */
export function buildMidi(steps: Step[], opts: MidiOptions): Uint8Array {
  const pattern = opts.pattern ?? 'block';
  const loops = Math.max(1, opts.loops ?? 1);
  const chordEv: NoteEvent[] = [];
  const bassEv: NoteEvent[] = [];
  let tick = 0;
  let prev: number[] | undefined;
  for (let l = 0; l < loops; l++) {
    for (const s of steps) {
      const len = Math.round(s.beats * PPQ);
      const voicing = voiceChord(s.chord, opts.key, prev);
      prev = voicing;
      if (pattern === 'block') {
        for (const n of voicing) note(chordEv, n, tick, len - 10, 80);
      } else if (pattern === 'pop') {
        for (let b = 0; b < s.beats; b++) for (const n of voicing) note(chordEv, n, tick + b * PPQ, PPQ - 60, b % 2 === 0 ? 84 : 70);
      } else {
        const seq = voicing.concat(voicing.slice(1, -1).reverse());
        const eighth = PPQ / 2;
        for (let i = 0; i < s.beats * 2; i++) note(chordEv, seq[i % seq.length], tick + i * eighth, eighth - 10, i % 2 === 0 ? 82 : 68);
      }
      note(bassEv, bassNote(s.chord, opts.key), tick, len - 20, 90);
      tick += len;
    }
  }

  const usPerBeat = Math.round(60_000_000 / Math.max(20, Math.min(300, opts.tempo)));
  const tempoMeta = [0x00, 0xff, 0x51, 0x03, (usPerBeat >>> 16) & 0xff, (usPerBeat >>> 8) & 0xff, usPerBeat & 0xff];
  const timeSig = [0x00, 0xff, 0x58, 0x04, 4, 2, 24, 8];
  const conductor = track('ChordRoll', 0, null, [], [...tempoMeta, ...timeSig]);
  const chords = track('Chords', 0, 0, chordEv); // Acoustic Grand Piano
  const bass = track('Bass', 1, 33, bassEv); // Electric Bass (finger)

  const header = [0x4d, 0x54, 0x68, 0x64, 0, 0, 0, 6, 0, 1, 0, 3, (PPQ >>> 8) & 0xff, PPQ & 0xff];
  return new Uint8Array([...header, ...conductor, ...chords, ...bass]);
}
