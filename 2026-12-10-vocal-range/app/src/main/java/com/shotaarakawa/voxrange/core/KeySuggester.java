package com.shotaarakawa.voxrange.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 自分の音域と曲の音域(最低音・最高音)から、カラオケで歌いやすいキーを提案する。
 *
 * 候補はカラオケ機の範囲(±7)×「原曲どおり / 1オクターブ下で歌う / 1オクターブ上で歌う」。
 * 選び方:
 *  1. 音域からはみ出す半音数(overflow)が最小
 *  2. 上下とも端から COMFORT 半音の余裕がある(端の音は苦しいので)
 *  3. 原曲のオクターブで歌える方を優先、次にキー変更が小さい方
 */
public final class KeySuggester {
    public static final int MAX_SHIFT = 7;
    /** 端からこの半音数までは「出るけど苦しい」とみなす。 */
    public static final int COMFORT = 2;

    private KeySuggester() {}

    public enum Fit { COMFORTABLE, TIGHT, OUT }

    /** ある移調での見込み。 */
    public static final class Option {
        /** カラオケのキー設定(-7〜+7)。 */
        public final int keyShift;
        /** 歌うオクターブ: 0=原曲どおり、-1=1オクターブ下、+1=1オクターブ上。 */
        public final int octave;
        public final int songLow;
        public final int songHigh;
        /** 低い側の余裕(負ならはみ出し)。 */
        public final int roomLow;
        /** 高い側の余裕(負ならはみ出し)。 */
        public final int roomHigh;

        Option(int keyShift, int octave, int songLow, int songHigh, int userLow, int userHigh) {
            this.keyShift = keyShift;
            this.octave = octave;
            int total = keyShift + 12 * octave;
            this.songLow = songLow + total;
            this.songHigh = songHigh + total;
            this.roomLow = this.songLow - userLow;
            this.roomHigh = userHigh - this.songHigh;
        }

        public int overflow() { return Math.max(0, -roomLow) + Math.max(0, -roomHigh); }

        public int discomfort() {
            return Math.max(0, COMFORT - roomLow) + Math.max(0, COMFORT - roomHigh);
        }

        public Fit fit() {
            if (overflow() > 0) return Fit.OUT;
            return discomfort() > 0 ? Fit.TIGHT : Fit.COMFORTABLE;
        }
    }

    /** 最も歌いやすい 1 つ。曲が自分の音域より広くても、はみ出しが最小のものを返す。 */
    public static Option best(int userLow, int userHigh, int songLow, int songHigh) {
        check(userLow, userHigh, songLow, songHigh);
        Option best = null;
        for (int octave = -1; octave <= 1; octave++) {
            for (int k = -MAX_SHIFT; k <= MAX_SHIFT; k++) {
                Option o = new Option(k, octave, songLow, songHigh, userLow, userHigh);
                if (best == null || better(o, best)) best = o;
            }
        }
        return best;
    }

    /** 表示用: 指定オクターブでの -7〜+7 すべて。 */
    public static List<Option> table(int userLow, int userHigh, int songLow, int songHigh, int octave) {
        check(userLow, userHigh, songLow, songHigh);
        List<Option> list = new ArrayList<>();
        for (int k = -MAX_SHIFT; k <= MAX_SHIFT; k++) {
            list.add(new Option(k, octave, songLow, songHigh, userLow, userHigh));
        }
        return list;
    }

    static boolean better(Option a, Option b) {
        if (a.overflow() != b.overflow()) return a.overflow() < b.overflow();
        // はみ出す場合は上下に均等にはみ出す方が歌える(片側だけ大きく外すより)
        if (a.overflow() > 0) {
            int ia = Math.abs(a.roomLow - a.roomHigh), ib = Math.abs(b.roomLow - b.roomHigh);
            if (ia != ib) return ia < ib;
        }
        if (a.discomfort() != b.discomfort()) return a.discomfort() < b.discomfort();
        if ((a.octave == 0) != (b.octave == 0)) return a.octave == 0;
        if (Math.abs(a.keyShift) != Math.abs(b.keyShift)) return Math.abs(a.keyShift) < Math.abs(b.keyShift);
        // 同じ幅なら下げる方(高音は疲れやすい)
        return a.keyShift < b.keyShift;
    }

    private static void check(int userLow, int userHigh, int songLow, int songHigh) {
        if (userLow > userHigh || songLow > songHigh) throw new IllegalArgumentException("low > high");
    }
}
