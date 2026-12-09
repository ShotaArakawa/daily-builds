package com.shotaarakawa.voxrange.core;

import static org.junit.Assert.*;

import org.junit.Test;

public class NotesTest {
    @Test public void a4Is440() {
        assertEquals(69.0, Notes.hzToMidi(440), 1e-9);
        assertEquals(440.0, Notes.midiToHz(69), 1e-9);
        assertEquals(261.6256, Notes.midiToHz(60), 1e-3);
        assertTrue(Double.isNaN(Notes.hzToMidi(0)));
    }

    @Test public void scientificNames() {
        assertEquals("C4", Notes.scientific(60));
        assertEquals("A4", Notes.scientific(69));
        assertEquals("F#3", Notes.scientific(54));
        assertEquals("C-1", Notes.scientific(0));
    }

    @Test public void karaokeNamesSwitchTierAtA() {
        assertEquals("mid2C", Notes.karaoke(60));   // 中央ド
        assertEquals("mid2G", Notes.karaoke(67));   // 男性の高音の壁 G4
        assertEquals("mid2G#", Notes.karaoke(68));
        assertEquals("hiA", Notes.karaoke(69));     // 440Hz
        assertEquals("hiC", Notes.karaoke(72));     // C5
        assertEquals("mid1A", Notes.karaoke(45));   // A2
        assertEquals("lowA", Notes.karaoke(33));
        assertEquals("lowlowA", Notes.karaoke(21));
        assertEquals("hihiA", Notes.karaoke(81));
        assertEquals("G#0", Notes.karaoke(20));      // 表記の範囲外は国際式
    }

    @Test public void parseRoundTripsAllNotes() {
        for (int m = 21; m < 105; m++) {
            assertEquals(Notes.karaoke(m), m, Notes.parse(Notes.karaoke(m)));
            assertEquals(Notes.scientific(m), m, Notes.parse(Notes.scientific(m)));
        }
    }

    @Test public void parseIsLenient() {
        assertEquals(72, Notes.parse(" HIC "));
        assertEquals(72, Notes.parse("ｈｉＣ"));          // 全角
        assertEquals(70, Notes.parse("hiA♯"));
        assertEquals(70, Notes.parse("Bb4"));
        assertEquals(84, Notes.parse("hihic"));         // hi より hihi を優先
        assertEquals(-1, Notes.parse("hiH"));
        assertEquals(-1, Notes.parse(""));
        assertEquals(-1, Notes.parse("C"));
        assertEquals(-1, Notes.parse(null));
    }

    @Test public void spanAndCents() {
        assertArrayEquals(new int[]{2, 3}, Notes.span(45, 72));
        assertArrayEquals(new int[]{0, 0}, Notes.span(60, 50));
        assertEquals(25.0, Notes.centsOff(69.25), 1e-9);
        assertEquals(-40.0, Notes.centsOff(68.6), 1e-9);
    }
}
