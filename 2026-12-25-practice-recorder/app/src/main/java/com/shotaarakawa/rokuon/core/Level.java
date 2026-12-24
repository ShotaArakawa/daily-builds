package com.shotaarakawa.rokuon.core;

/** 録音レベルの計算とメーターの動き(上がるのは即座・下がるのはゆっくり・ピークは少し保持)。 */
public final class Level {
    public static final double FLOOR_DB = -60;
    /** これ以上は音割れ扱い(フルスケールの 99.5%) */
    public static final int CLIP_SAMPLE = 32604;

    private Level() {}

    public static double toDb(double linear) {
        if (linear <= 0) return FLOOR_DB;
        return Math.max(FLOOR_DB, 20 * Math.log10(linear));
    }

    public static double peak(short[] s, int from, int to) {
        int m = 0;
        for (int i = from; i < to; i++) { int a = Math.abs(s[i]); if (a > m) m = a; }
        return m / 32768.0;
    }

    public static double rms(short[] s, int from, int to) {
        if (to <= from) return 0;
        double sum = 0;
        for (int i = from; i < to; i++) { double v = s[i] / 32768.0; sum += v * v; }
        return Math.sqrt(sum / (to - from));
    }

    public static boolean clipped(short[] s, int from, int to) {
        for (int i = from; i < to; i++) if (s[i] >= CLIP_SAMPLE || s[i] <= -CLIP_SAMPLE) return true;
        return false;
    }

    /** 0..1 のメーター位置(-60dB〜0dB を線形に) */
    public static float position(double db) {
        return (float) Math.max(0, Math.min(1, (db - FLOOR_DB) / -FLOOR_DB));
    }

    /** 録音レベルの目安。歌・楽器の練習録音で「小さすぎ/ちょうどいい/大きすぎ」を出す */
    public static String advice(double peakDb, boolean clip) {
        if (clip || peakDb > -1) return "大きすぎ(音割れ)。スマホを少し離して";
        if (peakDb < -30) return "小さめ。もう少し近づけて";
        return "ちょうどいい";
    }

    /** メーターの表示値(ブロックごとに update) */
    public static final class Meter {
        public static final double FALL_DB_PER_SEC = 24;
        public static final long HOLD_MS = 1500;
        public static final long CLIP_HOLD_MS = 2500;

        private double shown = FLOOR_DB, hold = FLOOR_DB;
        private long holdAge = 0, clipAge = Long.MAX_VALUE;

        public void update(double blockPeakDb, boolean blockClipped, long dtMs) {
            double fallen = shown - FALL_DB_PER_SEC * dtMs / 1000.0;
            shown = Math.max(blockPeakDb, Math.max(FLOOR_DB, fallen));
            holdAge += dtMs;
            if (blockPeakDb >= hold || holdAge > HOLD_MS) { hold = Math.max(blockPeakDb, shown); holdAge = 0; }
            clipAge = blockClipped ? 0 : (clipAge == Long.MAX_VALUE ? clipAge : clipAge + dtMs);
        }

        public double shownDb() { return shown; }
        public double holdDb() { return hold; }
        public boolean clipLit() { return clipAge <= CLIP_HOLD_MS; }

        public void reset() { shown = FLOOR_DB; hold = FLOOR_DB; holdAge = 0; clipAge = Long.MAX_VALUE; }
    }
}
