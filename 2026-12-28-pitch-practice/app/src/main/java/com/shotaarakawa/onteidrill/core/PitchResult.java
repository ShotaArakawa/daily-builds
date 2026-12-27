package com.shotaarakawa.onteidrill.core;

/** 1フレームのピッチ検出結果。 */
public final class PitchResult {
    public final boolean voiced;
    /** 基本周波数(無声なら 0)。 */
    public final double hz;
    /** 周期性の強さ 0〜1(1 に近いほど澄んだ声)。 */
    public final double clarity;
    /** フレームの音量(RMS, 0〜1)。 */
    public final double rms;

    private PitchResult(boolean voiced, double hz, double clarity, double rms) {
        this.voiced = voiced;
        this.hz = hz;
        this.clarity = clarity;
        this.rms = rms;
    }

    public static PitchResult voiced(double hz, double clarity, double rms) {
        return new PitchResult(true, hz, clarity, rms);
    }

    public static PitchResult unvoiced(double rms) {
        return new PitchResult(false, 0, 0, rms);
    }

    public double midi() {
        return voiced ? Notes.hzToMidi(hz) : Double.NaN;
    }
}
