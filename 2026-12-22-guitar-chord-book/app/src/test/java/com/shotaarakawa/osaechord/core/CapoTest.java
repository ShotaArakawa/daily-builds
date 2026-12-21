package com.shotaarakawa.osaechord.core;

import static org.junit.Assert.*;

import java.util.List;
import org.junit.Test;

public class CapoTest {
    @Test public void shapesMoveDown() {
        assertEquals("G", Capo.shapeFor(Chord.parse("A"), 2).name());
        assertEquals("Em", Capo.shapeFor(Chord.parse("F#m"), 2).name());
        assertEquals("A", Capo.soundingFor(Chord.parse("G"), 2).name());
        assertEquals("Ab", Capo.shapeFor(Chord.parse("Ab"), 0).name());
    }

    @Test public void keyOfAbSuggestsCapo1Or4() {
        // Ab Fm Db Eb は押さえにくい → カポ 1(G Em C D)か 4(E C#m A B)
        List<Chord> song = Chord.parseList("Ab Fm Db Eb", null);
        List<Capo.Option> o = Capo.options(song, Tuning.GUITAR, Capo.MAX_CAPO);
        assertEquals(Capo.MAX_CAPO + 1, o.size());
        int best = Capo.best(o);
        assertEquals(1, best);
        assertEquals("G", o.get(1).shapes.get(0).name());
        assertEquals(0, o.get(1).barreCount());
        assertTrue(o.get(0).cost > o.get(1).cost);
    }

    @Test public void songAlreadyEasyStaysAtZero() {
        List<Chord> song = Chord.parseList("G D Em C", null);
        assertEquals(0, Capo.best(Capo.options(song, Tuning.GUITAR, 7)));
    }

    @Test public void keyOfBbSuggestsCapo1() {
        List<Chord> song = Chord.parseList("Bb F Gm Eb", null);
        List<Capo.Option> o = Capo.options(song, Tuning.GUITAR, 7);
        int best = Capo.best(o);
        assertTrue("best=" + best, best == 1 || best == 3);
        assertNotNull(o.get(0).hardest);
    }

    @Test public void duplicatesCountedOnce() {
        List<Capo.Option> a = Capo.options(Chord.parseList("C G", null), Tuning.GUITAR, 0);
        List<Capo.Option> b = Capo.options(Chord.parseList("C G C G C G", null), Tuning.GUITAR, 0);
        assertEquals(a.get(0).cost, b.get(0).cost, 1e-9);
        assertEquals(6, b.get(0).shapes.size());
    }
}
