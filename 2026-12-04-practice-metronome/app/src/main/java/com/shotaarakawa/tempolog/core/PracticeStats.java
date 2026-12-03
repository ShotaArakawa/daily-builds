package com.shotaarakawa.tempolog.core;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 練習記録の集計(今日・今週・連続日数・項目ごとのテンポの伸び)。
 * 日付の区切りは端末のタイムゾーン(zone)で判定する。
 */
public final class PracticeStats {

    /** 項目ごとの伸び。 */
    public static final class ItemProgress {
        public final String item;
        public final int firstBpm;
        public final int bestBpm;
        public final long totalSec;
        public final int sessions;

        ItemProgress(String item, int firstBpm, int bestBpm, long totalSec, int sessions) {
            this.item = item;
            this.firstBpm = firstBpm;
            this.bestBpm = bestBpm;
            this.totalSec = totalSec;
            this.sessions = sessions;
        }

        /** 初回からの BPM の伸び(%)。初回 BPM が不明なら 0。 */
        public int growthPercent() {
            if (firstBpm <= 0) return 0;
            return (int) Math.round((bestBpm - firstBpm) * 100.0 / firstBpm);
        }
    }

    private final ZoneId zone;
    private final Map<LocalDate, Long> secondsByDay = new HashMap<>();
    private final List<PracticeSession> sorted;

    public PracticeStats(Collection<PracticeSession> sessions, ZoneId zone) {
        this.zone = zone;
        this.sorted = new ArrayList<>(sessions);
        this.sorted.sort((a, b) -> Long.compare(a.startEpochMs, b.startEpochMs));
        for (PracticeSession s : sorted) {
            secondsByDay.merge(dayOf(s), (long) s.durationSec, Long::sum);
        }
    }

    public LocalDate dayOf(PracticeSession s) {
        return Instant.ofEpochMilli(s.startEpochMs).atZone(zone).toLocalDate();
    }

    public long secondsOn(LocalDate day) {
        Long v = secondsByDay.get(day);
        return v == null ? 0 : v;
    }

    /** today を含む直近 n 日の合計秒数。 */
    public long secondsLastDays(LocalDate today, int n) {
        long sum = 0;
        for (int i = 0; i < n; i++) sum += secondsOn(today.minusDays(i));
        return sum;
    }

    /** 古い順に直近 n 日の秒数(グラフ用、最後が today)。 */
    public long[] dailySeconds(LocalDate today, int n) {
        long[] out = new long[n];
        for (int i = 0; i < n; i++) out[i] = secondsOn(today.minusDays(n - 1 - i));
        return out;
    }

    /**
     * 現在の連続練習日数。今日まだ練習していなくても、昨日まで続いていれば途切れていない扱い
     * (夜に練習する人のストリークが朝に 0 表示にならないように)。
     */
    public int currentStreak(LocalDate today) {
        LocalDate d = secondsOn(today) > 0 ? today : today.minusDays(1);
        int streak = 0;
        while (secondsOn(d) > 0) {
            streak++;
            d = d.minusDays(1);
        }
        return streak;
    }

    public int longestStreak() {
        TreeMap<LocalDate, Long> days = new TreeMap<>(secondsByDay);
        int best = 0, run = 0;
        LocalDate prev = null;
        for (Map.Entry<LocalDate, Long> e : days.entrySet()) {
            if (e.getValue() <= 0) continue;
            run = (prev != null && prev.plusDays(1).equals(e.getKey())) ? run + 1 : 1;
            best = Math.max(best, run);
            prev = e.getKey();
        }
        return best;
    }

    public long totalSeconds() {
        long sum = 0;
        for (long v : secondsByDay.values()) sum += v;
        return sum;
    }

    /** 項目ごとの伸び(練習時間の長い順)。項目名が空の記録は除外。BPM 0 はテンポなし扱い。 */
    public List<ItemProgress> itemProgress() {
        Map<String, int[]> acc = new LinkedHashMap<>(); // first, best, sessions
        Map<String, Long> secs = new HashMap<>();
        Map<String, String> displayName = new HashMap<>();
        for (PracticeSession s : sorted) {
            if (s.item.isEmpty()) continue;
            String key = s.item.toLowerCase(java.util.Locale.ROOT);
            displayName.putIfAbsent(key, s.item);
            int[] a = acc.computeIfAbsent(key, k -> new int[]{0, 0, 0});
            if (s.bpm > 0) {
                if (a[0] == 0) a[0] = s.bpm;
                a[1] = Math.max(a[1], s.bpm);
            }
            a[2]++;
            secs.merge(key, (long) s.durationSec, Long::sum);
        }
        List<ItemProgress> out = new ArrayList<>();
        for (Map.Entry<String, int[]> e : acc.entrySet()) {
            int[] a = e.getValue();
            out.add(new ItemProgress(displayName.get(e.getKey()), a[0], a[1], secs.get(e.getKey()), a[2]));
        }
        out.sort((x, y) -> Long.compare(y.totalSec, x.totalSec));
        return out;
    }
}
