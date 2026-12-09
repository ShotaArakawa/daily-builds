package com.shotaarakawa.voxrange.core;

/**
 * フレームごとのピッチから「安定して出せた音」だけを拾い、最低音と最高音を記録する。
 *
 * 一瞬だけの裏返り・オクターブ誤検出・息や子音で記録が伸びないよう、
 * 同じ音(平均から ±tolerance 半音以内)が stableFrames フレーム続いたときだけ採用する。
 * 44.1kHz / ホップ 1024 なら 10 フレーム ≒ 0.23 秒。
 */
public final class RangeTracker {
    public static final int NONE = -1;

    private final int stableFrames;
    private final double tolerance;
    private double minClarity = 0.8;
    private double minHz = PitchDetector.DEFAULT_MIN_HZ;
    private double maxHz = PitchDetector.DEFAULT_MAX_HZ;

    private final double[] run;
    private int runLen;
    private double runSum;
    private boolean runCounted;

    private int lowest = NONE;
    private int highest = NONE;
    private double liveMidi = Double.NaN;
    private int lastStable = NONE;

    public RangeTracker(int stableFrames, double toleranceSemitones) {
        if (stableFrames < 1) throw new IllegalArgumentException("stableFrames >= 1");
        this.stableFrames = stableFrames;
        this.tolerance = toleranceSemitones;
        this.run = new double[stableFrames * 64];
    }

    /** 既定: 10 フレーム・±0.75 半音(ビブラートは許容、隣の音へのずれは別の音として扱う)。 */
    public static RangeTracker standard() {
        return new RangeTracker(10, 0.75);
    }

    public void setMinClarity(double c) { minClarity = c; }

    /**
     * 1フレーム分を入れる。安定した音として新たに確定したらその MIDI 番号、そうでなければ NONE。
     * 同じ伸ばしの間は一度だけ確定する。
     */
    public int feed(PitchResult r) {
        if (!r.voiced || r.clarity < minClarity || r.hz < minHz || r.hz > maxHz) {
            liveMidi = Double.NaN;
            resetRun();
            return NONE;
        }
        double m = r.midi();
        liveMidi = m;
        if (runLen > 0 && Math.abs(m - runSum / runLen) > tolerance) resetRun();
        if (runLen == run.length) {
            // 長く伸ばし続けているときは古い値を捨てて平均を保つ
            runSum -= run[0];
            System.arraycopy(run, 1, run, 0, runLen - 1);
            runLen--;
        }
        run[runLen++] = m;
        runSum += m;
        if (!runCounted && runLen >= stableFrames) {
            runCounted = true;
            int note = (int) Math.round(median());
            lastStable = note;
            if (lowest == NONE || note < lowest) lowest = note;
            if (highest == NONE || note > highest) highest = note;
            return note;
        }
        return NONE;
    }

    private double median() {
        double[] c = java.util.Arrays.copyOf(run, runLen);
        java.util.Arrays.sort(c);
        return runLen % 2 == 1 ? c[runLen / 2] : (c[runLen / 2 - 1] + c[runLen / 2]) / 2;
    }

    private void resetRun() {
        runLen = 0;
        runSum = 0;
        runCounted = false;
    }

    public void reset() {
        resetRun();
        lowest = highest = lastStable = NONE;
        liveMidi = Double.NaN;
    }

    public boolean hasRange() { return lowest != NONE; }
    public int lowest() { return lowest; }
    public int highest() { return highest; }
    /** いま鳴っている音(安定前でも)。無声なら NaN。 */
    public double liveMidi() { return liveMidi; }
    public int lastStable() { return lastStable; }
    /** いまの伸ばしが何割まで「確定」に近づいたか 0〜1(UI のゲージ用)。 */
    public double holdProgress() { return runCounted ? 1.0 : Math.min(1.0, (double) runLen / stableFrames); }
}
