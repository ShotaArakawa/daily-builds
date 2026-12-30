package com.shotaarakawa.tatan.core;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 記録の集計(今日の回数・連続日数・合格した最高 BPM・日ごとの平均点) */
public final class Stats {
    private Stats() {}

    public static int todayCount(List<Session> all, LocalDate today) {
        String d = today.toString();
        int n = 0;
        for (Session s : all) if (s.day.equals(d)) n++;
        return n;
    }

    /** 連続日数。今日まだでも昨日まで続いていれば続いている扱い */
    public static int streak(List<Session> all, LocalDate today) {
        Set<String> days = new HashSet<>();
        for (Session s : all) days.add(s.day);
        LocalDate d = days.contains(today.toString()) ? today : today.minusDays(1);
        int n = 0;
        while (days.contains(d.toString())) {
            n++;
            d = d.minusDays(1);
        }
        return n;
    }

    /** そのリズムで合格(85 点以上)した最高 BPM。無ければ 0 */
    public static int bestPassedBpm(List<Session> all, String rhythmId, String mode) {
        int best = 0;
        for (Session s : all) {
            if (s.rhythmId.equals(rhythmId) && s.mode.equals(mode) && s.score >= Scorer.PASS) best = Math.max(best, s.bpm);
        }
        return best;
    }

    /** 直近 days 日の日ごとの平均点(古い順、練習していない日は NaN) */
    public static double[] dailyAverage(List<Session> all, LocalDate today, int days) {
        double[] sum = new double[days];
        int[] cnt = new int[days];
        for (Session s : all) {
            LocalDate d;
            try {
                d = LocalDate.parse(s.day);
            } catch (RuntimeException e) {
                continue;
            }
            long back = today.toEpochDay() - d.toEpochDay();
            if (back < 0 || back >= days) continue;
            int i = (int) (days - 1 - back);
            sum[i] += s.score;
            cnt[i]++;
        }
        double[] r = new double[days];
        for (int i = 0; i < days; i++) r[i] = cnt[i] == 0 ? Double.NaN : sum[i] / cnt[i];
        return r;
    }
}
