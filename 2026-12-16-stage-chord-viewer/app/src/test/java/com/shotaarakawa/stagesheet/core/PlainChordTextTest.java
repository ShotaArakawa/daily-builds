package com.shotaarakawa.stagesheet.core;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class PlainChordTextTest {
    @Test public void detectsChordLines() {
        assertTrue(PlainChordText.isChordLine("C   G   Am  F"));
        assertTrue(PlainChordText.isChordLine("| C | G | N.C. |"));
        assertTrue(PlainChordText.isChordLine("Ｃ　　Ｇ"));
        assertFalse(PlainChordText.isChordLine("Am I dreaming"));
        assertFalse(PlainChordText.isChordLine("夕焼けの帰り道"));
        assertFalse(PlainChordText.isChordLine("[C]a"));
        assertFalse(PlainChordText.isChordLine("   "));
        assertFalse(PlainChordText.isChordLine("| |"));
    }

    @Test public void mergesUsingFullWidthColumns() {
        // 全角1文字 = 2桁。G は 8 桁目 = 「の」の次の文字(5文字目)
        List<String> out = PlainChordText.convert(Arrays.asList("C       G", "夕焼けの帰り道"));
        assertEquals(Arrays.asList("[C]夕焼けの[G]帰り道"), out);
    }

    @Test public void mergesAsciiLyrics() {
        List<String> out = PlainChordText.convert(Arrays.asList("C    G", "Hello world"));
        assertEquals("[C]Hello[G] world", out.get(0));
    }

    @Test public void chordPastEndOfLyricIsPadded() {
        List<String> out = PlainChordText.convert(Arrays.asList("C        G", "ラララ"));
        assertEquals("[C]ラララ   [G]", out.get(0));
    }

    @Test public void chordInMiddleOfWideCharGoesBeforeIt() {
        List<String> out = PlainChordText.convert(Arrays.asList(" C", "あい"));
        assertEquals("[C]あい", out.get(0));
    }

    @Test public void chordLineWithoutLyricBecomesChordOnly() {
        List<String> out = PlainChordText.convert(Arrays.asList("C  G", "", "Am F", "【サビ】"));
        assertEquals("[C] [G]", out.get(0));
        assertEquals("", out.get(1));
        assertEquals("[Am] [F]", out.get(2));
        assertEquals("【サビ】", out.get(3));
    }

    @Test public void twoChordLinesInARow() {
        List<String> out = PlainChordText.convert(Arrays.asList("C G", "Am F", "歌"));
        assertEquals("[C] [G]", out.get(0));
        assertEquals("[Am]歌[F]", out.get(1).substring(0, 5) + out.get(1).substring(out.get(1).length() - 3));
    }

    @Test public void parsedSongPlacesChordsAboveRightCharacters() {
        Song s = ChordPro.parse("C       G\n夕焼けの帰り道\n");
        Song.Line l = s.lines.get(0);
        assertEquals("夕焼けの", l.segments.get(0).text);
        assertEquals("G", l.segments.get(1).chord);
        assertEquals("帰り道", l.segments.get(1).text);
    }
}
