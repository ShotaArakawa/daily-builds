package com.shotaarakawa.tempolog.core;

/**
 * タップテンポ。直近最大6回のタップ間隔の平均から BPM を出す。
 * 2秒以上あいたら新しいタップ列として数え直す。
 */
public final class TapTempo {

    public static final long RESET_GAP_MS = 2000;
    private static final int MAX_TAPS = 6;

    private final long[] taps = new long[MAX_TAPS];
    private int count = 0;

    /** タップを記録する。BPM が決まれば返し、まだなら -1。 */
    public int tap(long nowMs) {
        if (count > 0 && nowMs - taps[count - 1] > RESET_GAP_MS) count = 0;
        if (count > 0 && nowMs <= taps[count - 1]) return -1; // 時刻の逆行は無視
        if (count == MAX_TAPS) {
            System.arraycopy(taps, 1, taps, 0, MAX_TAPS - 1);
            count--;
        }
        taps[count++] = nowMs;
        if (count < 2) return -1;
        double avg = (double) (taps[count - 1] - taps[0]) / (count - 1);
        return MetronomeClock.clampBpm(60000.0 / avg);
    }

    public void reset() { count = 0; }

    public int tapCount() { return count; }
}
