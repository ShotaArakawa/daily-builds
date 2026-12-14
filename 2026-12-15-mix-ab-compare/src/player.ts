// 複数の音源を同時に鳴らし、ゲインだけを切り替えることで「同じ位置のまま瞬時に A/B 切り替え」する再生エンジン
import { dbToGain } from './dsp/match';

export interface PlayerTrack {
  buffer: AudioBuffer;
  /** この曲の内容が基準(1曲目)より何秒遅れているか */
  offset: number;
  /** 音量合わせのゲイン(dB) */
  gainDb: number;
}

const XFADE = 0.006; // 切り替えのクロスフェード(秒)。プチッというノイズを防ぐ

export class Player {
  readonly ctx: AudioContext;
  private master: GainNode;
  private tracks: PlayerTrack[] = [];
  private gains: GainNode[] = [];
  private sources: AudioBufferSourceNode[] = [];
  private active = 0;
  private playing = false;
  private startedAt = 0; // ctx 時刻
  private startPos = 0; // 再生開始時の曲内位置(基準トラックの秒)
  private pausedPos = 0;
  loop: { a: number; b: number } | null = null;
  onEnded: (() => void) | null = null;

  constructor(ctx: AudioContext) {
    this.ctx = ctx;
    this.master = ctx.createGain();
    this.master.connect(ctx.destination);
  }

  setTracks(tracks: PlayerTrack[]): void {
    const pos = this.position();
    const was = this.playing;
    this.stopSources();
    this.tracks = tracks;
    for (const g of this.gains) g.disconnect();
    this.gains = tracks.map(() => {
      const g = this.ctx.createGain();
      g.connect(this.master);
      return g;
    });
    if (this.active >= tracks.length) this.active = 0;
    this.applyGains(true);
    this.pausedPos = Math.min(pos, this.duration());
    if (was && tracks.length) this.play(this.pausedPos);
    else this.playing = false;
  }

  /** 基準の長さ(いちばん長い曲) */
  duration(): number {
    return this.tracks.reduce((m, t) => Math.max(m, t.buffer.duration - t.offset), 0);
  }

  isPlaying(): boolean {
    return this.playing;
  }

  activeIndex(): number {
    return this.active;
  }

  select(i: number): void {
    if (i < 0 || i >= this.tracks.length) return;
    this.active = i;
    this.applyGains(false);
  }

  /** 音量合わせのゲインだけ更新する(再生は止めない) */
  updateGains(gainsDb: number[]): void {
    gainsDb.forEach((g, i) => {
      if (this.tracks[i]) this.tracks[i].gainDb = g;
    });
    this.applyGains(false);
  }

  private applyGains(immediate: boolean): void {
    const now = this.ctx.currentTime;
    this.gains.forEach((g, i) => {
      const target = i === this.active ? dbToGain(this.tracks[i].gainDb) : 0;
      g.gain.cancelScheduledValues(now);
      if (immediate) g.gain.value = target;
      else {
        g.gain.setValueAtTime(g.gain.value, now);
        g.gain.linearRampToValueAtTime(target, now + XFADE);
      }
    });
  }

  position(): number {
    if (!this.playing) return this.pausedPos;
    let p = this.startPos + (this.ctx.currentTime - this.startedAt);
    if (this.loop && p >= this.loop.b) {
      const len = this.loop.b - this.loop.a;
      p = this.loop.a + ((p - this.loop.a) % len);
    }
    return Math.max(0, p);
  }

  play(from = this.pausedPos): void {
    if (!this.tracks.length) return;
    void this.ctx.resume();
    this.stopSources();
    if (this.loop && (from < this.loop.a || from >= this.loop.b)) from = this.loop.a;
    if (from >= this.duration()) from = 0;
    const t0 = this.ctx.currentTime + 0.05;
    this.sources = this.tracks.map((t, i) => {
      const src = this.ctx.createBufferSource();
      src.buffer = t.buffer;
      src.connect(this.gains[i]);
      const at = from + t.offset; // この曲の中での位置
      if (this.loop) {
        src.loop = true;
        src.loopStart = Math.max(0, this.loop.a + t.offset);
        src.loopEnd = Math.min(t.buffer.duration, this.loop.b + t.offset);
      }
      if (at >= 0) {
        if (at < t.buffer.duration) src.start(t0, at);
      } else src.start(t0 - at, 0); // 頭が足りない分だけ遅らせて鳴らす
      return src;
    });
    this.startedAt = t0;
    this.startPos = from;
    this.playing = true;
    const len = this.duration() - from;
    if (!this.loop) {
      const ref = this.sources[0];
      // いちばん長い曲が終わったら停止扱い
      window.clearTimeout(this.endTimer);
      this.endTimer = window.setTimeout(() => {
        if (this.playing && this.sources[0] === ref) {
          this.stopSources();
          this.playing = false;
          this.pausedPos = 0;
          this.onEnded?.();
        }
      }, (len + 0.1) * 1000);
    }
  }
  private endTimer = 0;

  pause(): void {
    if (!this.playing) return;
    this.pausedPos = this.position();
    this.stopSources();
    this.playing = false;
  }

  seek(pos: number): void {
    const p = Math.max(0, Math.min(pos, this.duration()));
    if (this.playing) this.play(p);
    else this.pausedPos = p;
  }

  setLoop(loop: { a: number; b: number } | null): void {
    this.loop = loop && loop.b - loop.a >= 0.2 ? loop : null;
    if (this.playing) this.play(this.position());
  }

  private stopSources(): void {
    window.clearTimeout(this.endTimer);
    for (const s of this.sources) {
      try {
        s.stop();
      } catch {
        /* 未開始・停止済み */
      }
      s.disconnect();
    }
    this.sources = [];
  }
}
