package com.shotaarakawa.osaechord.core;

import static org.junit.Assert.*;

import java.util.List;
import org.junit.Test;

public class VoicingFinderTest {
    private static String first(String chord, Tuning t) {
        return VoicingFinder.find(Chord.parse(chord), t, 8).get(0).code();
    }

    private static boolean inTop(String chord, Tuning t, int k, String code) {
        for (Voicing v : VoicingFinder.find(Chord.parse(chord), t, k)) if (v.code().equals(code)) return true;
        return false;
    }

    @Test public void openChordsComeFirstOnGuitar() {
        Tuning g = Tuning.GUITAR;
        assertEquals("x32010", first("C", g)); assertEquals("320003", first("G", g)); assertEquals("xx0232", first("D", g));
        assertEquals("x02220", first("A", g)); assertEquals("022100", first("E", g)); assertEquals("x02210", first("Am", g));
        assertEquals("022000", first("Em", g)); assertEquals("xx0231", first("Dm", g)); assertEquals("x32000", first("Cmaj7", g));
        assertEquals("x02020", first("A7", g)); assertEquals("020100", first("E7", g)); assertEquals("x21202", first("B7", g));
        assertEquals("x32310", first("C7", g)); assertEquals("320001", first("G7", g)); assertEquals("x02010", first("Am7", g));
    }

    @Test public void barreChordsForTheUsualSuspects() {
        Tuning g = Tuning.GUITAR;
        assertEquals("133211", first("F", g)); assertEquals("x24432", first("Bm", g)); assertEquals("244222", first("F#m", g));
        assertEquals("x13331", first("Bb", g)); assertEquals("133111", first("Fm", g)); assertEquals("355333", first("Gm", g));
        assertTrue(inTop("C#m", g, 3, "x46654"));
    }

    @Test public void slashChordsKeepBassLowest() {
        Tuning g = Tuning.GUITAR;
        assertEquals("200232", first("D/F#", g));
        assertEquals("x20003", first("G/B", g));
        for (Voicing v : VoicingFinder.find(Chord.parse("C/G"), g, 8)) assertEquals(7, Note.pc(v.midi(g)[0]));
    }

    @Test public void ukuleleClassics() {
        Tuning u = Tuning.UKULELE;
        assertEquals("0003", first("C", u)); assertEquals("2000", first("Am", u)); assertEquals("2010", first("F", u));
        assertEquals("0232", first("G", u)); assertEquals("2220", first("D", u)); assertEquals("0100", first("A7", u));
        assertEquals("0212", first("G7", u)); assertEquals("2100", first("A", u));
    }

    @Test public void powerChordsAreLowAndSmall() {
        Voicing v = VoicingFinder.find(Chord.parse("E5"), Tuning.GUITAR, 3).get(0);
        int sounding = 0;
        for (int f : v.frets) if (f >= 0) sounding++;
        assertTrue(v.code(), sounding <= 3);
        assertEquals(-1, v.frets[5]);
    }

    @Test public void everyVoicingContainsRequiredTonesAndIsPlayable() {
        String[] roots = {"C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B"};
        for (Tuning t : new Tuning[] {Tuning.GUITAR, Tuning.UKULELE, Tuning.DROP_D}) {
            for (String r : roots) {
                for (ChordType ct : ChordType.ALL) {
                    Chord c = new Chord(Note.parse(r), ct);
                    List<Voicing> vs = VoicingFinder.find(c, t, 8);
                    if (t != Tuning.UKULELE || ct.required().length <= 4) assertFalse(t.id + " " + c, vs.isEmpty());
                    for (Voicing v : vs) {
                        int mask = 0, fretted = 0, min = 99, max = 0, fingers = 0;
                        for (int s = 0; s < v.frets.length; s++) {
                            if (v.frets[s] < 0) continue;
                            mask |= 1 << Note.pc(t.open[s] + v.frets[s]);
                            if (v.frets[s] > 0) { fretted++; min = Math.min(min, v.frets[s]); max = Math.max(max, v.frets[s]); }
                            fingers = Math.max(fingers, v.fingers[s]);
                        }
                        assertEquals(c + " " + v, c.requiredMask(), mask & c.requiredMask());
                        assertEquals(c + " " + v, 0, mask & ~c.toneMask());
                        if (fretted > 0) assertTrue(c + " " + v, max - min <= VoicingFinder.MAX_SPAN);
                        assertTrue(c + " " + v, fingers <= 4);
                        if (t.bassMatters) assertEquals(c + " " + v, c.bassPc(), Note.pc(v.midi(t)[0]));
                    }
                }
            }
        }
    }

    @Test public void fingeringOfFamousShapes() {
        Voicing f = VoicingFinder.find(Chord.parse("F"), Tuning.GUITAR, 1).get(0);
        assertTrue(f.hasBarre());
        assertEquals(1, f.barreFret); assertEquals(0, f.barreFrom); assertEquals(5, f.barreTo);
        assertArrayEquals(new int[] {1, 3, 4, 2, 1, 1}, f.fingers);
        Voicing c = VoicingFinder.find(Chord.parse("C"), Tuning.GUITAR, 1).get(0);
        assertFalse(c.hasBarre());
        assertArrayEquals(new int[] {0, 3, 2, 0, 1, 0}, c.fingers);
        Voicing g = VoicingFinder.find(Chord.parse("G"), Tuning.GUITAR, 1).get(0);
        assertArrayEquals(new int[] {2, 1, 0, 0, 0, 3}, g.fingers);
    }

    @Test public void difficultyLabels() {
        assertEquals(1, VoicingFinder.easiest(Chord.parse("Em"), Tuning.GUITAR).difficultyLevel());
        assertEquals(2, VoicingFinder.easiest(Chord.parse("F"), Tuning.GUITAR).difficultyLevel());
        assertTrue(VoicingFinder.easiest(Chord.parse("Cdim"), Tuning.GUITAR).difficultyLevel() >= 2);
    }

    @Test public void resultsAreDistinctAndSorted() {
        List<Voicing> vs = VoicingFinder.find(Chord.parse("G"), Tuning.GUITAR, 8);
        assertEquals(8, vs.size());
        for (int i = 1; i < vs.size(); i++) {
            assertTrue(vs.get(i - 1).score <= vs.get(i).score);
            for (int j = 0; j < i; j++) assertNotEquals(vs.get(i).code(), vs.get(j).code());
        }
    }
}
