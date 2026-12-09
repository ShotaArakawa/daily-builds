package com.shotaarakawa.voxrange.core;

import static org.junit.Assert.*;

import org.junit.Test;

public class RangeTrackerTest {
    static PitchResult note(double midi) {
        return PitchResult.voiced(Notes.midiToHz(midi), 0.95, 0.2);
    }

    static int hold(RangeTracker t, double midi, int frames) {
        int confirmed = RangeTracker.NONE;
        for (int i = 0; i < frames; i++) {
            int n = t.feed(note(midi));
            if (n != RangeTracker.NONE) confirmed = n;
        }
        return confirmed;
    }

    @Test public void heldNoteIsConfirmedOnce() {
        RangeTracker t = RangeTracker.standard();
        int confirmations = 0;
        for (int i = 0; i < 50; i++) if (t.feed(note(60)) != RangeTracker.NONE) confirmations++;
        assertEquals(1, confirmations);
        assertEquals(60, t.lowest());
        assertEquals(60, t.highest());
        assertEquals(1.0, t.holdProgress(), 1e-9);
    }

    @Test public void shortBlipsAreIgnored() {
        RangeTracker t = RangeTracker.standard();
        hold(t, 57, 20);
        hold(t, 81, 3);          // 一瞬の裏返り
        hold(t, 45, 5);          // オクターブ下の誤検出
        hold(t, 57, 20);
        assertEquals(57, t.lowest());
        assertEquals(57, t.highest());
    }

    @Test public void scaleBuildsRange() {
        RangeTracker t = RangeTracker.standard();
        for (int m = 50; m <= 70; m++) hold(t, m, 12);
        assertEquals(50, t.lowest());
        assertEquals(70, t.highest());
    }

    @Test public void vibratoStaysOneNote() {
        RangeTracker t = RangeTracker.standard();
        int confirmations = 0;
        for (int i = 0; i < 60; i++) {
            double m = 64 + 0.4 * Math.sin(i * 0.8);   // ±40 セントのビブラート
            if (t.feed(note(m)) != RangeTracker.NONE) confirmations++;
        }
        assertEquals(1, confirmations);
        assertEquals(64, t.highest());
    }

    @Test public void slightlyFlatNoteRoundsToNearest() {
        RangeTracker t = RangeTracker.standard();
        assertEquals(72, hold(t, 71.7, 12));
    }

    @Test public void unvoicedOrUnclearBreaksTheRun() {
        RangeTracker t = RangeTracker.standard();
        for (int i = 0; i < 30; i++) {
            t.feed(note(62));
            if (i % 5 == 4) t.feed(PitchResult.voiced(Notes.midiToHz(62), 0.5, 0.2)); // 濁った声
        }
        assertFalse(t.hasRange());
        assertTrue(Double.isNaN(t.liveMidi()));
        t.feed(PitchResult.unvoiced(0));
        assertEquals(0.0, t.holdProgress(), 1e-9);
    }

    @Test public void outOfVoiceBandIgnored() {
        RangeTracker t = RangeTracker.standard();
        for (int i = 0; i < 30; i++) t.feed(PitchResult.voiced(2000, 0.99, 0.3));
        assertFalse(t.hasRange());
    }

    @Test public void longHoldDoesNotOverflowAndResetClears() {
        RangeTracker t = RangeTracker.standard();
        hold(t, 55, 5000);
        assertEquals(55, t.lowest());
        t.reset();
        assertFalse(t.hasRange());
        assertEquals(RangeTracker.NONE, t.highest());
    }
}
