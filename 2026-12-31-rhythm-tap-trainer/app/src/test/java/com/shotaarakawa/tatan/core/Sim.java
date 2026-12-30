package com.shotaarakawa.tatan.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** テスト用: 人の叩き方を作る */
final class Sim {
    double bias;          // 全体のずれ ms
    double offBeatBias;   // 裏の音だけ追加のずれ
    double silentDriftPerBeat; // クリックなしの間、1 拍ごとにずれていく量(− = 走る)
    double jitter;        // ばらつき(標準偏差)
    double missRate;
    int extraTaps;
    long seed = 1;

    double[] taps(Timeline tl) {
        Random r = new Random(seed);
        List<Double> l = new ArrayList<>();
        double drift = 0;
        double lastSilentT = -1;
        for (int i = 0; i < tl.expected.length; i++) {
            double t = tl.expected[i];
            if (tl.expectedSilent[i]) {
                if (lastSilentT >= 0) drift += silentDriftPerBeat * (t - lastSilentT) / tl.beatMs;
                lastSilentT = t;
            } else {
                drift = 0;
                lastSilentT = -1;
            }
            if (r.nextDouble() < missRate) continue;
            double o = bias + drift + jitter * r.nextGaussian();
            if (!tl.rhythm.onBeat[tl.expectedIndex[i]]) o += offBeatBias;
            l.add(t + o);
        }
        for (int k = 0; k < extraTaps; k++) {
            // 2 つの音のちょうど真ん中あたり(どちらにも対応しない位置)に余分なタップ
            int i = 1 + r.nextInt(Math.max(1, tl.expected.length - 2));
            double gap = tl.expected[i] - tl.expected[i - 1];
            if (gap > 2 * Scorer.MAX_WINDOW_MS + 20) l.add(tl.expected[i - 1] + gap / 2);
            else l.add(tl.expected[i - 1] + gap / 2); // 近い音の間でも受付幅の境目
        }
        double[] a = new double[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = l.get(i);
        Arrays.sort(a);
        return a;
    }
}
