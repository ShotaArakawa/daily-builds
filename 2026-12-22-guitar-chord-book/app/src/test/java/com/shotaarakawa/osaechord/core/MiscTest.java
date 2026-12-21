package com.shotaarakawa.osaechord.core;

import static org.junit.Assert.*;

import java.util.List;
import org.junit.Test;

public class MiscTest {
    @Test public void voicingCodeRoundTrip() {
        assertArrayEquals(new int[] {-1, 3, 2, 0, 1, 0}, Voicing.parseCode("x32010", 6));
        assertArrayEquals(new int[] {-1, 10, 12, 12, 12, 10}, Voicing.parseCode("x-10-12-12-12-10", 6));
        assertNull(Voicing.parseCode("x3201", 6));
        assertNull(Voicing.parseCode("x3201a", 6));
        Voicing v = VoicingFinder.find(Chord.parse("D"), Tuning.GUITAR, 8).get(1);
        assertArrayEquals(v.frets, Voicing.parseCode(v.code(), 6));
    }

    @Test public void favorites() {
        Favorites f = new Favorites();
        Favorites.Item a = new Favorites.Item("guitar", "C", "x32010");
        Favorites.Item b = new Favorites.Item("ukulele", "C", "0003");
        assertTrue(f.add(a, 1));
        assertFalse(f.add(b, 1));
        assertTrue(f.add(b, 0));
        assertEquals(2, f.size());
        assertEquals("ukulele", f.items().get(0).tuningId);
        Favorites g = Favorites.decode(f.encode() + "\nbroken|line\n");
        assertEquals(2, g.size());
        assertFalse(g.toggle(a, 0));
        assertEquals(1, g.size());
    }

    @Test public void degrees() {
        Chord c7 = Chord.parse("C7");
        assertEquals("R", Degree.label(c7, 0)); assertEquals("3", Degree.label(c7, 4)); assertEquals("b7", Degree.label(c7, 10));
        assertEquals("m3", Degree.label(Chord.parse("Am"), 0));
        assertEquals("B", Degree.label(Chord.parse("C/D"), 2));
    }

    @Test public void diagramBarreAndLabels() {
        Chord f = Chord.parse("F");
        Voicing v = VoicingFinder.easiest(f, Tuning.GUITAR);
        List<DiagramLayout.Prim> p = DiagramLayout.build(v, Tuning.GUITAR, f, DiagramLayout.Label.FINGER, 200, 240);
        int bars = 0, nut = 0, texts = 0;
        for (DiagramLayout.Prim x : p) {
            if (x.kind == DiagramLayout.Kind.BAR) bars++;
            if (x.role == DiagramLayout.Role.NUT) nut++;
            if (x.kind == DiagramLayout.Kind.TEXT) texts++;
            assertTrue(x.x1 >= 0 && x.x1 <= 200 && x.y1 >= 0 && x.y1 <= 240);
        }
        assertEquals(1, bars);
        assertEquals(1, nut);
        assertEquals(4, texts); // 1(セーハ)+2+3+4
    }

    @Test public void diagramHighPositionShowsFretNumber() {
        Voicing v = new Voicing(new int[] {-1, 7, 9, 9, 9, 7}, new int[] {0, 1, 2, 3, 4, 1}, 7, 1, 5, 0);
        assertEquals(7, v.baseFret());
        boolean fr = false, nut = false;
        for (DiagramLayout.Prim x : DiagramLayout.build(v, Tuning.GUITAR, Chord.parse("E"), DiagramLayout.Label.NOTE, 200, 240)) {
            if ("7fr".equals(x.text)) fr = true;
            if (x.role == DiagramLayout.Role.NUT) nut = true;
        }
        assertTrue(fr);
        assertFalse(nut);
    }

    @Test public void fingerOnlyForUserShapes() {
        Voicing v = VoicingFinder.fingerOnly(new int[] {1, 3, 3, 2, 1, 1});
        assertNotNull(v);
        assertTrue(v.hasBarre());
        assertNull(VoicingFinder.fingerOnly(new int[] {1, 2, 3, 4, 5, 6}));
    }

    @Test public void plan() {
        assertTrue(Plan.canUse(Tuning.GUITAR, false));
        assertFalse(Plan.canUse(Tuning.DROP_D, false));
        assertEquals(Plan.FREE_FAVORITES, Plan.favoriteLimit(false));
        assertEquals(0, Plan.favoriteLimit(true));
    }
}
