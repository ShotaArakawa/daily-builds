// 検出値のゆらぎを抑え、「合っている状態が続いたら弦に ✓ を付ける」状態を管理する(DOM に依存しない)
import { freqToMidi } from './music/notes';

export const IN_TUNE_CENTS = 3;
export const HOLD_MS = 500;

export class PitchSmoother {
  private recent: number[] = [];
  private value: number | null = null;
  private lastAt = -Infinity;
  private jumps = 0;

  constructor(private size = 5, private alpha = 0.35, private resetMs = 250) {}

  /** 検出した周波数を入れて、なめらかにした周波数を返す。null は無音 */
  push(freq: number | null, now: number): number | null {
    if (freq === null) {
      if (now - this.lastAt > this.resetMs) this.reset();
      return this.value;
    }
    this.lastAt = now;
    const midi = freqToMidi(freq);
    // 半音以上離れた値が 2 回続いたら(別の弦を弾いた)、中央値を待たずにすぐ追従する。1 回だけなら外れ値として扱う
    if (this.value !== null && Math.abs(freqToMidi(this.value) - midi) > 0.5) {
      this.jumps++;
      if (this.jumps < 2) return this.value;
      this.recent = [];
    }
    this.jumps = 0;
    this.recent.push(midi);
    if (this.recent.length > this.size) this.recent.shift();
    const sorted = [...this.recent].sort((a, b) => a - b);
    const med = sorted[Math.floor(sorted.length / 2)];
    if (this.value === null || this.recent.length === 1) {
      this.value = freq;
    } else {
      const cur = freqToMidi(this.value);
      this.value = 440 * Math.pow(2, (cur + this.alpha * (med - cur) - 69) / 12);
    }
    return this.value;
  }

  reset(): void {
    this.recent = [];
    this.value = null;
    this.jumps = 0;
  }
}

/** 弦ごとに「±3セント以内が 0.5 秒続いた」ら完了にする */
export class TuneProgress {
  done: boolean[];
  private since: (number | null)[];

  constructor(count: number) {
    this.done = Array(count).fill(false);
    this.since = Array(count).fill(null);
  }

  /** 戻り値: この呼び出しで新しく完了した弦のインデックス(なければ null) */
  update(index: number | null, cents: number | null, now: number): number | null {
    for (let i = 0; i < this.since.length; i++) if (i !== index) this.since[i] = null;
    if (index === null || cents === null || Math.abs(cents) > IN_TUNE_CENTS) {
      if (index !== null) this.since[index] = null;
      return null;
    }
    if (this.since[index] === null) this.since[index] = now;
    if (!this.done[index] && now - this.since[index]! >= HOLD_MS) {
      this.done[index] = true;
      return index;
    }
    return null;
  }

  get allDone(): boolean {
    return this.done.length > 0 && this.done.every(Boolean);
  }

  reset(count = this.done.length): void {
    this.done = Array(count).fill(false);
    this.since = Array(count).fill(null);
  }
}
