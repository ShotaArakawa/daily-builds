// 動画用の音声をブラウザなしで合成して WAV にする(エレピ風コード+ベース+軽いドラム)
import { bassNote, voiceChord, type Step } from '../theory';

export const SAMPLE_RATE = 44100;

const midiToHz = (n: number) => 440 * Math.pow(2, (n - 69) / 12);

/** 減衰する倍音を足したエレピ風の音 */
function addNote(buf: Float32Array, start: number, dur: number, freq: number, gain: number, bright: number) {
  const sr = SAMPLE_RATE;
  const s0 = Math.floor(start * sr);
  const release = 0.25;
  const len = Math.floor((dur + release) * sr);
  const harmonics = [1, 0.5 * bright, 0.25 * bright, 0.12 * bright];
  for (let i = 0; i < len && s0 + i < buf.length; i++) {
    const t = i / sr;
    let env = t < 0.006 ? t / 0.006 : 0.35 + 0.65 * Math.exp(-(t - 0.006) / 0.35);
    if (t > dur) env *= Math.max(0, 1 - (t - dur) / release);
    let v = 0;
    for (let h = 0; h < harmonics.length; h++) {
      if (harmonics[h] === 0) continue;
      // 高い倍音ほど早く減衰
      v += harmonics[h] * Math.exp(-t * (h * 2.2)) * Math.sin(2 * Math.PI * freq * (h + 1) * t);
    }
    buf[s0 + i] += v * env * gain;
  }
}

function addKick(buf: Float32Array, start: number, gain: number) {
  const s0 = Math.floor(start * SAMPLE_RATE);
  let phase = 0;
  for (let i = 0; i < SAMPLE_RATE * 0.35 && s0 + i < buf.length; i++) {
    const t = i / SAMPLE_RATE;
    const f = 45 + 90 * Math.exp(-t / 0.04);
    phase += (2 * Math.PI * f) / SAMPLE_RATE;
    buf[s0 + i] += Math.sin(phase) * Math.exp(-t / 0.12) * gain;
  }
}

function addHat(buf: Float32Array, start: number, gain: number, rand: () => number) {
  const s0 = Math.floor(start * SAMPLE_RATE);
  let prev = 0;
  for (let i = 0; i < SAMPLE_RATE * 0.05 && s0 + i < buf.length; i++) {
    const t = i / SAMPLE_RATE;
    const noise = rand() * 2 - 1;
    const hp = noise - prev; // 簡易ハイパス
    prev = noise;
    buf[s0 + i] += hp * Math.exp(-t / 0.012) * gain;
  }
}

export interface RenderOptions {
  key: number;
  tempo: number;
  loops: number;
  tail: number; // 最後に足す余韻(秒)
  drums?: boolean;
}

/** モノラルの音声サンプルを作る(ピーク -1dBFS に正規化) */
export function renderAudio(steps: Step[], opts: RenderOptions): Float32Array {
  const beat = 60 / opts.tempo;
  const loopBeats = steps.reduce((a, s) => a + s.beats, 0);
  const total = loopBeats * beat * opts.loops + opts.tail;
  const buf = new Float32Array(Math.ceil(total * SAMPLE_RATE));
  let seed = 12345;
  const rand = () => ((seed = (seed * 1103515245 + 12345) >>> 0) / 4294967296);
  let t = 0;
  let prev: number[] | undefined;
  for (let l = 0; l < opts.loops; l++) {
    for (const s of steps) {
      const dur = s.beats * beat;
      const voicing = voiceChord(s.chord, opts.key, prev);
      prev = voicing;
      // コードは拍頭で白玉+2拍目裏で軽く弾き直し
      for (const n of voicing) addNote(buf, t, dur - 0.02, midiToHz(n), 0.12, 0.8);
      if (s.beats >= 2) for (const n of voicing) addNote(buf, t + beat * 1.5, dur - beat * 1.5 - 0.02, midiToHz(n), 0.05, 0.5);
      // ベース(8分の弾み)
      const b = midiToHz(bassNote(s.chord, opts.key));
      for (let i = 0; i < s.beats; i++) addNote(buf, t + i * beat, beat * 0.9, b, i === 0 ? 0.32 : 0.22, 0.3);
      if (opts.drums !== false) {
        for (let i = 0; i < s.beats; i++) {
          if (i % 2 === 0) addKick(buf, t + i * beat, 0.5);
          addHat(buf, t + i * beat + beat / 2, 0.08, rand);
          addHat(buf, t + i * beat, 0.04, rand);
        }
      }
      t += dur;
    }
  }
  // 最後に1拍目のコードで締める
  const end = voiceChord(steps[0].chord, opts.key, prev);
  for (const n of end) addNote(buf, t, opts.tail - 0.3, midiToHz(n), 0.1, 0.6);
  addNote(buf, t, opts.tail - 0.3, midiToHz(bassNote(steps[0].chord, opts.key)), 0.3, 0.3);

  let peak = 0;
  for (const v of buf) peak = Math.max(peak, Math.abs(v));
  const g = peak > 0 ? 0.89 / peak : 1;
  for (let i = 0; i < buf.length; i++) buf[i] *= g;
  return buf;
}

/** 16bit モノラル WAV */
export function toWav(samples: Float32Array): Uint8Array {
  const data = samples.length * 2;
  const out = new Uint8Array(44 + data);
  const v = new DataView(out.buffer);
  const str = (o: number, s: string) => [...s].forEach((c, i) => v.setUint8(o + i, c.charCodeAt(0)));
  str(0, 'RIFF');
  v.setUint32(4, 36 + data, true);
  str(8, 'WAVE');
  str(12, 'fmt ');
  v.setUint32(16, 16, true);
  v.setUint16(20, 1, true);
  v.setUint16(22, 1, true);
  v.setUint32(24, SAMPLE_RATE, true);
  v.setUint32(28, SAMPLE_RATE * 2, true);
  v.setUint16(32, 2, true);
  v.setUint16(34, 16, true);
  str(36, 'data');
  v.setUint32(40, data, true);
  for (let i = 0; i < samples.length; i++) v.setInt16(44 + i * 2, Math.max(-1, Math.min(1, samples[i])) * 32767, true);
  return out;
}
