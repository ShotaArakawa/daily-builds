package com.shotaarakawa.rokuon.core;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 練習の記録: 今日の録音時間・連続日数・直近 7 日。 */
public final class Stats {
    private Stats() {}

    public static long totalMs(List<Take> takes, LocalDate day) {
        long s = 0;
        for (Take t : takes) if (t.day().equals(day)) s += t.durationMs;
        return s;
    }

    public static int countOn(List<Take> takes, LocalDate day) {
        int n = 0;
        for (Take t : takes) if (t.day().equals(day)) n++;
        return n;
    }

    /** 連続日数。今日まだ録っていなくても、昨日まで続いていれば途切れていない扱い */
    public static int streak(List<Take> takes, LocalDate today) {
        Set<LocalDate> days = new HashSet<>();
        for (Take t : takes) days.add(t.day());
        LocalDate d = days.contains(today) ? today : today.minusDays(1);
        int n = 0;
        while (days.contains(d)) { n++; d = d.minusDays(1); }
        return n;
    }

    /** 直近 7 日(6 日前 → 今日)の録音時間 */
    public static long[] last7(List<Take> takes, LocalDate today) {
        long[] out = new long[7];
        for (Take t : takes) {
            long diff = today.toEpochDay() - t.day().toEpochDay();
            if (diff >= 0 && diff < 7) out[(int) (6 - diff)] += t.durationMs;
        }
        return out;
    }

    /** ホームの 1 行: 「今日 3 テイク・12分 / 5日連続」 */
    public static String summary(List<Take> takes, LocalDate today) {
        int n = countOn(takes, today);
        int st = streak(takes, today);
        String a = n == 0 ? "今日はまだ録っていません" : "今日 " + n + " テイク・" + Format.minutes(totalMs(takes, today));
        return st >= 2 ? a + " / " + st + "日連続" : a;
    }
}
