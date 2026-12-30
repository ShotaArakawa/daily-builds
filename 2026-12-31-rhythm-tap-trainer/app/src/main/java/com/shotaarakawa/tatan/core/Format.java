package com.shotaarakawa.tatan.core;

import java.util.Locale;

/** 表示用の文字列 */
public final class Format {
    private Format() {}

    /** 符号付きの ms(「+12ms」「−8ms」「±0ms」) */
    public static String ms(double v) {
        if (Double.isNaN(v)) return "–";
        long r = Math.round(v);
        if (r == 0) return "±0ms";
        return (r > 0 ? "+" : "−") + Math.abs(r) + "ms";
    }

    /** 「+12ms 遅い」「−8ms 早い」「ぴったり」 */
    public static String lateEarly(double v) {
        if (Double.isNaN(v)) return "–";
        long r = Math.round(v);
        if (Math.abs(r) <= 2) return "ほぼぴったり";
        return ms(v) + (r > 0 ? " 遅い" : " 早い");
    }

    public static String level(int level) {
        StringBuilder b = new StringBuilder();
        for (int i = 1; i <= 5; i++) b.append(i <= level ? '●' : '○');
        return b.toString();
    }

    public static String duration(double sec) {
        int s = (int) Math.round(sec);
        return s < 60 ? s + "秒" : String.format(Locale.ROOT, "%d分%02d秒", s / 60, s % 60);
    }

    /** シェア用のひとこと */
    public static String share(String rhythmName, int bpm, int score, double meanMs) {
        return "リズム感ドリル「" + rhythmName + "」BPM " + bpm + " で " + score + " 点(平均 " + ms(meanMs) + ")#タタン #リズム練習";
    }
}
