package com.shotaarakawa.mimicopi.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SeekTest {
    @Test public void clampsToSong() {
        assertEquals(0, Seek.by(3_000, -5_000, 100_000, null));
        assertEquals(100_000, Seek.by(98_000, 5_000, 100_000, null));
        assertEquals(45_000, Seek.by(50_000, -5_000, 100_000, Loop.NONE));
    }

    @Test public void staysInsideLoop() {
        Loop l = new Loop(40_000, 60_000, true);
        assertEquals(40_000, Seek.by(42_000, -5_000, 100_000, l));
        assertEquals(60_000, Seek.by(58_000, 5_000, 100_000, l));
        // ループ OFF なら外にも出られる
        assertEquals(37_000, Seek.by(42_000, -5_000, 100_000, l.toggle()));
    }

    @Test public void unknownDuration() {
        assertEquals(1_000_000, Seek.by(995_000, 5_000, 0, null));
    }

    @Test public void fraction() {
        assertEquals(50_000, Seek.fromFraction(0.5f, 100_000));
        assertEquals(0, Seek.fromFraction(-1f, 100_000));
        assertEquals(100_000, Seek.fromFraction(2f, 100_000));
        assertEquals(0, Seek.fromFraction(0.5f, 0));
    }

    @Test public void backAmount() {
        assertEquals(5_000, Seek.backAmountMs(5, 0.5f, false));
        assertEquals(2_500, Seek.backAmountMs(5, 0.5f, true));
        assertEquals(5_000, Seek.backAmountMs(5, 1.2f, true));
        assertEquals(1_000, Seek.backAmountMs(2, 0.25f, true));
    }
}
