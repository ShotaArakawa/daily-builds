package com.shotaarakawa.stagesheet.core;

import static org.junit.Assert.*;

import org.junit.Test;

public class ChordProTest {
    @Test public void readsDirectivesAndInlineChords() {
        Song s = ChordPro.parse("{title: 朝の歌}\n{artist: 誰か}\n{key: G}\n{tempo: 120}\n{capo: 2}\n{duration: 3:45}\n[G]窓を[D]あけて\n");
        assertEquals("朝の歌", s.title);
        assertEquals("誰か", s.artist);
        assertEquals("G", s.key);
        assertEquals(120, s.tempo);
        assertEquals(2, s.capo);
        assertEquals(225, s.durationSec);
        assertEquals(1, s.lines.size());
        Song.Line l = s.lines.get(0);
        assertEquals(Song.Kind.LYRIC, l.kind);
        assertEquals(2, l.segments.size());
        assertEquals("G", l.segments.get(0).chord);
        assertEquals("窓を", l.segments.get(0).text);
        assertEquals("D", l.segments.get(1).chord);
        assertEquals("窓をあけて", l.lyric());
    }

    @Test public void textBeforeFirstChordAndChordOnlyLines() {
        Song s = ChordPro.parse("ああ[C]いい\n[Am] [F] [G]\n");
        assertNull(s.lines.get(0).segments.get(0).chord);
        assertEquals("ああ", s.lines.get(0).segments.get(0).text);
        assertEquals(3, s.lines.get(1).segments.size());
        assertTrue(s.lines.get(1).hasChords());
    }

    @Test public void chorusSectionsAndComments() {
        Song s = ChordPro.parse("{soc}\n[C]サビの歌詞\n{eoc}\n{c: 間奏}\n【Aメロ】\n[Bメロ]\nサビ\nChorus 2:\n{sob}\n{chorus}\n");
        assertEquals(Song.Kind.SECTION, s.lines.get(0).kind);
        assertEquals("サビ", s.lines.get(0).text);
        assertTrue(s.lines.get(1).chorus);
        assertEquals(Song.Kind.COMMENT, s.lines.get(2).kind);
        assertFalse(s.lines.get(2).chorus);
        assertEquals("Aメロ", s.lines.get(3).text);
        assertEquals("Bメロ", s.lines.get(4).text);
        assertEquals(Song.Kind.SECTION, s.lines.get(5).kind);
        assertEquals("Chorus 2", s.lines.get(6).text);
        assertEquals("ブリッジ", s.lines.get(7).text);
        assertEquals("サビくり返し", s.lines.get(8).text);
    }

    @Test public void collapsesBlankLinesAndIgnoresUnknownAndHashComments() {
        Song s = ChordPro.parse("\n\n[C]a\n\n\n\n# メモ\n{x_unknown: 1}\n[G]b\n\n\n");
        assertEquals(3, s.lines.size());
        assertEquals(Song.Kind.BLANK, s.lines.get(1).kind);
    }

    @Test public void fullWidthBracketsCrLfAndUnclosedBracket() {
        Song s = ChordPro.parse("｛title：全角｝\r\n［Ｃ］うた［Ａｍ］です\r\n[C 閉じてない\r\n");
        assertEquals("全角", s.title);
        assertEquals("C", s.lines.get(0).segments.get(0).chord);
        assertEquals("Am", s.lines.get(0).segments.get(1).chord);
        assertEquals("[C 閉じてない", s.lines.get(1).lyric());
    }

    @Test public void tempoWithSymbolsAndTabBlock() {
        Song s = ChordPro.parse("{tempo: ♩=96}\n{sot}\ne|---0---|\n{eot}\n");
        assertEquals(96, s.tempo);
        assertEquals(Song.Kind.COMMENT, s.lines.get(0).kind);
        assertEquals("e|---0---|", s.lines.get(0).text);
    }

    @Test public void estimatesKeyFromFirstChord() {
        assertEquals("Em", ChordPro.parse("[Em7]a [C]b").effectiveKey());
        assertEquals("Bb", ChordPro.parse("[Bb]a").effectiveKey());
        assertEquals("", ChordPro.parse("歌詞だけ").effectiveKey());
    }

    @Test public void samplesParse() {
        Song a = ChordPro.parse(Samples.CHORDPRO);
        assertEquals("G", a.key);
        assertTrue(a.lyricLineCount() >= 8);
        Song b = ChordPro.parse(Samples.PLAIN);
        assertEquals("C", b.lines.get(3).segments.get(0).chord);
    }

    @Test public void dropsTitleLineOnlyWhenItMatches() {
        Song s = ChordPro.parse(Samples.PLAIN);
        assertTrue(s.dropTitleLine("見本の曲(コード行+歌詞行)"));
        assertEquals(Song.Kind.SECTION, s.lines.get(0).kind);
        Song t = ChordPro.parse("[C]曲名\n歌詞");
        assertFalse(t.dropTitleLine("曲名"));
        assertFalse(ChordPro.parse("歌い出し\n次の行").dropTitleLine("別の曲名"));
    }
}
