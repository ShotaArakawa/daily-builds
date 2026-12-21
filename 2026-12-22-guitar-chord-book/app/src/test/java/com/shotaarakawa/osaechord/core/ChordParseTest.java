package com.shotaarakawa.osaechord.core;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class ChordParseTest {
    private static void same(String input, String expected) {
        Chord c = Chord.parse(input);
        assertNotNull(input, c);
        assertEquals(input, expected, c.name());
    }

    @Test public void basicTriads() {
        same("C", "C"); same("Am", "Am"); same("F#m", "F#m"); same("Bb", "Bb"); same("Ebm", "Ebm");
        same("c", "C"); same("Amin", "Am"); same("A-", "Am");
    }

    @Test public void seventhSpellings() {
        same("Cmaj7", "CM7"); same("CΔ7", "CM7"); same("C△7", "CM7"); same("CMaj7", "CM7");
        same("Am7", "Am7"); same("Am7-5", "Am7(b5)"); same("Bm7(b5)", "Bm7(b5)"); same("Bø", "Bm7(b5)");
        same("Cm(maj7)", "CmM7"); same("G7sus4", "G7sus4"); same("E7(b9)", "E7(b9)"); same("C7#5", "C7(#5)");
    }

    @Test public void tensionsAndOthers() {
        same("Cadd9", "Cadd9"); same("C(add9)", "Cadd9"); same("Cm(add9)", "Cmadd9"); same("C6/9", "C6(9)");
        same("Dsus", "Dsus4"); same("Edim", "Edim"); same("Bdim7", "Bdim7"); same("Bo7", "Bdim7"); same("C+", "Caug");
        same("E5", "E5"); same("A9", "A9");
    }

    @Test public void slashAndOn() {
        same("D/F#", "D/F#"); same("C/G", "C/G"); same("ConE", "C/E"); same("C on E", "C/E"); same("Am7/G", "Am7/G");
        Chord c = Chord.parse("C/C");
        assertFalse(c.isSlash());
    }

    @Test public void fullWidth() { same("Ｇ７", "G7"); same("Ｆ＃ｍ", "F#m"); }

    @Test public void rejectsGarbage() {
        assertNull(Chord.parse("")); assertNull(Chord.parse("H")); assertNull(Chord.parse("Cxyz")); assertNull(Chord.parse("C/Q"));
    }

    @Test public void tonesAndMasks() {
        Chord c7 = Chord.parse("C7");
        assertEquals((1 << 0) | (1 << 4) | (1 << 7) | (1 << 10), c7.toneMask());
        assertEquals((1 << 0) | (1 << 4) | (1 << 10), c7.requiredMask());
        assertEquals(1 << 7, c7.optionalMask());
        assertEquals(6, Chord.parse("D/F#").bassPc());
    }

    @Test public void transposeKeepsTypeAndBass() {
        assertEquals("D/F#", Chord.parse("C/E").transpose(2).name());
        assertEquals("Bb", Chord.parse("A").transpose(1).name());
        assertEquals("F#m7", Chord.parse("Em7").transpose(2).name());
        assertEquals("Ab", Chord.parse("C").transpose(-4).name());
    }

    @Test public void parseList() {
        List<String> skipped = new ArrayList<>();
        List<Chord> l = Chord.parseList("A E | F#m D → Bm7, E7  N.C.", skipped);
        assertEquals(6, l.size());
        assertEquals("F#m", l.get(2).name());
        assertEquals(1, skipped.size());
    }

    @Test public void noteParse() {
        assertEquals(1, Note.parse("C#")); assertEquals(1, Note.parse("Db")); assertEquals(10, Note.parse("B♭"));
        assertEquals(-1, Note.parse("X")); assertEquals("E2", Note.nameWithOctave(40, false));
    }
}
