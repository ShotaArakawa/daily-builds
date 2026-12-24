package com.shotaarakawa.rokuon.core;

import static org.junit.Assert.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class TakeTest {
    static Take take(String file, String song, String at, long ms, int stars) {
        return new Take(file, file, song, LocalDateTime.parse(at), ms, stars, "");
    }

    @Test public void lineRoundTripWithSpecialChars() {
        Take t = new Take("take_1.wav", "サビ\tテスト\\", "マリーゴールド", LocalDateTime.parse("2026-12-25T21:30:05"),
                183_400, 2, "2行目\nピッチ甘い");
        Take r = Take.fromLine(t.toLine());
        assertEquals(t.file, r.file);
        assertEquals("サビ\tテスト\\", r.title);
        assertEquals("マリーゴールド", r.song);
        assertEquals(t.createdAt, r.createdAt);
        assertEquals(183_400, r.durationMs);
        assertEquals(2, r.stars);
        assertEquals("2行目\nピッチ甘い", r.memo);
        assertFalse(t.toLine().contains("\n"));
    }

    @Test public void starsClampAndTap() {
        Take t = take("a", "", "2026-12-25T10:00:00", 1000, 9);
        assertEquals(3, t.stars);
        t.tapStar(3);
        assertEquals(0, t.stars);
        t.tapStar(2);
        assertEquals("★★☆", t.starsLabel());
    }

    @Test public void listParseSkipsBrokenLinesAndSortsNewestFirst() {
        String text = take("old", "", "2026-12-20T10:00:00", 1000, 0).toLine() + "\n"
                + "garbage line\n\n"
                + take("new", "", "2026-12-25T10:00:00", 1000, 0).toLine() + "\n";
        TakeList l = TakeList.parse(text);
        assertEquals(2, l.size());
        assertEquals("new", l.all().get(0).file);
        assertEquals(2, TakeList.parse(l.serialize()).size());
    }

    @Test public void numberingPerDayAndSong() {
        TakeList l = new TakeList();
        LocalDate d = LocalDate.parse("2026-12-25");
        assertEquals(1, l.nextNumber(d, ""));
        l.add(take("a", "", "2026-12-25T10:00:00", 1000, 0));
        l.add(take("b", "曲A", "2026-12-25T11:00:00", 1000, 0));
        l.add(take("c", "曲A", "2026-12-25T12:00:00", 1000, 0));
        l.add(take("d", "曲A", "2026-12-24T12:00:00", 1000, 0));
        assertEquals(2, l.nextNumber(d, ""));
        assertEquals(3, l.nextNumber(d, " 曲A "));
        assertEquals(1, l.nextNumber(d, "曲B"));
    }

    @Test public void filterGroupSongsAndCompare() {
        TakeList l = new TakeList();
        l.add(take("a", "曲A", "2026-12-24T10:00:00", 1000, 1));
        l.add(take("b", "曲B", "2026-12-25T09:00:00", 1000, 0));
        l.add(take("c", "曲A", "2026-12-25T11:00:00", 1000, 0));
        assertEquals(2, l.filter("曲A", false).size());
        assertEquals(1, l.filter(null, true).size());
        Map<LocalDate, List<Take>> g = TakeList.byDay(l.all());
        assertEquals(LocalDate.parse("2026-12-25"), g.keySet().iterator().next());
        assertEquals(2, g.get(LocalDate.parse("2026-12-25")).size());
        assertEquals(List.of("曲A", "曲B"), l.songs());
        assertEquals("a", l.previousOfSameSong(l.find("c")).file);
        assertNull(l.previousOfSameSong(l.find("a")));
        assertTrue(l.remove("b"));
        assertFalse(l.remove("zzz"));
        assertNull(l.find("b"));
    }

    @Test public void statsStreakAndTotals() {
        TakeList l = new TakeList();
        LocalDate today = LocalDate.parse("2026-12-25");
        l.add(take("a", "", "2026-12-25T10:00:00", 5 * 60_000, 0));
        l.add(take("b", "", "2026-12-25T11:00:00", 7 * 60_000, 0));
        l.add(take("c", "", "2026-12-24T11:00:00", 60_000, 0));
        l.add(take("d", "", "2026-12-23T11:00:00", 60_000, 0));
        l.add(take("e", "", "2026-12-21T11:00:00", 60_000, 0));
        assertEquals(12 * 60_000, Stats.totalMs(l.all(), today));
        assertEquals(3, Stats.streak(l.all(), today));
        // 今日まだでも昨日まで続いていれば途切れない
        assertEquals(3, Stats.streak(l.all(), today.plusDays(1)));
        assertEquals(0, Stats.streak(l.all(), today.plusDays(2)));
        long[] w = Stats.last7(l.all(), today);
        assertEquals(12 * 60_000, w[6]);
        assertEquals(60_000, w[2]);
        assertEquals("今日 2 テイク・12分 / 3日連続", Stats.summary(l.all(), today));
        assertEquals("今日はまだ録っていません", Stats.summary(new TakeList().all(), today));
    }

    @Test public void formats() {
        assertEquals("0:07", Format.duration(7_900));
        assertEquals("3:25", Format.duration(205_000));
        assertEquals("1:02:03", Format.duration(3_723_000));
        assertEquals("0:07.3", Format.elapsed(7_350));
        assertEquals("45分", Format.minutes(45 * 60_000));
        assertEquals("1時間20分", Format.minutes(80 * 60_000));
        assertEquals("2時間", Format.minutes(120 * 60_000));
        assertEquals("1分未満", Format.minutes(10_000));
        LocalDate today = LocalDate.parse("2026-12-25");
        assertEquals("今日", Format.dayHeader(today, today));
        assertEquals("昨日", Format.dayHeader(today.minusDays(1), today));
        assertEquals("12/23(水)", Format.dayHeader(today.minusDays(2), today));
        assertEquals("2025/12/25(木)", Format.dayHeader(today.minusYears(1), today));
        LocalDateTime at = LocalDateTime.parse("2026-12-25T21:30:05");
        assertEquals("12/25 夜 #3", Format.defaultTitle("", at, 3));
        assertEquals("マリーゴールド #2", Format.defaultTitle(" マリーゴールド ", at, 2));
        assertEquals("深夜", Format.partOfDay(2));
        assertEquals("take_20261225_213005.wav", Format.fileName(at));
        assertEquals("曲A_サビ_1_.wav", Format.shareName("曲A/サビ #1?"));
        assertEquals("take.wav", Format.shareName("  "));
    }

    @Test public void plan() {
        assertTrue(Plan.canAddTake(29, false));
        assertFalse(Plan.canAddTake(30, false));
        assertTrue(Plan.canAddTake(999, true));
        assertTrue(Plan.maxRecordMs(true) > Plan.maxRecordMs(false));
        assertFalse(Plan.canCompare(false));
    }
}
