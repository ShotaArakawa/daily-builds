package com.shotaarakawa.stagesheet.core;

import static org.junit.Assert.*;

import org.junit.Test;

public class DurationsAndWidthTest {
    @Test public void durations() {
        assertEquals(225, Durations.parse("3:45"));
        assertEquals(225, Durations.parse("３：４５"));
        assertEquals(225, Durations.parse("225"));
        assertEquals(225, Durations.parse("3分45秒"));
        assertEquals(180, Durations.parse("3分"));
        assertEquals(0, Durations.parse("3:75"));
        assertEquals(0, Durations.parse("abc"));
        assertEquals(0, Durations.parse(null));
        assertEquals("3:05", Durations.format(185));
        assertEquals("", Durations.format(0));
    }

    @Test public void widths() {
        assertEquals(2, TextWidth.of("あ"));
        assertEquals(1, TextWidth.of("a"));
        assertEquals(5, TextWidth.of("aあｂ"));
        assertEquals(2, TextWidth.of("𠮷"));
        assertEquals(1, TextWidth.indexAtColumn("あいう", 2));
        assertEquals(0, TextWidth.indexAtColumn("あいう", 1));
        assertEquals(-1, TextWidth.indexAtColumn("あ", 2));
    }
}
