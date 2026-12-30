package com.shotaarakawa.tatan.core;

/** テンポの上げ下げ。合格(85 点以上)で +5、50 点未満で −5(Pro の「自動で上げる」)。 */
public final class Ladder {
    private Ladder() {}

    public static final int MIN_BPM = 40;
    public static final int MAX_BPM = 240;
    public static final int STEP = 5;

    public static int clamp(int bpm) { return Math.max(MIN_BPM, Math.min(MAX_BPM, bpm)); }

    public static int next(int bpm, int score) {
        if (score >= Scorer.PASS) return clamp(bpm + STEP);
        if (score < 50) return clamp(bpm - STEP);
        return clamp(bpm);
    }
}
