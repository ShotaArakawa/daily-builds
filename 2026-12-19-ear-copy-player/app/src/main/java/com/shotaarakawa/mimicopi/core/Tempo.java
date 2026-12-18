package com.shotaarakawa.mimicopi.core;

import java.util.Locale;

/**
 * 再生速度(音程はそのまま)とキー(半音+セント)。
 * Android の PlaybackParams に渡す speed / pitch の値をここで計算する。
 */
public final class Tempo {
    private Tempo() {}

    /** 速度の範囲。0.25 未満は端末によって音が崩れるので下限にする。 */
    public static final float MIN_SPEED = 0.25f;
    public static final float MAX_SPEED = 1.50f;
    public static final float SPEED_STEP = 0.05f;
    /** よく使う速度(ボタンで一発) */
    public static final float[] PRESETS = {0.5f, 0.75f, 0.9f, 1.0f};

    public static final int MIN_SEMITONES = -12;
    public static final int MAX_SEMITONES = 12;
    /** 半音より細かい調整(古い録音・チューニングが少しずれた音源用)。Pro 機能。 */
    public static final int MAX_CENTS = 50;

    /** 0.05 刻みに丸めて範囲内に収める(浮動小数の誤差もここで消す)。 */
    public static float clampSpeed(float v) {
        if (Float.isNaN(v)) return 1f;
        float r = Math.round(v / SPEED_STEP) * SPEED_STEP;
        r = Math.round(r * 100f) / 100f;
        return Math.max(MIN_SPEED, Math.min(MAX_SPEED, r));
    }

    public static float stepSpeed(float current, int steps) {
        return clampSpeed(current + steps * SPEED_STEP);
    }

    /** 例: 0.75 → "75%" */
    public static String speedLabel(float speed) {
        return Math.round(speed * 100) + "%";
    }

    /** 元の BPM がわかっていれば、今の速度での BPM。例: 120 × 0.75 → 90。 */
    public static float bpmAt(float originalBpm, float speed) {
        return Math.round(originalBpm * speed * 10f) / 10f;
    }

    /** 目標の BPM にしたいときの速度(範囲外は丸める)。 */
    public static float speedForBpm(float originalBpm, float targetBpm) {
        if (originalBpm <= 0) return 1f;
        return clampSpeed(targetBpm / originalBpm);
    }

    public static int clampSemitones(int n) {
        return Math.max(MIN_SEMITONES, Math.min(MAX_SEMITONES, n));
    }

    public static int clampCents(int c) {
        return Math.max(-MAX_CENTS, Math.min(MAX_CENTS, c));
    }

    /** 半音+セント → PlaybackParams#setPitch に渡す倍率(+12 で 2.0、-12 で 0.5)。 */
    public static float pitchFactor(int semitones, int cents) {
        double total = clampSemitones(semitones) + clampCents(cents) / 100.0;
        return (float) Math.pow(2.0, total / 12.0);
    }

    /** 例: (2, 0) → "+2"、(-3, 0) → "-3"、(0, 0) → "原曲キー"、(1, -20) → "+1 (-20¢)" */
    public static String keyLabel(int semitones, int cents) {
        String base = semitones == 0 ? (cents == 0 ? "原曲キー" : "±0") : String.format(Locale.ROOT, "%+d", semitones);
        if (cents != 0) base += String.format(Locale.ROOT, " (%+d¢)", cents);
        return base;
    }
}
