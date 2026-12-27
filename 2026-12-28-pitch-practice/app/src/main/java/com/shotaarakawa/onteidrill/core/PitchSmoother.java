package com.shotaarakawa.onteidrill.core;

/**
 * 検出した音程の表示・採点用のならし。
 * - 直近 3 フレームの中央値で、1 フレームだけの跳び(オクターブ誤検出・子音)を消す
 * - 無声が 1 フレームだけなら直前の値を保つ(声の途切れで線が切れすぎないように)。2 フレーム続いたら無声
 */
public final class PitchSmoother {
    private final double[] buf = new double[3];
    private int count;
    private int unvoicedRun;
    private double last = Double.NaN;

    public void reset() {
        count = 0;
        unvoicedRun = 0;
        last = Double.NaN;
    }

    /** midi が NaN なら無声。ならした値(無声なら NaN)を返す。 */
    public double push(double midi) {
        if (Double.isNaN(midi)) {
            unvoicedRun++;
            if (unvoicedRun >= 2) {
                count = 0;
                last = Double.NaN;
            }
            return last;
        }
        unvoicedRun = 0;
        if (count < 3) {
            buf[count++] = midi;
        } else {
            buf[0] = buf[1];
            buf[1] = buf[2];
            buf[2] = midi;
        }
        last = count < 3 ? midi : median(buf[0], buf[1], buf[2]);
        return last;
    }

    static double median(double a, double b, double c) {
        return Math.max(Math.min(a, b), Math.min(Math.max(a, b), c));
    }
}
