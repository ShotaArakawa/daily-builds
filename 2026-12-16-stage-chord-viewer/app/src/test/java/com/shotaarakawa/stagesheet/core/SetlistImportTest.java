package com.shotaarakawa.stagesheet.core;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class SetlistImportTest {
    @Test public void readsSetoriShareText() {
        String text = "ワンマンライブ\n2026/12/20 下北沢\nザ・バンド\n\n1. 朝の歌 (カポ2)\n2. ブルー\n  MC:あいさつ\n-- ENCORE --\n3. 夜明け\n";
        assertEquals(Arrays.asList("朝の歌", "ブルー", "夜明け"), SetlistImport.titles(text));
    }

    @Test public void readsYoutubeChaptersAndMStyle() {
        assertEquals(Arrays.asList("朝の歌", "ブルー"), SetlistImport.titles("0:00 オープニング\n0:45 1. 朝の歌\n4:10 2. ブルー"));
        assertEquals(Arrays.asList("朝の歌", "ブルー", "夜明け"), SetlistImport.titles("M1 朝の歌\nM2.ブルー\nEN1 夜明け\nMC"));
        assertEquals(Arrays.asList("1999", "ブルー"), SetlistImport.titles("1999\n・ブルー 3:20\n"));
    }

    @Test public void matchesIgnoringWidthCaseAndSymbols() {
        List<SetlistImport.Entry> songs = Arrays.asList(
                new SetlistImport.Entry(1, "朝の歌"), new SetlistImport.Entry(2, "Blue Sky!"),
                new SetlistImport.Entry(3, "花火"), new SetlistImport.Entry(4, "花束"), new SetlistImport.Entry(5, "夜明けのうた"));
        SetlistImport.Result r = SetlistImport.match(Arrays.asList("朝の歌", "ＢＬＵＥ ＳＫＹ", "花", "夜明け", "知らない曲", "朝の歌"), songs);
        assertEquals(Arrays.asList(1L, 2L, 5L, 1L), r.ids);
        assertEquals(Arrays.asList("花", "知らない曲"), r.missing);
    }
}
