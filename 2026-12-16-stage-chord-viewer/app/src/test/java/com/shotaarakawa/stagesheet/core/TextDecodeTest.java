package com.shotaarakawa.stagesheet.core;

import static org.junit.Assert.*;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

public class TextDecodeTest {
    @Test public void utf8WithAndWithoutBom() {
        byte[] u = "[C]歌詞".getBytes(StandardCharsets.UTF_8);
        assertEquals("[C]歌詞", TextDecode.decode(u));
        byte[] bom = new byte[u.length + 3];
        bom[0] = (byte) 0xEF; bom[1] = (byte) 0xBB; bom[2] = (byte) 0xBF;
        System.arraycopy(u, 0, bom, 3, u.length);
        assertEquals("[C]歌詞", TextDecode.decode(bom));
    }

    @Test public void shiftJisFromWindowsNotepad() {
        byte[] sjis = "{title: 朝の歌}\n[G]窓をあけたら".getBytes(Charset.forName("windows-31j"));
        assertEquals("{title: 朝の歌}\n[G]窓をあけたら", TextDecode.decode(sjis));
    }

    @Test public void utf16Bom() {
        byte[] le = "﻿あ".getBytes(StandardCharsets.UTF_16LE);
        assertEquals("あ", TextDecode.decode(le));
        assertEquals("", TextDecode.decode(new byte[0]));
    }

    @Test public void titleFromFileName() {
        assertEquals("朝の歌", TextDecode.titleFromFileName("朝の歌.cho"));
        assertEquals("my song", TextDecode.titleFromFileName("/x/y/my_song.chordpro"));
        assertEquals(".hidden", TextDecode.titleFromFileName(".hidden"));
    }
}
