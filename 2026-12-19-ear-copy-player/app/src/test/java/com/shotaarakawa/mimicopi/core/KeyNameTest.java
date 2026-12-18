package com.shotaarakawa.mimicopi.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class KeyNameTest {
    @Test public void parse() {
        assertEquals(0, KeyName.rootIndex("C"));
        assertEquals(3, KeyName.rootIndex("Eb"));
        assertEquals(3, KeyName.rootIndex("E♭"));
        assertEquals(6, KeyName.rootIndex("F#m"));
        assertEquals(11, KeyName.rootIndex("Cb"));
        assertEquals(9, KeyName.rootIndex(" am "));
        assertEquals(-1, KeyName.rootIndex("H"));
        assertEquals(-1, KeyName.rootIndex("Cadd9"));
        assertEquals(-1, KeyName.rootIndex(""));
    }

    @Test public void shiftMajor() {
        assertEquals("D", KeyName.shifted("E♭", -1));
        assertEquals("E♭", KeyName.shifted("C", 3));
        assertEquals("F#", KeyName.shifted("E", 2));
        assertEquals("A♭", KeyName.shifted("G", 1));
        assertEquals("C", KeyName.shifted("C", 12));
        assertEquals("B♭", KeyName.shifted("C", -2));
    }

    @Test public void shiftMinor() {
        assertEquals("Bm", KeyName.shifted("Am", 2));
        assertEquals("F#m", KeyName.shifted("Em", 2));
        assertEquals("C#m", KeyName.shifted("Bm", 2));
        assertEquals("E♭m", KeyName.shifted("Dm", 1));
        assertEquals("B♭m", KeyName.shifted("Am", 1));
    }

    @Test public void unknownKey() {
        assertNull(KeyName.shifted("", 2));
        assertNull(KeyName.shifted(null, 2));
    }
}
