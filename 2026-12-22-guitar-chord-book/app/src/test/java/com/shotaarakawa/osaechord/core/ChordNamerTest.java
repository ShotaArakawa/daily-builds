package com.shotaarakawa.osaechord.core;

import static org.junit.Assert.*;

import java.util.List;
import org.junit.Test;

public class ChordNamerTest {
    private static String top(String code, Tuning t) {
        List<ChordNamer.Match> m = ChordNamer.name(Voicing.parseCode(code, t.strings()), t, 5);
        assertFalse(code, m.isEmpty());
        return m.get(0).chord.name();
    }

    @Test public void guitarShapes() {
        Tuning g = Tuning.GUITAR;
        assertEquals("C", top("x32010", g)); assertEquals("G", top("320003", g)); assertEquals("F", top("133211", g));
        assertEquals("Am", top("x02210", g)); assertEquals("E7", top("020100", g)); assertEquals("CM7", top("x32000", g));
        assertEquals("Bm7(b5)", top("x2323x", g)); assertEquals("Asus4", top("x02230", g)); assertEquals("Cadd9", top("x32030", g));
        assertEquals("E5", top("022xxx", g));
    }

    @Test public void slashChords() {
        Tuning g = Tuning.GUITAR;
        assertEquals("D/F#", top("200232", g));
        assertEquals("C/G", top("332010", g));
        // ベースが構成音にない分数コード
        List<ChordNamer.Match> m = ChordNamer.name(Voicing.parseCode("xx0010", g.strings()), g, 8);
        boolean found = false;
        for (ChordNamer.Match x : m) if (x.chord.name().equals("C/D") || x.chord.name().equals("Am7/D") || x.chord.name().equals("D9sus4")) found = true;
        assertFalse(m.isEmpty());
        assertTrue(m.toString(), found || m.get(0).chord.name().startsWith("D"));
    }

    @Test public void ambiguousShapeOffersAlternatives() {
        // Am7 と C6 は同じ音
        List<ChordNamer.Match> m = ChordNamer.name(Voicing.parseCode("x02010", 6), Tuning.GUITAR, 5);
        assertEquals("Am7", m.get(0).chord.name());
        boolean c6 = false;
        for (ChordNamer.Match x : m) if (x.chord.name().equals("C6/A")) c6 = true;
        assertTrue(m.toString(), c6);
    }

    @Test public void ukuleleIgnoresBass() {
        assertEquals("C", top("0003", Tuning.UKULELE));
        assertEquals("Am7", top("0000", Tuning.UKULELE));
        assertEquals("G7", top("0212", Tuning.UKULELE));
    }

    @Test public void roundTripWithFinder() {
        for (String s : new String[] {"C", "Dm7", "F#m", "Bb", "E7sus4", "GM7", "Am6", "Cdim7", "Eaug"}) {
            Chord c = Chord.parse(s);
            Voicing v = VoicingFinder.easiest(c, Tuning.GUITAR);
            boolean ok = false;
            for (ChordNamer.Match m : ChordNamer.name(v.frets, Tuning.GUITAR, 6)) {
                Chord x = m.chord;
                if (x.root == c.root && x.type == c.type) ok = true;
                // dim7・aug は転回すると同じ形になる
                if ((c.type == ChordType.DIM7 || c.type == ChordType.AUG) && x.type == c.type) ok = true;
            }
            assertTrue(s + " " + v, ok);
        }
    }

    @Test public void tooFewNotes() {
        assertTrue(ChordNamer.name(Voicing.parseCode("xxxxx0", 6), Tuning.GUITAR, 5).isEmpty());
    }
}
