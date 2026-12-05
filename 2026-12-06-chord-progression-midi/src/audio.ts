// Web Audio によるシンプルな試聴(エレピ風パッド+ベース)。外部音源は使わない
import { bassNote, voiceChord, type Chord, type Step } from './theory';

const midiToHz = (n: number) => 440 * Math.pow(2, (n - 69) / 12);

export class Player {
  private ctx: AudioContext | null = null;
  private master: GainNode | null = null;
  private timer: number | null = null;
  private nextTime = 0;
  private index = 0;
  private prev: number[] | undefined;
  private uiTimers: number[] = [];
  playing = false;

  constructor(private onStep: (index: number) => void) {}

  private ensure(): AudioContext {
    if (!this.ctx) {
      this.ctx = new AudioContext();
      this.master = this.ctx.createGain();
      this.master.gain.value = 0.5;
      const comp = this.ctx.createDynamicsCompressor();
      this.master.connect(comp).connect(this.ctx.destination);
    }
    if (this.ctx.state === 'suspended') void this.ctx.resume();
    return this.ctx;
  }

  private voice(freq: number, start: number, dur: number, gain: number, type: OscillatorType, cutoff: number) {
    const ctx = this.ctx!;
    const osc = ctx.createOscillator();
    const osc2 = ctx.createOscillator();
    const filt = ctx.createBiquadFilter();
    const amp = ctx.createGain();
    osc.type = type;
    osc2.type = 'sine';
    osc.frequency.value = freq;
    osc2.frequency.value = freq * 1.003;
    filt.type = 'lowpass';
    filt.frequency.setValueAtTime(cutoff, start);
    filt.frequency.exponentialRampToValueAtTime(Math.max(300, cutoff * 0.4), start + dur);
    const end = start + dur;
    amp.gain.setValueAtTime(0.0001, start);
    amp.gain.exponentialRampToValueAtTime(gain, start + 0.015);
    amp.gain.exponentialRampToValueAtTime(gain * 0.45, start + 0.4);
    amp.gain.setValueAtTime(gain * 0.45, Math.max(start + 0.41, end - 0.08));
    amp.gain.exponentialRampToValueAtTime(0.0001, end + 0.25);
    osc.connect(filt);
    osc2.connect(filt);
    filt.connect(amp).connect(this.master!);
    osc.start(start);
    osc2.start(start);
    osc.stop(end + 0.3);
    osc2.stop(end + 0.3);
  }

  private playChordAt(chord: Chord, key: number, start: number, dur: number) {
    const notes = voiceChord(chord, key, this.prev);
    this.prev = notes;
    for (const n of notes) this.voice(midiToHz(n), start, dur, 0.09, 'triangle', 2600);
    this.voice(midiToHz(bassNote(chord, key)), start, dur, 0.22, 'triangle', 900);
  }

  /** 1つのコードだけ鳴らす(クリック時) */
  preview(chord: Chord, key: number) {
    const ctx = this.ensure();
    this.prev = undefined;
    this.playChordAt(chord, key, ctx.currentTime + 0.02, 1.2);
  }

  play(getSteps: () => Step[], getKey: () => number, getTempo: () => number) {
    const ctx = this.ensure();
    this.stop();
    this.playing = true;
    this.index = 0;
    this.prev = undefined;
    this.nextTime = ctx.currentTime + 0.08;
    const tick = () => {
      const steps = getSteps();
      if (steps.length === 0) return;
      while (this.nextTime < ctx.currentTime + 0.25) {
        const i = this.index % steps.length;
        const s = steps[i];
        const dur = (60 / getTempo()) * s.beats;
        this.playChordAt(s.chord, getKey(), this.nextTime, dur);
        const delay = Math.max(0, (this.nextTime - ctx.currentTime) * 1000);
        this.uiTimers.push(window.setTimeout(() => this.playing && this.onStep(i), delay));
        this.nextTime += dur;
        this.index++;
      }
    };
    tick();
    this.timer = window.setInterval(tick, 50);
  }

  stop() {
    this.playing = false;
    if (this.timer !== null) window.clearInterval(this.timer);
    this.timer = null;
    this.uiTimers.forEach((t) => window.clearTimeout(t));
    this.uiTimers = [];
    this.onStep(-1);
  }
}
