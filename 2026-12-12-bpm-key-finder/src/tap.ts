// タップテンポ(DOM 非依存)。間隔の中央値から BPM を出し、2秒あくとリセットする。
export class TapTempo {
  private taps: number[] = [];
  constructor(private readonly resetMs = 2000, private readonly maxTaps = 16) {}

  /** タップした時刻(ms)を渡すと、2回目以降は BPM を返す */
  tap(now: number): number | null {
    const last = this.taps[this.taps.length - 1];
    if (last !== undefined && now - last > this.resetMs) this.taps = [];
    this.taps.push(now);
    if (this.taps.length > this.maxTaps) this.taps.shift();
    return this.bpm();
  }

  bpm(): number | null {
    if (this.taps.length < 2) return null;
    const iv: number[] = [];
    for (let i = 1; i < this.taps.length; i++) iv.push(this.taps[i] - this.taps[i - 1]);
    iv.sort((a, b) => a - b);
    const mid = iv.length >> 1;
    const median = iv.length % 2 ? iv[mid] : (iv[mid - 1] + iv[mid]) / 2;
    if (median <= 0) return null;
    return Math.round((60000 / median) * 10) / 10;
  }

  get count(): number {
    return this.taps.length;
  }

  reset(): void {
    this.taps = [];
  }
}
