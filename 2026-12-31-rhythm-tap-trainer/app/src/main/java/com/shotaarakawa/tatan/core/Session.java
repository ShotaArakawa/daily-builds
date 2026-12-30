package com.shotaarakawa.tatan.core;

import java.util.Locale;

/** 1 回の練習の記録(端末内の history.tsv に 1 行) */
public final class Session {
    /** 「2026-12-31」(端末のタイムゾーンでの日付) */
    public final String day;
    public final long timeMillis;
    public final String rhythmId;
    public final int bpm;
    /** "drill" / "gap" */
    public final String mode;
    public final int score;
    public final double meanMs;
    public final double spreadMs;

    public Session(String day, long timeMillis, String rhythmId, int bpm, String mode, int score, double meanMs, double spreadMs) {
        this.day = day;
        this.timeMillis = timeMillis;
        this.rhythmId = rhythmId;
        this.bpm = bpm;
        this.mode = mode;
        this.score = score;
        this.meanMs = meanMs;
        this.spreadMs = spreadMs;
    }

    public String toLine() {
        return String.join("\t", day, Long.toString(timeMillis), rhythmId.replace('\t', ' '), Integer.toString(bpm), mode,
                Integer.toString(score), num(meanMs), num(spreadMs));
    }

    private static String num(double v) { return Double.isNaN(v) ? "nan" : String.format(Locale.ROOT, "%.1f", v); }

    /** 壊れた行は null */
    public static Session parse(String line) {
        if (line == null) return null;
        String[] f = line.split("\t", -1);
        if (f.length < 8) return null;
        try {
            return new Session(f[0], Long.parseLong(f[1]), f[2], Integer.parseInt(f[3]), f[4], Integer.parseInt(f[5]),
                    parseD(f[6]), parseD(f[7]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static double parseD(String s) { return "nan".equals(s) ? Double.NaN : Double.parseDouble(s); }
}
