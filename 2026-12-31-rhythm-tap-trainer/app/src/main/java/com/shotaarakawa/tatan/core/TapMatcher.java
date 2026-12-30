package com.shotaarakawa.tatan.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 叩くべき時刻とタップの時刻を 1 対 1 で対応づける。
 * 各音の受付幅 = min(上限, 前の音との間の半分, 次の音との間の半分)。
 * 近い組から順に決めていくので、速いリズムでも隣の音のタップを取り違えにくい。
 */
public final class TapMatcher {
    private TapMatcher() {}

    public static final class Match {
        /** 音ごとのずれ(ms、+ = 遅い)。叩けていない音は NaN */
        public final double[] offsets;
        /** タップごとの対応する音(-1 = 余分なタップ) */
        public final int[] tapToExpected;
        public final int extra;
        public final int missed;

        Match(double[] offsets, int[] tapToExpected) {
            this.offsets = offsets;
            this.tapToExpected = tapToExpected;
            int e = 0;
            for (int t : tapToExpected) if (t < 0) e++;
            int m = 0;
            for (double o : offsets) if (Double.isNaN(o)) m++;
            this.extra = e;
            this.missed = m;
        }

        public int hit() { return offsets.length - missed; }
    }

    /** expected は昇順。taps は順不同でよい */
    public static Match match(double[] expected, double[] taps, double maxWindowMs) {
        int n = expected.length;
        double[] win = new double[n];
        for (int i = 0; i < n; i++) {
            double w = maxWindowMs;
            if (i > 0) w = Math.min(w, (expected[i] - expected[i - 1]) / 2);
            if (i < n - 1) w = Math.min(w, (expected[i + 1] - expected[i]) / 2);
            win[i] = w;
        }
        List<long[]> pairs = new ArrayList<>(); // [|d| を 1/1000ms 単位, i, j]
        for (int j = 0; j < taps.length; j++) {
            int lo = lowerBound(expected, taps[j] - maxWindowMs);
            for (int i = lo; i < n && expected[i] <= taps[j] + maxWindowMs; i++) {
                double d = Math.abs(taps[j] - expected[i]);
                if (d <= win[i]) pairs.add(new long[]{Math.round(d * 1000), i, j});
            }
        }
        pairs.sort((a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
        double[] off = new double[n];
        Arrays.fill(off, Double.NaN);
        int[] t2e = new int[taps.length];
        Arrays.fill(t2e, -1);
        boolean[] usedE = new boolean[n];
        for (long[] p : pairs) {
            int i = (int) p[1];
            int j = (int) p[2];
            if (usedE[i] || t2e[j] >= 0) continue;
            usedE[i] = true;
            t2e[j] = i;
            off[i] = taps[j] - expected[i];
        }
        return new Match(off, t2e);
    }

    private static int lowerBound(double[] a, double v) {
        int lo = 0, hi = a.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (a[mid] < v) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }
}
