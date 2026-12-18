package com.shotaarakawa.mimicopi.core;

/** 「5秒戻す」「5秒進む」など移動ボタンの計算。ループ中は区間の中に留める。 */
public final class Seek {
    private Seek() {}

    /** 戻す秒数の選択肢(設定で選ぶ) */
    public static final int[] BACK_CHOICES_SEC = {2, 3, 5, 10};

    /**
     * pos から deltaMs 動かした位置。曲の頭・終わりで止まる。
     * ループ ON のときは A〜B の中に留める(戻しすぎて区間の外に出ないように)。
     */
    public static long by(long pos, long deltaMs, long duration, Loop loop) {
        long p = pos + deltaMs;
        long lo = 0;
        long hi = duration > 0 ? duration : Long.MAX_VALUE;
        if (loop != null && loop.enabled) {
            lo = loop.a;
            hi = Math.min(hi, loop.b);
        }
        if (p < lo) p = lo;
        if (p > hi) p = hi;
        return p;
    }

    /** 波形タップ位置(0..1)→ ms */
    public static long fromFraction(float fraction, long duration) {
        if (duration <= 0) return 0;
        float f = Math.max(0f, Math.min(1f, fraction));
        return Math.round((double) f * duration);
    }

    /**
     * 戻す量(曲の中の ms)。通常は「曲の中で n 秒」。
     * scaleWithSpeed のときは、速度を落としている分だけ縮める
     * (50% で曲中 5 秒戻すと聞き直しに 10 秒かかり、戻りすぎに感じるため)。最短 1 秒。
     */
    public static long backAmountMs(int seconds, float speed, boolean scaleWithSpeed) {
        long base = seconds * 1000L;
        if (!scaleWithSpeed || speed >= 1f) return base;
        return Math.max(1000L, Math.round(base * Math.max(Tempo.MIN_SPEED, speed)));
    }
}
