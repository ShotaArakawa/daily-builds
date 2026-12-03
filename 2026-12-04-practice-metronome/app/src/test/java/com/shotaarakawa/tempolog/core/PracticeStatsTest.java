package com.shotaarakawa.tempolog.core;

import static org.junit.Assert.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class PracticeStatsTest {

    private static final ZoneId TOKYO = ZoneId.of("Asia/Tokyo");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 4);

    private static PracticeSession at(LocalDate d, int hour, int minutes, int bpm, String item) {
        long ms = d.atTime(hour, 0).atZone(TOKYO).toInstant().toEpochMilli();
        return new PracticeSession(0, ms, minutes * 60, bpm, item);
    }

    @Test public void dailyTotalsUseLocalDayBoundary() {
        List<PracticeSession> s = new ArrayList<>();
        s.add(at(TODAY, 0, 10, 100, "a"));               // 00:00 JST は今日
        s.add(at(TODAY.minusDays(1), 23, 20, 100, "a")); // 前日 23:00
        PracticeStats st = new PracticeStats(s, TOKYO);
        assertEquals(600, st.secondsOn(TODAY));
        assertEquals(1200, st.secondsOn(TODAY.minusDays(1)));
        assertEquals(1800, st.secondsLastDays(TODAY, 7));
    }

    @Test public void weekWindowExcludesOlderDays() {
        List<PracticeSession> s = new ArrayList<>();
        s.add(at(TODAY.minusDays(6), 12, 30, 0, ""));
        s.add(at(TODAY.minusDays(7), 12, 30, 0, ""));
        PracticeStats st = new PracticeStats(s, TOKYO);
        assertEquals(1800, st.secondsLastDays(TODAY, 7));
        long[] d = st.dailySeconds(TODAY, 7);
        assertEquals(7, d.length);
        assertEquals(1800, d[0]);
        assertEquals(0, d[6]);
    }

    @Test public void streakSurvivesUntilEndOfToday() {
        List<PracticeSession> s = new ArrayList<>();
        for (int i = 1; i <= 3; i++) s.add(at(TODAY.minusDays(i), 20, 15, 0, ""));
        PracticeStats st = new PracticeStats(s, TOKYO);
        assertEquals("今日まだでも昨日までの3日は継続中", 3, st.currentStreak(TODAY));
        s.add(at(TODAY, 7, 5, 0, ""));
        assertEquals(4, new PracticeStats(s, TOKYO).currentStreak(TODAY));
        // 2日空くと途切れる
        assertEquals(0, new PracticeStats(s, TOKYO).currentStreak(TODAY.plusDays(2)));
    }

    @Test public void longestStreakFindsBestRun() {
        List<PracticeSession> s = new ArrayList<>();
        for (int i = 0; i < 5; i++) s.add(at(TODAY.minusDays(20 + i), 12, 10, 0, ""));
        for (int i = 0; i < 2; i++) s.add(at(TODAY.minusDays(i), 12, 10, 0, ""));
        s.add(at(TODAY, 18, 10, 0, "")); // 同日2回は1日として数える
        PracticeStats st = new PracticeStats(s, TOKYO);
        assertEquals(5, st.longestStreak());
        assertEquals(2, st.currentStreak(TODAY));
        assertEquals(0, new PracticeStats(Collections.emptyList(), TOKYO).longestStreak());
    }

    @Test public void itemProgressTracksTempoGrowth() {
        List<PracticeSession> s = new ArrayList<>();
        s.add(at(TODAY.minusDays(10), 12, 20, 80, "Scale C"));
        s.add(at(TODAY.minusDays(5), 12, 20, 96, "scale c ")); // 大文字小文字・空白違いは同じ項目
        s.add(at(TODAY, 12, 20, 0, "Scale C"));                // テンポなし記録は伸びに影響しない
        s.add(at(TODAY, 13, 90, 120, "Song A"));
        s.add(at(TODAY, 14, 5, 120, ""));                      // 項目なしは除外
        List<PracticeStats.ItemProgress> p = new PracticeStats(s, TOKYO).itemProgress();
        assertEquals(2, p.size());
        assertEquals("Song A", p.get(0).item); // 練習時間の長い順
        PracticeStats.ItemProgress scale = p.get(1);
        assertEquals("Scale C", scale.item);
        assertEquals(80, scale.firstBpm);
        assertEquals(96, scale.bestBpm);
        assertEquals(3, scale.sessions);
        assertEquals(3600, scale.totalSec);
        assertEquals(20, scale.growthPercent());
    }

    @Test public void formatting() {
        assertEquals("00:00", TimeFormat.clock(0));
        assertEquals("05:09", TimeFormat.clock(309));
        assertEquals("1:02:03", TimeFormat.clock(3723));
        assertEquals("0m", TimeFormat.compact(59));
        assertEquals("45m", TimeFormat.compact(45 * 60));
        assertEquals("1h 05m", TimeFormat.compact(65 * 60));
        assertEquals("plain", TimeFormat.csv("plain"));
        assertEquals("\"a,b\"", TimeFormat.csv("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", TimeFormat.csv("say \"hi\""));
    }
}
