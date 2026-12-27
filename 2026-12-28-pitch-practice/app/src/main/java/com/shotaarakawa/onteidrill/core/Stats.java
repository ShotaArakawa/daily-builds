package com.shotaarakawa.onteidrill.core;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 連続日数・今日の回数・メニューごとのベスト・日ごとの平均点(履歴グラフ用)。 */
public final class Stats {
    private Stats() {}

    public static LocalDate day(long at, ZoneId zone) {
        return Instant.ofEpochMilli(at).atZone(zone).toLocalDate();
    }

    /** 今日まで(今日まだなら昨日まで)何日続けて練習したか。 */
    public static int streak(List<Session> all, LocalDate today, ZoneId zone) {
        Set<LocalDate> days = new HashSet<>();
        for (Session s : all) days.add(day(s.at, zone));
        LocalDate d = days.contains(today) ? today : today.minusDays(1);
        int n = 0;
        while (days.contains(d)) {
            n++;
            d = d.minusDays(1);
        }
        return n;
    }

    public static int countOn(List<Session> all, LocalDate date, ZoneId zone) {
        int n = 0;
        for (Session s : all) if (day(s.at, zone).equals(date)) n++;
        return n;
    }

    /** その日の平均点。練習していなければ -1。 */
    public static int averageOn(List<Session> all, LocalDate date, ZoneId zone) {
        int sum = 0, n = 0;
        for (Session s : all) {
            if (day(s.at, zone).equals(date)) {
                sum += s.score;
                n++;
            }
        }
        return n == 0 ? -1 : Math.round((float) sum / n);
    }

    /** メニューごとのベスト。無ければ -1。 */
    public static int best(List<Session> all, String exerciseId) {
        int b = -1;
        for (Session s : all) if (s.exerciseId.equals(exerciseId)) b = Math.max(b, s.score);
        return b;
    }

    /** 直近 days 日の日ごとの平均点(古い順、練習しなかった日は -1)。 */
    public static int[] dailyAverages(List<Session> all, LocalDate today, ZoneId zone, int days) {
        int[] r = new int[days];
        for (int i = 0; i < days; i++) r[i] = averageOn(all, today.minusDays(days - 1 - i), zone);
        return r;
    }
}
