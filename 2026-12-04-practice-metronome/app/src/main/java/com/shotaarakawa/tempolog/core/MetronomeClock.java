package com.shotaarakawa.tempolog.core;

/**
 * サンプル単位で正確にクリック位置を決めるメトロノームの時計(Android 非依存)。
 *
 * 次のクリックまでのフレーム数を double で持ち回すので、
 * 1クリックあたりのフレーム数が整数で割り切れないテンポ(例: 137 BPM)でも
 * 長時間鳴らしたときにズレが蓄積しない。
 */
public final class MetronomeClock {

    public static final int MIN_BPM = 30;
    public static final int MAX_BPM = 300;

    public enum TickType { ACCENT, BEAT, SUB }

    /** クリックが発生したときに呼ばれる。offset はバッファ先頭からのフレーム位置。 */
    public interface TickListener {
        void onTick(int offset, TickType type, int beatInBar, long tickIndex);
    }

    private final int sampleRate;
    private volatile double bpm = 120;
    private volatile int beatsPerBar = 4;
    private volatile int subdivision = 1;
    private volatile boolean accentFirstBeat = true;

    private long tickIndex = 0;
    private double nextTickFrame = 0; // 現在のバッファ先頭から見た次クリック位置

    public MetronomeClock(int sampleRate) {
        if (sampleRate <= 0) throw new IllegalArgumentException("sampleRate");
        this.sampleRate = sampleRate;
    }

    public static int clampBpm(double bpm) {
        long r = Math.round(bpm);
        return (int) Math.max(MIN_BPM, Math.min(MAX_BPM, r));
    }

    public static double framesPerTick(int sampleRate, double bpm, int subdivision) {
        return sampleRate * 60.0 / bpm / subdivision;
    }

    public void setBpm(double bpm) { this.bpm = Math.max(MIN_BPM, Math.min(MAX_BPM, bpm)); }
    public double getBpm() { return bpm; }

    public void setBeatsPerBar(int n) { this.beatsPerBar = Math.max(1, Math.min(12, n)); }
    public int getBeatsPerBar() { return beatsPerBar; }

    /** 1拍の分割数(1=4分, 2=8分, 3=3連, 4=16分)。 */
    public void setSubdivision(int n) { this.subdivision = Math.max(1, Math.min(4, n)); }
    public int getSubdivision() { return subdivision; }

    public void setAccentFirstBeat(boolean on) { this.accentFirstBeat = on; }
    public boolean isAccentFirstBeat() { return accentFirstBeat; }

    /** 再生開始前に呼ぶ。最初のクリックはバッファ先頭(offset 0)。 */
    public void reset() {
        tickIndex = 0;
        nextTickFrame = 0;
    }

    public TickType typeOf(long tick) {
        int sub = subdivision;
        if (tick % sub != 0) return TickType.SUB;
        long beat = (tick / sub) % beatsPerBar;
        return (beat == 0 && accentFirstBeat) ? TickType.ACCENT : TickType.BEAT;
    }

    public int beatInBar(long tick) {
        return (int) ((tick / subdivision) % beatsPerBar);
    }

    /** frames 分だけ時計を進め、その範囲で起きるクリックを listener に通知する。 */
    public void process(int frames, TickListener listener) {
        while (nextTickFrame < frames) {
            int offset = (int) Math.floor(nextTickFrame);
            if (listener != null) listener.onTick(offset, typeOf(tickIndex), beatInBar(tickIndex), tickIndex);
            tickIndex++;
            nextTickFrame += framesPerTick(sampleRate, bpm, subdivision);
        }
        nextTickFrame -= frames;
    }

    public int getSampleRate() { return sampleRate; }
}
