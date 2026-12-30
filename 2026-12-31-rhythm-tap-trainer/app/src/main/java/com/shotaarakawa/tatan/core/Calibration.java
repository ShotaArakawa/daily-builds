package com.shotaarakawa.tatan.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * タイミング調整。4 分のクリックに合わせて叩いてもらい、ずれの中央値を「端末の遅れ」とみなす。
 * 画面のタッチ・音の出力の遅れは端末ごと・イヤホンごとに違うので、これを引いてから採点する。
 */
public final class Calibration {
    private Calibration() {}

    public static final int BPM = 90;
    public static final int BARS = 4;
    /** 最初の何音かは慣れていないので使わない */
    public static final int SKIP = 4;
    /** 使える音がこれより少なければやり直し */
    public static final int MIN_HITS = 8;
    public static final int LIMIT_MS = 300;

    public static Timeline timeline() {
        return Timeline.drill(Rhythms.quarter(), BPM, BARS, false);
    }

    /** 生のタップ時刻(補正前)から端末の遅れ(ms)を求める。足りなければ null */
    public static Integer compute(Timeline tl, double[] rawTaps) {
        TapMatcher.Match m = TapMatcher.match(tl.expected, rawTaps, LIMIT_MS);
        List<Double> d = new ArrayList<>();
        for (int i = SKIP; i < m.offsets.length; i++) if (!Double.isNaN(m.offsets[i])) d.add(m.offsets[i]);
        if (d.size() < MIN_HITS) return null;
        Collections.sort(d);
        double med = d.size() % 2 == 1 ? d.get(d.size() / 2) : (d.get(d.size() / 2 - 1) + d.get(d.size() / 2)) / 2;
        long v = Math.round(med);
        return (int) Math.max(-LIMIT_MS, Math.min(LIMIT_MS, v));
    }

    /** 補正: 生のタップ時刻から遅れを引く */
    public static double[] apply(double[] rawTaps, int latencyMs) {
        double[] r = new double[rawTaps.length];
        for (int i = 0; i < r.length; i++) r[i] = rawTaps[i] - latencyMs;
        return r;
    }
}
