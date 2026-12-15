package com.shotaarakawa.stagesheet.core;

import static org.junit.Assert.*;

import java.util.List;

import org.junit.Test;

public class SheetLayoutTest {
    /** 半角 1、全角 2 の固定幅 */
    static final SheetLayout.Measurer M = new SheetLayout.Measurer() {
        @Override public float chord(String s) { return s.length(); }
        @Override public float lyric(String s) { return TextWidth.of(s); }
    };

    @Test public void chordsSitAboveTheirSyllables() {
        Song s = ChordPro.parse("[C]夕焼けの[G]帰り道");
        List<SheetLayout.Row> rows = SheetLayout.layout(s, null, M, 100, 1);
        assertEquals(1, rows.size());
        SheetLayout.Row r = rows.get(0);
        assertEquals(0f, r.chords.get(0).x, 0);
        assertEquals(8f, r.chords.get(1).x, 0);
        assertEquals(8f, r.lyrics.get(1).x, 0);
    }

    @Test public void longChordPushesLyricsApart() {
        Song s = ChordPro.parse("[Cmaj7]あ[G]い");
        SheetLayout.Row r = SheetLayout.layout(s, null, M, 100, 1).get(0);
        // Cmaj7(5)+隙間(1) = 6 > 「あ」(2) なので次は 6 から
        assertEquals(6f, r.chords.get(1).x, 0);
        assertEquals(6f, r.lyrics.get(1).x, 0);
    }

    @Test public void wrapsAtSegmentBoundary() {
        Song s = ChordPro.parse("[C]ああああ[G]いいいい[Am]うううう");
        List<SheetLayout.Row> rows = SheetLayout.layout(s, null, M, 18, 1);
        assertEquals(2, rows.size());
        assertEquals("Am", rows.get(1).chords.get(0).text);
        assertEquals(0f, rows.get(1).chords.get(0).x, 0);
        for (SheetLayout.Row r : rows) assertTrue(r.right(M) <= 18);
    }

    @Test public void veryLongLyricIsSplitByCharacter() {
        Song s = ChordPro.parse("[C]あいうえおかきくけこさしすせそ");
        List<SheetLayout.Row> rows = SheetLayout.layout(s, null, M, 10, 1);
        assertEquals(3, rows.size());
        assertEquals("あいうえお", rows.get(0).lyrics.get(0).text);
        assertEquals("C", rows.get(0).chords.get(0).text);
        assertFalse(rows.get(1).hasChords());
        StringBuilder all = new StringBuilder();
        for (SheetLayout.Row r : rows) for (SheetLayout.Run run : r.lyrics) all.append(run.text);
        assertEquals("あいうえおかきくけこさしすせそ", all.toString());
    }

    @Test public void appliesDisplayTransposition() {
        Song s = ChordPro.parse("{key: C}\n[C]a[G]b");
        SheetLayout.Row r = SheetLayout.layout(s, new Display(s, 2, 0), M, 100, 1).get(0);
        assertEquals("D", r.chords.get(0).text);
        assertEquals("A", r.chords.get(1).text);
    }

    @Test public void sectionsCommentsAndBlanks() {
        Song s = ChordPro.parse("【サビ】\n\n{c: とても長いコメントなので折り返す}\n[C]a");
        List<SheetLayout.Row> rows = SheetLayout.layout(s, null, M, 12, 1);
        assertEquals(Song.Kind.SECTION, rows.get(0).kind);
        assertEquals(Song.Kind.BLANK, rows.get(1).kind);
        assertEquals(Song.Kind.COMMENT, rows.get(2).kind);
        assertEquals(Song.Kind.COMMENT, rows.get(3).kind);
        assertEquals(Song.Kind.LYRIC, rows.get(rows.size() - 1).kind);
    }

    @Test public void surrogatePairsAreNotSplit() {
        Song s = ChordPro.parse("𠮷𠮷𠮷𠮷");
        List<SheetLayout.Row> rows = SheetLayout.layout(s, null, M, 4, 1);
        for (SheetLayout.Row r : rows) for (SheetLayout.Run run : r.lyrics) assertEquals("𠮷𠮷", run.text);
    }
}
