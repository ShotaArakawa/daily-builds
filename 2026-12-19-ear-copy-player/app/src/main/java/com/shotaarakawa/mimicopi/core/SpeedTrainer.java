package com.shotaarakawa.mimicopi.core;

/**
 * 「だんだん速く」練習: ループが N 回回るごとに速度を少しずつ上げ、目標速度で止まる。
 * 例) 70% から 5% ずつ、2 回ごとに上げて 100% まで。
 */
public final class SpeedTrainer {
    public final float start;
    public final float target;
    public final float step;
    public final int loopsPerStep;

    private int loopsDone;

    public SpeedTrainer(float start, float target, float step, int loopsPerStep) {
        this.start = Tempo.clampSpeed(start);
        this.target = Tempo.clampSpeed(target);
        // 0.05 刻みに丸め、0.05〜0.5 に収める
        float s = Math.round(Math.abs(step) / Tempo.SPEED_STEP) * Tempo.SPEED_STEP;
        this.step = Math.max(Tempo.SPEED_STEP, Math.min(0.5f, s));
        this.loopsPerStep = Math.max(1, loopsPerStep);
    }

    public static SpeedTrainer defaults() {
        return new SpeedTrainer(0.7f, 1.0f, 0.05f, 2);
    }

    public void reset() { loopsDone = 0; }

    public int loopsDone() { return loopsDone; }

    /** ループ回数から今の速度を計算(状態に依存しない純関数)。下げていく練習(start > target)にも対応。 */
    public float speedAfter(int loops) {
        int steps = loops / loopsPerStep;
        float dir = target >= start ? 1f : -1f;
        float v = start + dir * steps * step;
        if (dir > 0 ? v > target : v < target) v = target;
        return Tempo.clampSpeed(v);
    }

    public float currentSpeed() { return speedAfter(loopsDone); }

    /** ループが 1 周したら呼ぶ。新しい速度を返す。 */
    public float onLoopCompleted() {
        loopsDone++;
        return currentSpeed();
    }

    public boolean reachedTarget() { return Math.abs(currentSpeed() - target) < 0.001f; }

    /** 目標まであと何周か(表示用)。 */
    public int loopsRemaining() {
        int n = 0;
        while (Math.abs(speedAfter(loopsDone + n) - target) >= 0.001f && n < 10_000) n++;
        return n;
    }
}
