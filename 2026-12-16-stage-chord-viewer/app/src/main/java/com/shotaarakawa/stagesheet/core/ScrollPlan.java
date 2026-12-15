package com.shotaarakawa.stagesheet.core;

/**
 * 自動スクロールの速さ。曲の長さ({duration:})があればそれで最後まで流れるように、
 * なければテンポ({tempo:})と歌詞の行数から長さを見積もる(1行 ≒ 4/4 で2小節)。
 * 最初の画面はイントロの間とどめる(リードイン)。
 */
public final class ScrollPlan {
    private ScrollPlan() {}

    public static final int DEFAULT_SEC = 180;
    public static final float MIN_SPEED = 0.5f;
    public static final float MAX_SPEED = 2.0f;

    /** 曲の長さ(秒)。わからなければ 180 秒 */
    public static int durationSec(Song s) {
        if (s.durationSec > 0) return s.durationSec;
        if (s.tempo > 0 && s.lyricLineCount() > 0) {
            int sec = Math.round(s.lyricLineCount() * 8 * 60f / s.tempo);
            return Math.max(60, Math.min(600, sec));
        }
        return DEFAULT_SEC;
    }

    /** 最初の画面をとどめる秒数(長さの 8%、最大 15 秒) */
    public static float leadInSec(int durationSec) {
        return Math.min(15f, durationSec * 0.08f);
    }

    /** 1秒あたりのスクロール量(px)。speed は 0.5〜2.0 の倍率 */
    public static float pxPerSec(int contentPx, int viewportPx, int durationSec, float speed) {
        int travel = Math.max(0, contentPx - viewportPx);
        if (travel == 0) return 0;
        float sec = Math.max(10f, durationSec - leadInSec(durationSec));
        return travel / sec * clampSpeed(speed);
    }

    public static float clampSpeed(float v) {
        if (Float.isNaN(v)) return 1f;
        return Math.max(MIN_SPEED, Math.min(MAX_SPEED, v));
    }

    /** 倍率を 0.1 刻みで上げ下げ(浮動小数の誤差を残さない) */
    public static float step(float speed, int dir) {
        return clampSpeed(Math.round((clampSpeed(speed) + dir * 0.1f) * 10f) / 10f);
    }
}
