package com.shotaarakawa.eardrill.core;

import static org.junit.Assert.*;

import java.util.Random;
import org.junit.Test;

public class DrillSessionTest {
    private DrillSession session(int n) {
        return new DrillSession(new QuestionGenerator(Course.INTERVAL_INTRO, new Random(5), null), n);
    }

    @Test public void tenQuestionsThenFinished() {
        DrillSession s = session(10);
        int answered = 0;
        do {
            assertEquals(answered + 1, s.number());
            assertTrue(s.answer(s.current().answer));
            answered++;
        } while (s.next());
        assertEquals(10, answered);
        assertTrue(s.isFinished());
        assertEquals(10, s.correctCount());
        assertTrue(s.missedItems().isEmpty());
    }

    @Test public void wrongAnswersCountedAndMissedListedOnce() {
        DrillSession s = session(20);
        do {
            Item correct = s.current().answer;
            Item wrong = correct == Interval.P8 ? Interval.P5 : Interval.P8;
            assertFalse(s.answer(wrong));
        } while (s.next());
        assertEquals(0, s.correctCount());
        assertEquals(20, s.results().size());
        assertTrue(s.missedItems().size() <= Course.INTERVAL_INTRO.items().size());
        assertEquals(s.missedItems().size(), new java.util.HashSet<>(s.missedItems()).size());
    }

    @Test(expected = IllegalStateException.class)
    public void cannotAnswerTwice() {
        DrillSession s = session(3);
        s.answer(s.current().answer);
        s.answer(s.current().answer);
    }

    @Test(expected = IllegalStateException.class)
    public void cannotSkipUnanswered() {
        session(3).next();
    }
}
