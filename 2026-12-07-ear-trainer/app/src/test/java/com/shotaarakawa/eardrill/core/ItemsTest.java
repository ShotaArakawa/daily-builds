package com.shotaarakawa.eardrill.core;

import static org.junit.Assert.*;

import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

public class ItemsTest {
    @Test public void intervalSemitonesAreOneToTwelve() {
        int expected = 1;
        for (Interval i : Interval.values()) {
            assertEquals(expected++, i.semitones);
            assertArrayEquals(new int[] {0, i.semitones}, i.offsets());
        }
    }

    @Test public void keysAreUniqueAcrossAllItems() {
        Set<String> keys = new HashSet<>();
        for (Interval i : Interval.values()) assertTrue(keys.add(i.key()));
        for (ChordType c : ChordType.values()) assertTrue(keys.add(c.key()));
        assertTrue(keys.contains("I:M3"));
        assertTrue(keys.contains("C:m7"));
    }

    @Test public void chordShapes() {
        assertArrayEquals(new int[] {0, 4, 7}, ChordType.MAJOR.offsets());
        assertArrayEquals(new int[] {0, 3, 6, 10}, ChordType.MIN7B5.offsets());
        assertEquals(11, ChordType.MAJ7.span());
        // offsets() はコピーを返す(呼び出し側が壊しても定義は変わらない)
        ChordType.MAJOR.offsets()[1] = 99;
        assertEquals(4, ChordType.MAJOR.offsets()[1]);
    }

    @Test public void labelsExistInBothLanguages() {
        for (Course c : Course.values()) {
            for (Item it : c.items()) {
                assertFalse(it.label(true).isEmpty());
                assertFalse(it.label(false).isEmpty());
            }
        }
    }

    @Test public void courseIdsRoundTripAndProCourses() {
        for (Course c : Course.values()) assertSame(c, Course.byId(c.id));
        assertSame(Course.INTERVAL_INTRO, Course.byId("unknown"));
        assertTrue(Course.INTERVAL_HARMONIC.pro);
        assertTrue(Course.CHORD_SEVENTHS.pro);
        assertFalse(Course.INTERVAL_INTRO.pro);
    }
}
