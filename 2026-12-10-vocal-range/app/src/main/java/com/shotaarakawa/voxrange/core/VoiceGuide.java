package com.shotaarakawa.voxrange.core;

/**
 * 測った音域に近い声種の「目安」。合唱でよく使われる大まかな音域との重なりで選ぶ。
 * 声種は音色や換声点でも決まるので、画面では必ず「目安」と表示する。
 */
public final class VoiceGuide {
    private VoiceGuide() {}

    public enum Type {
        BASS(40, 64),          // E2–E4
        BARITONE(43, 67),      // G2–G4
        TENOR(48, 72),         // C3–C5
        ALTO(53, 77),          // F3–F5
        MEZZO_SOPRANO(57, 81), // A3–A5
        SOPRANO(60, 84);       // C4–C6

        public final int low;
        public final int high;

        Type(int low, int high) {
            this.low = low;
            this.high = high;
        }
    }

    /**
     * 自分の音域が最もよく重なる声種。重なりが同じなら中心が近い方。
     * 幅が 5 半音未満(測定が不十分)なら null。
     */
    public static Type closest(int low, int high) {
        if (high - low < 5) return null;
        Type best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        double center = (low + high) / 2.0;
        for (Type t : Type.values()) {
            int overlap = Math.min(high, t.high) - Math.max(low, t.low);
            double score = overlap - 0.01 * Math.abs(center - (t.low + t.high) / 2.0);
            if (score > bestScore) {
                bestScore = score;
                best = t;
            }
        }
        return best;
    }
}
