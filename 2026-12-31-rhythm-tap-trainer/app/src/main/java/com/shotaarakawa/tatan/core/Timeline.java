package com.shotaarakawa.tatan.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 1 回の練習の時間割(すべて ms、0 = 最初のクリック)。
 * <pre>
 * DRILL: [カウント 1 小節] [お手本 1 周(任意)] [叩く × 周回数]   クリックはずっと鳴る
 * GAP  : [カウント 1 小節] ([クリックあり onBars] [クリックなし offBars]) × 回数   クリックが消えてもテンポを保つ練習
 * </pre>
 */
public final class Timeline {
    public enum Mode { DRILL, GAP }

    /** 鳴らす音の種類 */
    public static final int ACCENT = 0, BEAT = 1, GUIDE = 2, COUNT = 3;

    public static final class Click {
        public final double timeMs;
        public final int kind;

        Click(double timeMs, int kind) {
            this.timeMs = timeMs;
            this.kind = kind;
        }
    }

    /** 小節ごとの役割 */
    public static final int BAR_COUNT_IN = 0, BAR_GUIDE = 1, BAR_PLAY = 2, BAR_SILENT = 3;

    public final Mode mode;
    public final Rhythm rhythm;
    public final int bpm;
    public final double beatMs;
    public final double barMs;
    /** 各小節の役割 */
    public final int[] barRoles;
    /** 各小節がリズムの何小節目か(0 始まり。カウントは -1) */
    public final int[] barPattern;
    public final List<Click> clicks;
    /** 叩くべき時刻(ms) */
    public final double[] expected;
    /** 各音がリズムの何番目の音か */
    public final int[] expectedIndex;
    /** 各音がクリックなしの小節か */
    public final boolean[] expectedSilent;
    /** 各音が何周目(叩く区間の中のパターンの周回) */
    public final int[] expectedLoop;
    /** 採点する区間の最初の小節の頭 */
    public final double judgeStartMs;
    public final double endMs;

    private Timeline(Mode mode, Rhythm rhythm, int bpm, int[] roles, int[] pattern) {
        this.mode = mode;
        this.rhythm = rhythm;
        this.bpm = bpm;
        this.beatMs = 60000.0 / bpm;
        this.barMs = beatMs * rhythm.beatsPerBar;
        this.barRoles = roles;
        this.barPattern = pattern;
        List<Click> c = new ArrayList<>();
        List<Double> ex = new ArrayList<>();
        List<Integer> idx = new ArrayList<>();
        List<Boolean> sil = new ArrayList<>();
        List<Integer> loop = new ArrayList<>();
        double judge = -1;
        int playBarsSeen = 0;
        for (int b = 0; b < roles.length; b++) {
            double barStart = b * barMs;
            int role = roles[b];
            if (role == BAR_COUNT_IN) {
                for (int k = 0; k < rhythm.beatsPerBar; k++) c.add(new Click(barStart + k * beatMs, COUNT));
                continue;
            }
            if (role != BAR_SILENT) {
                for (int k = 0; k < rhythm.beatsPerBar; k++) c.add(new Click(barStart + k * beatMs, k == 0 ? ACCENT : BEAT));
            }
            int pb = pattern[b];
            for (int i = 0; i < rhythm.onsets.length; i++) {
                double beatInPattern = rhythm.onsets[i];
                if ((int) Math.floor(beatInPattern / rhythm.beatsPerBar) != pb) continue;
                double t = barStart + (beatInPattern - pb * rhythm.beatsPerBar) * beatMs;
                if (role == BAR_GUIDE) {
                    c.add(new Click(t, GUIDE));
                } else {
                    if (judge < 0) judge = barStart;
                    ex.add(t);
                    idx.add(i);
                    sil.add(role == BAR_SILENT);
                    loop.add(playBarsSeen / rhythm.bars);
                }
            }
            if (role == BAR_PLAY || role == BAR_SILENT) playBarsSeen++;
        }
        c.sort((a, z) -> Double.compare(a.timeMs, z.timeMs));
        this.clicks = c;
        this.expected = new double[ex.size()];
        this.expectedIndex = new int[ex.size()];
        this.expectedSilent = new boolean[ex.size()];
        this.expectedLoop = new int[ex.size()];
        for (int i = 0; i < expected.length; i++) {
            expected[i] = ex.get(i);
            expectedIndex[i] = idx.get(i);
            expectedSilent[i] = sil.get(i);
            expectedLoop[i] = loop.get(i);
        }
        this.judgeStartMs = Math.max(0, judge);
        this.endMs = roles.length * barMs;
    }

    /** 見て叩く練習。loops = 叩く周回数、guideFirst = 先にお手本を 1 周聴く */
    public static Timeline drill(Rhythm r, int bpm, int loops, boolean guideFirst) {
        loops = Math.max(1, loops);
        int n = 1 + (guideFirst ? r.bars : 0) + loops * r.bars;
        int[] roles = new int[n];
        int[] pat = new int[n];
        int b = 0;
        roles[b] = BAR_COUNT_IN;
        pat[b++] = -1;
        if (guideFirst) for (int k = 0; k < r.bars; k++) { roles[b] = BAR_GUIDE; pat[b++] = k; }
        for (int l = 0; l < loops; l++) for (int k = 0; k < r.bars; k++) { roles[b] = BAR_PLAY; pat[b++] = k; }
        return new Timeline(Mode.DRILL, r, bpm, roles, pat);
    }

    /** テンポキープ練習。onBars 小節クリックあり → offBars 小節クリックなし を cycles 回 */
    public static Timeline gap(Rhythm r, int bpm, int onBars, int offBars, int cycles) {
        onBars = Math.max(1, onBars);
        offBars = Math.max(1, offBars);
        cycles = Math.max(1, cycles);
        int n = 1 + cycles * (onBars + offBars);
        int[] roles = new int[n];
        int[] pat = new int[n];
        roles[0] = BAR_COUNT_IN;
        pat[0] = -1;
        int b = 1;
        int k = 0;
        for (int c = 0; c < cycles; c++) {
            for (int i = 0; i < onBars; i++) { roles[b] = BAR_PLAY; pat[b++] = k++ % r.bars; }
            for (int i = 0; i < offBars; i++) { roles[b] = BAR_SILENT; pat[b++] = k++ % r.bars; }
        }
        return new Timeline(Mode.GAP, r, bpm, roles, pat);
    }

    /** その時刻が何小節目か(範囲外は -1) */
    public int barAt(double ms) {
        if (ms < 0 || ms >= endMs) return -1;
        return Math.min(barRoles.length - 1, (int) Math.floor(ms / barMs));
    }

    /** その時刻の拍(小節の中で 0 始まり) */
    public int beatInBar(double ms) {
        if (ms < 0) return 0;
        return Math.min(rhythm.beatsPerBar - 1, (int) Math.floor((ms % barMs) / beatMs));
    }

    /** パターンの中の位置(0〜1)。カウント中・範囲外は -1 */
    public double patternPos(double ms) {
        int b = barAt(ms);
        if (b < 0 || barPattern[b] < 0) return -1;
        double inBar = (ms - b * barMs) / barMs;
        return (barPattern[b] + inBar) / rhythm.bars;
    }

    /** 叩く区間の中で、その時刻が何周目か(-1 = まだ) */
    public int loopAt(double ms) {
        int b = barAt(ms);
        if (b < 0) return -1;
        int n = -1;
        for (int i = 0; i <= b; i++) if (barRoles[i] == BAR_PLAY || barRoles[i] == BAR_SILENT) n++;
        return n < 0 ? -1 : n / rhythm.bars;
    }

    /** 叩く区間の周回数(GAP では小節をリズムの小節数で割ったもの) */
    public int loops() {
        int n = 0;
        for (int r : barRoles) if (r == BAR_PLAY || r == BAR_SILENT) n++;
        return (n + rhythm.bars - 1) / rhythm.bars;
    }

    /** 採点に使うタップの範囲(この外のタップは数えない) */
    public boolean inJudgeRange(double tapMs) {
        return tapMs >= judgeStartMs - beatMs * 0.5 && tapMs <= endMs + beatMs * 0.5;
    }

    public double durationSec() { return endMs / 1000.0; }
}
