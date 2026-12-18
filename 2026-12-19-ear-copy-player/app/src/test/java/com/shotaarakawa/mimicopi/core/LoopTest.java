package com.shotaarakawa.mimicopi.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LoopTest {
    private static final long DUR = 240_000;

    @Test public void aThenB() {
        Loop l = Loop.NONE.setA(10_000);
        assertTrue(l.hasA());
        assertFalse(l.enabled);
        l = l.setB(20_000, DUR);
        assertTrue(l.enabled);
        assertEquals(10_000, l.length());
    }

    @Test public void bWithoutAStartsAtZero() {
        Loop l = Loop.NONE.setB(5_000, DUR);
        assertEquals(0, l.a);
        assertTrue(l.enabled);
    }

    @Test public void bTooCloseIsRejected() {
        Loop l = Loop.NONE.setA(10_000);
        assertNull(l.setB(10_100, DUR));
        assertNull(l.setB(9_000, DUR));
    }

    @Test public void bClampedToDuration() {
        Loop l = Loop.NONE.setA(230_000).setB(999_999, DUR);
        assertEquals(DUR, l.b);
    }

    @Test public void aAfterBClearsB() {
        Loop l = new Loop(10_000, 20_000, true).setA(25_000);
        assertEquals(25_000, l.a);
        assertFalse(l.hasB());
        assertFalse(l.enabled);
    }

    @Test public void cycleOneButton() {
        Loop l = Loop.NONE.cycle(1_000, DUR);
        assertTrue(l.hasA() && !l.hasB());
        Loop same = l.cycle(1_100, DUR); // 近すぎ → 変化なし
        assertEquals(l, same);
        l = l.cycle(9_000, DUR);
        assertTrue(l.enabled);
        assertEquals(Loop.NONE, l.cycle(12_000, DUR));
    }

    @Test public void nudgeKeepsOrder() {
        Loop l = new Loop(10_000, 10_500, true);
        Loop n = l.nudgeA(+Loop.NUDGE_MS * 5);
        assertEquals(10_500 - Loop.MIN_LENGTH_MS, n.a);
        n = l.nudgeB(-Loop.NUDGE_MS * 10, DUR);
        assertEquals(10_000 + Loop.MIN_LENGTH_MS, n.b);
        assertEquals(0, new Loop(50, 5_000, true).nudgeA(-1_000).a);
        assertEquals(DUR, new Loop(0, DUR - 50, true).nudgeB(1_000, DUR).b);
    }

    @Test public void jumpAndClamp() {
        Loop l = new Loop(10_000, 20_000, true);
        assertFalse(l.shouldJump(19_999));
        assertTrue(l.shouldJump(20_000));
        assertEquals(10_000, l.clampStart(30_000));
        assertEquals(10_000, l.clampStart(5_000));
        assertEquals(15_000, l.clampStart(15_000));
        Loop off = l.toggle();
        assertFalse(off.enabled);
        assertFalse(off.shouldJump(25_000));
        assertEquals(25_000, off.clampStart(25_000));
        assertTrue(off.toggle().enabled);
    }

    @Test public void incompleteCannotEnable() {
        Loop l = new Loop(1_000, Loop.UNSET, true);
        assertFalse(l.enabled);
        assertEquals(l, l.toggle());
    }
}
