package com.shotaarakawa.eardrill.core;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class TrainingStatsTest {
    static final long TODAY = 20_000;

    private static void add(List<AnswerRecord> l, long day, int n, int correct, String key) {
        for (int i = 0; i < n; i++) l.add(new AnswerRecord(day, "int_intro", key, i < correct));
    }

    @Test public void streakCountsGoalDaysAndToleratesTodayNotDone() {
        List<AnswerRecord> l = new ArrayList<>();
        add(l, TODAY - 3, 10, 5, "I:M3");
        add(l, TODAY - 2, 10, 5, "I:M3");
        add(l, TODAY - 1, 12, 5, "I:M3");
        add(l, TODAY, 4, 4, "I:M3"); // 今日は目標未達
        TrainingStats s = new TrainingStats(l);
        assertEquals(3, s.streak(TODAY));
        assertFalse(s.goalMet(TODAY));
        add(l, TODAY, 6, 6, "I:M3");
        assertEquals(4, new TrainingStats(l).streak(TODAY));
    }

    @Test public void streakBreaksOnShortDayOrGap() {
        List<AnswerRecord> l = new ArrayList<>();
        add(l, TODAY - 3, 10, 10, "I:P5");
        add(l, TODAY - 2, 9, 9, "I:P5"); // 9問 → 未達
        add(l, TODAY - 1, 10, 10, "I:P5");
        TrainingStats s = new TrainingStats(l);
        assertEquals(1, s.streak(TODAY));
        assertEquals(0, new TrainingStats(l).streak(TODAY + 2));
    }

    @Test public void bestStreak() {
        List<AnswerRecord> l = new ArrayList<>();
        for (int d = 0; d < 5; d++) add(l, 100 + d, 10, 10, "I:P5");
        add(l, 106, 10, 10, "I:P5");
        add(l, 107, 10, 10, "I:P5");
        add(l, 108, 3, 3, "I:P5");
        assertEquals(5, new TrainingStats(l).bestStreak());
    }

    @Test public void accuracyAndItemScores() {
        List<AnswerRecord> l = new ArrayList<>();
        add(l, TODAY - 10, 10, 0, "I:M3"); // 7日より前
        add(l, TODAY - 1, 10, 8, "I:M3");
        add(l, TODAY, 10, 6, "I:P4");
        TrainingStats s = new TrainingStats(l);
        assertEquals(0.7, s.accuracyInLastDays(TODAY, 7), 1e-9);
        assertEquals(-1, s.accuracyInLastDays(TODAY - 30, 7), 1e-9);
        assertEquals(20, s.score("I:M3").attempts);
        assertEquals(8, s.score("I:M3").correct);
        assertEquals(-1, s.score("I:P8").accuracy(), 1e-9);
        assertEquals(30, s.totalAnswers());
        assertEquals(2, s.scores(Course.INTERVAL_INTRO).size());
        assertEquals(14.0 / 30, s.accuracy(Course.INTERVAL_INTRO), 1e-9);
    }

    @Test public void weakestNeedsThreeAttempts() {
        List<AnswerRecord> l = new ArrayList<>();
        add(l, TODAY, 2, 0, "I:M3");
        add(l, TODAY, 5, 3, "I:P4");
        add(l, TODAY, 5, 5, "I:P5");
        assertSame(Interval.P4, new TrainingStats(l).weakest(Course.INTERVAL_INTRO));
        assertNull(new TrainingStats(new ArrayList<>()).weakest(Course.INTERVAL_INTRO));
    }

    @Test public void scoresAreSeparatedPerCourse() {
        List<AnswerRecord> l = new ArrayList<>();
        for (int i = 0; i < 10; i++) l.add(new AnswerRecord(TODAY, "int_all", "I:M3", true));
        for (int i = 0; i < 10; i++) l.add(new AnswerRecord(TODAY, "int_harm", "I:M3", i < 2));
        TrainingStats s = new TrainingStats(l);
        assertEquals(1.0, s.score(Course.INTERVAL_ALL, Interval.MAJ3).accuracy(), 1e-9);
        assertEquals(0.2, s.score(Course.INTERVAL_HARMONIC, Interval.MAJ3).accuracy(), 1e-9);
        assertEquals(20, s.score("I:M3").attempts);
        assertEquals(1, s.scores(Course.INTERVAL_HARMONIC).size());
        assertEquals(-1, s.accuracy(Course.CHORD_TRIADS), 1e-9);
        assertEquals(0.6, s.accuracyInLastDays(TODAY, 1), 1e-9);
    }

    @Test public void shareTextContainsScoreStreakAndTags() {
        String ja = ShareText.build(true, "インターバル入門", 9, 10, 12);
        assertTrue(ja.contains("9/10"));
        assertTrue(ja.contains("12日連続"));
        assertTrue(ja.contains("#音感トレーニング"));
        assertTrue(ja.contains(ShareText.STORE_URL));
        String en = ShareText.build(false, "Intervals", 7, 10, 1);
        assertTrue(en.contains("7/10"));
        assertFalse(en.contains("streak"));
    }
}
