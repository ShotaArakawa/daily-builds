package com.shotaarakawa.stagesheet.core;

import static org.junit.Assert.*;

import java.util.Arrays;

import org.junit.Test;

public class DisplayTest {
    @Test public void transposeAndCapoShapes() {
        Song s = ChordPro.parse("{key: G}\n[G]a[D/F#]b");
        Display d = new Display(s, 2, 0);
        assertEquals("A", d.soundingKey());
        assertEquals("A", d.chord("G"));
        assertEquals("E/G#", d.chord("D/F#"));
        // 鳴るのは A のまま、カポ2なら G のフォーム
        Display c = new Display(s, 2, 2);
        assertEquals("A", c.soundingKey());
        assertEquals("G", c.shapeKey());
        assertEquals("G", c.chord("G"));
    }

    @Test public void writtenCapoIsRespected() {
        // カポ3で C のフォーム = 鳴るのは Eb
        Song s = ChordPro.parse("{key: C}\n{capo: 3}\n[C]a");
        assertEquals("Eb", new Display(s, 0, 3).soundingKey());
        assertEquals("C", new Display(s, 0, 3).chord("C"));
        // カポを外すと実音のコードで表示
        assertEquals("Eb", new Display(s, 0, 0).chord("C"));
    }

    @Test public void flatSpellingFollowsTargetKey() {
        Song s = ChordPro.parse("{key: C}\n[C]a[A#dim]b");
        assertEquals("Bb", new Display(s, -2, 0).chord("C"));
        assertEquals("F", new Display(s, 5, 0).chord("C"));
        assertEquals("Ebdim", new Display(s, 5, 0).chord("A#dim"));
    }

    @Test public void keepsFlatsWhenKeyUnknown() {
        Song s = ChordPro.parse("[N.C.]a[Bb]b[Eb]c");
        assertEquals("Bb", s.effectiveKey());
        Song noKey = ChordPro.parse("歌詞だけ");
        assertEquals("", new Display(noKey, 1, 0).soundingKey());
    }

    @Test public void capoOptions() {
        assertEquals(Arrays.asList(1, 3), Display.capoOptions("Eb", 3).subList(0, 2));
        assertEquals(Arrays.asList(0, 2, 4), Display.capoOptions("E", 3));
        assertEquals(Arrays.asList(0, 5, 7), Display.capoOptions("Am", 3));
        assertTrue(Display.capoOptions("", 3).isEmpty());
    }

    @Test public void summaryLine() {
        Song s = ChordPro.parse("{key: G}\n{tempo: 120}\n{duration: 3:05}\n[G]a");
        assertEquals("キー A(原曲+2)・カポ2: Gのフォーム・♩=120・3:05", new Display(s, 2, 2).summary());
        assertEquals("キー G・♩=120・3:05", new Display(s, 0, 0).summary());
    }
}
