package com.shotaarakawa.stagesheet.core;

import static org.junit.Assert.*;

import org.junit.Test;

public class ScrollAndPedalTest {
    @Test public void durationFromDirectiveTempoOrDefault() {
        assertEquals(225, ScrollPlan.durationSec(ChordPro.parse("{duration: 3:45}\na")));
        // 20行 × 8拍 ÷ 120BPM = 80 秒
        StringBuilder b = new StringBuilder("{tempo: 120}\n");
        for (int i = 0; i < 20; i++) b.append("[C]line\n");
        assertEquals(80, ScrollPlan.durationSec(ChordPro.parse(b.toString())));
        assertEquals(60, ScrollPlan.durationSec(ChordPro.parse("{tempo: 200}\na")));
        assertEquals(180, ScrollPlan.durationSec(ChordPro.parse("a\nb")));
    }

    @Test public void speedCoversTravelWithinSong() {
        float v = ScrollPlan.pxPerSec(3000, 1000, 150, 1f);
        assertEquals(12f, ScrollPlan.leadInSec(150), 0.001);
        assertEquals(2000f / (150 - 12), v, 0.001);
        assertEquals(v * 2, ScrollPlan.pxPerSec(3000, 1000, 150, 5f), 0.001);
        assertEquals(0f, ScrollPlan.pxPerSec(800, 1000, 200, 1f), 0);
        assertEquals(15f, ScrollPlan.leadInSec(600), 0);
    }

    @Test public void speedSteps() {
        assertEquals(1.1f, ScrollPlan.step(1f, 1), 0);
        assertEquals(0.5f, ScrollPlan.step(0.5f, -1), 0);
        assertEquals(2.0f, ScrollPlan.step(1.95f, 1), 0);
        assertEquals(1f, ScrollPlan.clampSpeed(Float.NaN), 0);
    }

    @Test public void pedalKeys() {
        assertEquals(Pedal.Action.NEXT_PAGE, Pedal.forKey(Pedal.KEYCODE_PAGE_DOWN, false));
        assertEquals(Pedal.Action.NEXT_PAGE, Pedal.forKey(Pedal.KEYCODE_DPAD_RIGHT, false));
        assertEquals(Pedal.Action.PREV_PAGE, Pedal.forKey(Pedal.KEYCODE_PAGE_UP, false));
        assertEquals(Pedal.Action.TOGGLE_SCROLL, Pedal.forKey(Pedal.KEYCODE_MEDIA_PLAY_PAUSE, false));
        assertEquals(Pedal.Action.NEXT_SONG, Pedal.forKey(Pedal.KEYCODE_MEDIA_NEXT, false));
        assertEquals(Pedal.Action.NONE, Pedal.forKey(Pedal.KEYCODE_VOLUME_DOWN, false));
        assertEquals(Pedal.Action.NEXT_PAGE, Pedal.forKey(Pedal.KEYCODE_VOLUME_DOWN, true));
        assertEquals(Pedal.Action.NONE, Pedal.forKey(4 /* BACK */, true));
    }

    @Test public void pagingKeepsOverlapAndClamps() {
        assertEquals(850, Pedal.pageTarget(0, 1000, 5000, true, 0.15f));
        assertEquals(4000, Pedal.pageTarget(3900, 1000, 5000, true, 0.15f));
        assertEquals(0, Pedal.pageTarget(500, 1000, 5000, false, 0.15f));
        assertEquals(0, Pedal.pageTarget(0, 1000, 600, true, 0.15f));
        assertTrue(Pedal.atEnd(4000, 1000, 5000));
        assertFalse(Pedal.atEnd(3000, 1000, 5000));
        assertTrue(Pedal.atEnd(0, 1000, 600));
    }
}
