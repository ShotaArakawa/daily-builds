package com.shotaarakawa.eardrill.core;

import static org.junit.Assert.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import org.junit.Test;

public class QuestionGeneratorTest {
    @Test public void notesStayInRangeAndMatchItem() {
        for (Course c : Course.values()) {
            QuestionGenerator g = new QuestionGenerator(c, new Random(1), null);
            for (int i = 0; i < 500; i++) {
                Question q = g.next();
                assertTrue(q.lowest() >= QuestionGenerator.LOW_LIMIT);
                assertTrue(q.highest() <= QuestionGenerator.HIGH_LIMIT);
                assertTrue(c.items().contains(q.answer));
                assertEquals(q.answer.span(), q.highest() - q.lowest());
                assertEquals(q.answer.offsets().length, q.notes.length);
            }
        }
    }

    @Test public void neverSameItemTwiceInARow() {
        QuestionGenerator g = new QuestionGenerator(Course.CHORD_MAJ_MIN, new Random(7), null);
        Item prev = null;
        for (int i = 0; i < 200; i++) {
            Item it = g.next().answer;
            assertNotSame(prev, it);
            prev = it;
        }
    }

    @Test public void melodicRandomResolvesToBothDirections() {
        QuestionGenerator g = new QuestionGenerator(Course.INTERVAL_ALL, new Random(3), null);
        int up = 0, down = 0;
        for (int i = 0; i < 400; i++) {
            Question q = g.next();
            if (q.style == Style.ASCENDING) {
                up++;
                assertTrue(q.notes[0] < q.notes[1]);
            } else {
                assertEquals(Style.DESCENDING, q.style);
                down++;
                assertTrue(q.notes[0] > q.notes[1]);
            }
        }
        assertTrue(up > 120 && down > 120);
    }

    @Test public void weakItemsAppearMoreOften() {
        Map<String, ItemScore> scores = new HashMap<>();
        scores.put(Interval.MAJ3.key(), new ItemScore(40, 10)); // 苦手
        scores.put(Interval.P4.key(), new ItemScore(40, 40));
        scores.put(Interval.P5.key(), new ItemScore(40, 40));
        scores.put(Interval.P8.key(), new ItemScore(40, 40));
        QuestionGenerator g = new QuestionGenerator(Course.INTERVAL_INTRO, new Random(11), scores);
        assertTrue(g.weightOf(Interval.MAJ3) > g.weightOf(Interval.P4) * 2);
        int m3 = 0, p4 = 0;
        for (int i = 0; i < 4000; i++) {
            Item it = g.next().answer;
            if (it == Interval.MAJ3) m3++;
            if (it == Interval.P4) p4++;
        }
        assertTrue("M3=" + m3 + " P4=" + p4, m3 > p4 * 1.8);
    }

    @Test public void unseenItemsGetMiddleWeight() {
        QuestionGenerator g = new QuestionGenerator(Course.INTERVAL_INTRO, new Random(0), null);
        assertEquals(2.5, g.weightOf(Interval.P5), 1e-9);
    }

    @Test public void sameSeedSameQuestions() {
        QuestionGenerator a = new QuestionGenerator(Course.CHORD_TRIADS, new Random(42), null);
        QuestionGenerator b = new QuestionGenerator(Course.CHORD_TRIADS, new Random(42), null);
        for (int i = 0; i < 50; i++) {
            Question qa = a.next(), qb = b.next();
            assertSame(qa.answer, qb.answer);
            assertArrayEquals(qa.notes, qb.notes);
        }
    }
}
