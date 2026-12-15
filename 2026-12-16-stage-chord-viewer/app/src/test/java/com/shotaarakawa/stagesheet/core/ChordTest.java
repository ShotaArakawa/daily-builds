package com.shotaarakawa.stagesheet.core;

import static org.junit.Assert.*;

import org.junit.Test;

public class ChordTest {
    @Test public void recognizesCommonChords() {
        for (String c : new String[]{"C", "Am", "F#m7", "Bb", "Ebmaj7", "Dsus4", "Cadd9", "G7(9)", "Bm7-5", "C/E", "D/F#", "Aaug", "Bdim7", "CM7", "E7sus4", "Am7b5"}) {
            assertTrue(c, Chord.isChord(c));
        }
    }

    @Test public void rejectsWordsAndSectionNames() {
        for (String w : new String[]{"Aメロ", "Bメロ", "Chorus", "Bridge", "Fine", "Dance", "Hello", "", "C/X", "H7"}) {
            assertFalse(w, Chord.isChord(w));
        }
    }

    @Test public void normalizesFullWidthAndUnicodeAccidentals() {
        assertEquals("C#m7", Chord.normalize("Ｃ♯ｍ７"));
        assertEquals("Bb", Chord.normalize("B♭"));
        assertTrue(Chord.isChord("Ｆ♯ｍ"));
    }

    @Test public void transposesRootQualityAndBass() {
        assertEquals("D", Chord.transpose("C", 2, false));
        assertEquals("Bm7", Chord.transpose("Am7", 2, false));
        assertEquals("E/G#", Chord.transpose("D/F#", 2, false));
        assertEquals("Bbmaj7", Chord.transpose("Abmaj7", 2, true));
        assertEquals("A#maj7", Chord.transpose("Abmaj7", 2, false));
        assertEquals("B", Chord.transpose("C", -1, false));
        assertEquals("C", Chord.transpose("C", 12, false));
        assertEquals("N.C.", Chord.transpose("N.C.", 3, false));
    }

    @Test public void keysAndFlatPreference() {
        assertEquals("A", Chord.transposeKey("G", 2));
        assertEquals("Fm", Chord.transposeKey("Em", 1));
        assertEquals("Bb", Chord.transposeKey("A", 1));
        assertEquals("F#", Chord.transposeKey("F", 1));
        assertEquals("Eb", Chord.transposeKey("E", -1));
        assertTrue(Chord.isMinorKey("C#m"));
        assertFalse(Chord.isMinorKey("Cmaj7"));
        assertEquals(-1, Chord.keyRoot("サビ"));
    }
}
