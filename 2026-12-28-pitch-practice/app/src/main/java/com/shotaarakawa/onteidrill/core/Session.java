package com.shotaarakawa.onteidrill.core;

import java.util.ArrayList;
import java.util.List;

/** 練習 1 回分の記録(端末内の history.tsv に 1 行)。音声は保存しない。 */
public final class Session {
    /** 記録した時刻(epoch ミリ秒) */
    public final long at;
    public final String exerciseId;
    public final int root;
    public final int score;
    /** 平均のずれ(セント)。測れなかったら NaN */
    public final double meanCents;

    public Session(long at, String exerciseId, int root, int score, double meanCents) {
        this.at = at;
        this.exerciseId = exerciseId;
        this.root = root;
        this.score = Math.max(0, Math.min(100, score));
        this.meanCents = meanCents;
    }

    public String toLine() {
        String c = Double.isNaN(meanCents) ? "" : String.valueOf(Math.round(meanCents * 10) / 10.0);
        return at + "\t" + exerciseId.replace('\t', ' ').replace('\n', ' ') + "\t" + root + "\t" + score + "\t" + c;
    }

    /** 壊れた行は null。 */
    public static Session parse(String line) {
        if (line == null) return null;
        String[] p = line.split("\t", -1);
        if (p.length < 4) return null;
        try {
            double c = p.length >= 5 && !p[4].isEmpty() ? Double.parseDouble(p[4]) : Double.NaN;
            return new Session(Long.parseLong(p[0]), p[1], Integer.parseInt(p[2]), Integer.parseInt(p[3]), c);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static List<Session> parseAll(String text) {
        List<Session> out = new ArrayList<>();
        if (text == null) return out;
        for (String line : text.split("\n")) {
            Session s = parse(line.trim());
            if (s != null) out.add(s);
        }
        return out;
    }
}
