package com.shotaarakawa.onteidrill.core;

import java.util.Locale;

/** 画面に出す文字列。 */
public final class Format {
    private Format() {}

    /** +12¢ / −8¢ / ±0¢ */
    public static String cents(double c) {
        if (Double.isNaN(c)) return "—";
        long r = Math.round(c);
        if (r == 0) return "±0¢";
        return (r > 0 ? "+" : "−") + Math.abs(r) + "¢";
    }

    /** 歌っている音の表示(固定ド): 「ラ  A3(mid2A)  +12¢」 */
    public static String sung(double midi) {
        return sung(midi, -1);
    }

    /** root >= 0 なら練習の主音をドとした移動ドで(練習画面の帯の名前とそろえる)。 */
    public static String sung(double midi, int root) {
        if (Double.isNaN(midi)) return "—";
        int n = (int) Math.round(midi);
        String name = root >= 0 ? Notes.doremi(n - root) : Notes.doremi(n);
        return name + "  " + Notes.scientific(n) + "(" + Notes.karaoke(n) + ")  " + cents(Notes.centsOff(midi));
    }

    /** 主音の表示: 「ド = C4(mid2C)」 */
    public static String root(int midi) {
        return "ド = " + Notes.scientific(midi) + "(" + Notes.karaoke(midi) + ")";
    }

    public static String summary(int todayCount, int streak) {
        if (todayCount == 0 && streak == 0) return "今日の1回目をやってみよう";
        String s = "今日 " + todayCount + " 回";
        if (streak > 0) s += " / " + streak + "日連続";
        return s;
    }

    /** SNS 用ひとこと */
    public static String shareText(String exerciseName, int score, int root) {
        return String.format(Locale.JAPAN, "音程ドリルの「%s」(%s から)で %d 点、%s #音程ドリル #ボイトレ",
                exerciseName, Notes.karaoke(root), score, Scorer.grade(score));
    }
}
