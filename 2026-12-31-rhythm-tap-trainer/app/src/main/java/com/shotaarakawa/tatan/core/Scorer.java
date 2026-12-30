package com.shotaarakawa.tatan.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 採点。1 音ごとに「ぴったり幅」以内なら 100 点、そこから幅の 3 倍で 0 点まで直線で下がる。叩けなかった音は 0 点。
 * 余分なタップ 1 回は音半分ぶん(50 点 ÷ 音の数)減点。
 * あわせて「走り/もたり」「裏拍の遅れ」「ばらつき」「クリックが消えると走る」などの傾向をことばにする。
 */
public final class Scorer {
    private Scorer() {}

    public enum Strictness {
        EASY("やさしい", 45), NORMAL("ふつう", 30), HARD("きびしい", 18);

        public final String label;
        /** ぴったり判定の幅(±ms) */
        public final double greatMs;

        Strictness(String label, double greatMs) {
            this.label = label;
            this.greatMs = greatMs;
        }
    }

    /** 対応づけの上限(±ms)。これより離れたタップは「余分」扱い */
    public static final double MAX_WINDOW_MS = 220;
    /** 「合格」の点数(テンポを上げる目安) */
    public static final int PASS = 85;

    public static final class Result {
        public final int score;
        public final int great, good, off, missed, extra, total;
        /** 平均のずれ(ms、+ = 遅い・もたる / − = 早い・走る)。叩けた音が無ければ NaN */
        public final double meanMs;
        /** ばらつき(標準偏差 ms) */
        public final double spreadMs;
        public final double onBeatMeanMs, offBeatMeanMs;
        /** GAP: クリックありの小節 / なしの小節の平均のずれ */
        public final double clickMeanMs, silentMeanMs;
        /** 音ごとのずれ(Timeline.expected と同じ並び) */
        public final double[] offsets;
        /** リズムの何番目の音か(Timeline.expectedIndex) */
        public final int[] expectedIndex;
        /** リズムの音ごとの平均のずれ(周回の平均。叩けていなければ NaN) */
        public final double[] perNoteMeanMs;
        public final List<String> advice;
        public final Strictness strictness;

        Result(int score, int great, int good, int off, int missed, int extra, int total, double meanMs, double spreadMs,
               double onBeatMeanMs, double offBeatMeanMs, double clickMeanMs, double silentMeanMs,
               double[] offsets, int[] expectedIndex, double[] perNoteMeanMs, List<String> advice, Strictness strictness) {
            this.score = score;
            this.great = great;
            this.good = good;
            this.off = off;
            this.missed = missed;
            this.extra = extra;
            this.total = total;
            this.meanMs = meanMs;
            this.spreadMs = spreadMs;
            this.onBeatMeanMs = onBeatMeanMs;
            this.offBeatMeanMs = offBeatMeanMs;
            this.clickMeanMs = clickMeanMs;
            this.silentMeanMs = silentMeanMs;
            this.offsets = offsets;
            this.expectedIndex = expectedIndex;
            this.perNoteMeanMs = perNoteMeanMs;
            this.advice = advice;
            this.strictness = strictness;
        }

        public boolean passed() { return score >= PASS; }

        /** 判定の種類: 0 = ぴったり, 1 = おしい, 2 = ずれ, 3 = ミス */
        public int judgement(int i) { return judge(offsets[i], strictness); }
    }

    public static int judge(double offsetMs, Strictness s) {
        if (Double.isNaN(offsetMs)) return 3;
        double a = Math.abs(offsetMs);
        if (a <= s.greatMs) return 0;
        if (a <= s.greatMs * 2) return 1;
        return 2;
    }

    public static double points(double offsetMs, Strictness s) {
        if (Double.isNaN(offsetMs)) return 0;
        double a = Math.abs(offsetMs);
        if (a <= s.greatMs) return 100;
        return Math.max(0, 100 * (1 - (a - s.greatMs) / (2 * s.greatMs)));
    }

    /** taps は補正済み(タイミング調整を引いた後)の時刻。採点区間の外のタップは無視する */
    public static Result score(Timeline tl, double[] taps, Strictness s) {
        List<Double> in = new ArrayList<>();
        for (double t : taps) if (tl.inJudgeRange(t)) in.add(t);
        double[] tt = new double[in.size()];
        for (int i = 0; i < tt.length; i++) tt[i] = in.get(i);
        TapMatcher.Match m = TapMatcher.match(tl.expected, tt, MAX_WINDOW_MS);

        int n = tl.expected.length;
        int great = 0, good = 0, off = 0;
        double sum = 0;
        Acc all = new Acc(), on = new Acc(), offb = new Acc(), click = new Acc(), silent = new Acc();
        Acc[] per = new Acc[tl.rhythm.hits()];
        for (int k = 0; k < per.length; k++) per[k] = new Acc();
        for (int i = 0; i < n; i++) {
            double o = m.offsets[i];
            sum += points(o, s);
            int j = judge(o, s);
            if (j == 0) great++;
            else if (j == 1) good++;
            else if (j == 2) off++;
            if (Double.isNaN(o)) continue;
            all.add(o);
            int ri = tl.expectedIndex[i];
            per[ri].add(o);
            if (tl.rhythm.onBeat[ri]) on.add(o);
            else offb.add(o);
            if (tl.expectedSilent[i]) silent.add(o);
            else click.add(o);
        }
        double raw = n == 0 ? 0 : sum / n - (n == 0 ? 0 : 50.0 * m.extra / n);
        int score = (int) Math.round(Math.max(0, Math.min(100, raw)));
        double[] perMean = new double[per.length];
        for (int k = 0; k < per.length; k++) perMean[k] = per[k].mean();

        List<String> adv = advise(tl, s, m, all, on, offb, click, silent, score);
        return new Result(score, great, good, off, m.missed, m.extra, n, all.mean(), all.sd(), on.mean(), offb.mean(),
                click.mean(), silent.mean(), m.offsets, tl.expectedIndex, perMean, adv, s);
    }

    private static List<String> advise(Timeline tl, Strictness s, TapMatcher.Match m, Acc all, Acc on, Acc offb,
                                       Acc click, Acc silent, int score) {
        List<String> a = new ArrayList<>();
        int n = tl.expected.length;
        if (all.n == 0) {
            a.add("タップが拾えませんでした。画面の下半分(またはペダル・キーボード)で叩いてください");
            return a;
        }
        if (m.missed > Math.max(1, n / 4)) {
            a.add("叩けていない音が " + m.missed + " 個。BPM を 10 下げてみましょう");
        }
        double bias = Math.max(10, s.greatMs * 0.5);
        if (tl.mode == Timeline.Mode.GAP && silent.n >= 2 && click.n >= 2) {
            double d = silent.mean() - click.mean();
            if (d < -bias) a.add("クリックが消えると走ります(" + Format.ms(d) + ")。頭の中で拍を数え続けて");
            else if (d > bias) a.add("クリックが消えるともたります(" + Format.ms(d) + ")。少し前に出る気持ちで");
        }
        double mean = all.mean();
        if (mean < -bias) a.add("全体に走り気味(平均 " + Format.ms(mean) + ")。クリックをよく聴いて、少し待ってから叩く");
        else if (mean > bias) a.add("全体にもたり気味(平均 " + Format.ms(mean) + ")。次の音を先に感じて叩く");
        if (on.n >= 2 && offb.n >= 2) {
            double d = offb.mean() - on.mean();
            if (d > bias) a.add("裏の音が遅れがち(表より " + Format.ms(d) + ")。「イチト ニト」と声に出して数える");
            else if (d < -bias) a.add("裏の音が早く入りがち(表より " + Format.ms(d) + ")。裏は表のちょうど真ん中");
        }
        if (all.n >= 4 && all.sd() > s.greatMs * 1.2) {
            a.add("ずれのばらつきが大きめ(±" + Math.round(all.sd()) + "ms)。テンポを落として粒をそろえる");
        }
        if (m.extra > Math.max(1, n / 8)) a.add("余分なタップが " + m.extra + " 回。休みの所は叩かずに数える");
        if (a.isEmpty()) {
            if (score >= PASS) a.add("安定しています。BPM を 5 上げてみましょう");
            else a.add("もう一度。叩く前に 1 小節、心の中で数えてから");
        }
        while (a.size() > 3) a.remove(a.size() - 1);
        return a;
    }

    /** 平均と標準偏差 */
    static final class Acc {
        int n;
        double sum, sq;

        void add(double v) {
            n++;
            sum += v;
            sq += v * v;
        }

        double mean() { return n == 0 ? Double.NaN : sum / n; }

        double sd() {
            if (n < 2) return 0;
            double m = sum / n;
            return Math.sqrt(Math.max(0, (sq - n * m * m) / (n - 1)));
        }
    }
}
