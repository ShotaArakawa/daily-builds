package com.shotaarakawa.mimicopi.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RecentsTest {
    @Test public void touchMovesToFront() {
        Recents r = new Recents();
        r.touch(new Recents.Item("content://a", "A", 100_000));
        r.touch(new Recents.Item("content://b", "B", 200_000));
        r.touch(new Recents.Item("content://a", "A", 0));
        assertEquals(2, r.size());
        assertEquals("content://a", r.items().get(0).uri);
        assertEquals(100_000, r.items().get(0).durationMs); // 長さを引き継ぐ
    }

    @Test public void capped() {
        Recents r = new Recents();
        for (int i = 0; i < Recents.MAX + 10; i++) r.touch(new Recents.Item("u" + i, "t" + i, i));
        assertEquals(Recents.MAX, r.size());
        assertEquals("u" + (Recents.MAX + 9), r.items().get(0).uri);
    }

    @Test public void roundTripWithTabsAndPercent() {
        Recents r = new Recents();
        r.touch(new Recents.Item("content://x/%E3%81%82", "曲\tタブ, 100%", 1234));
        r.touch(new Recents.Item("content://y", "", 0));
        Recents d = Recents.decode(r.encode() + "broken line\n\t\n");
        assertEquals(2, d.size());
        assertEquals("(名前なし)", d.items().get(0).title);
        assertEquals("content://x/%E3%81%82", d.items().get(1).uri);
        assertEquals("曲\tタブ, 100%", d.items().get(1).title);
        assertEquals(1234, d.items().get(1).durationMs);
        r.remove("content://y");
        assertEquals(1, r.size());
    }

    @Test public void titles() {
        assertEquals("01 夜に駆ける", Recents.titleFromFileName("01 夜に駆ける.mp3"));
        assertEquals("song", Recents.titleFromFileName("/sdcard/Music/song.flac"));
        assertEquals("v1.2 demo", Recents.titleFromFileName("v1.2 demo"));
        assertEquals(".nomedia", Recents.titleFromFileName(".nomedia"));
    }
}
