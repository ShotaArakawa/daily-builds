package com.shotaarakawa.mimicopi.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SongStateTest {
    @Test public void roundTrip() {
        SongState s = new SongState();
        s.speed = 0.75f;
        s.semitones = -2;
        s.cents = 15;
        s.loop = new Loop(12_300, 45_600, true);
        s.position = 30_000;
        s.originalKey = "E♭";
        s.originalBpm = 128.5f;
        s.addBookmark(new Bookmark("サビ, 1回目 = 100%", 60_000, 80_000));
        s.addBookmark(new Bookmark("イントロ\n改行", 0, 8_000));
        s.addBookmark(new Bookmark("ここ", 33_000, Loop.UNSET));

        SongState d = SongState.decode(s.encode());
        assertEquals(0.75f, d.speed, 1e-6);
        assertEquals(-2, d.semitones);
        assertEquals(15, d.cents);
        assertEquals(s.loop, d.loop);
        assertEquals(30_000, d.position);
        assertEquals("E♭", d.originalKey);
        assertEquals(128.5f, d.originalBpm, 1e-3);
        assertEquals(3, d.bookmarks().size());
        assertEquals("イントロ\n改行", d.bookmarks().get(0).name);
        assertEquals("ここ", d.bookmarks().get(1).name);
        assertFalse(d.bookmarks().get(1).isRange());
        assertEquals("サビ, 1回目 = 100%", d.bookmarks().get(2).name);
        assertEquals(s.encode(), d.encode());
    }

    @Test public void decodeIsForgiving() {
        SongState d = SongState.decode("speed=abc\nsemi=40\nbm=1,2\nbm=x,y,z\ngarbage\na=100\nb=150\nloop=1\n");
        assertEquals(1f, d.speed, 1e-6);
        assertEquals(12, d.semitones);
        assertEquals(0, d.bookmarks().size());
        // 短すぎるループは B を捨てる
        assertFalse(d.loop.enabled);
        assertTrue(d.loop.hasA());
        assertFalse(d.loop.hasB());
        assertEquals(1f, SongState.decode(null).speed, 1e-6);
    }

    @Test public void bookmarksSortedAndLookup() {
        SongState s = new SongState();
        s.addBookmark(new Bookmark("サビ", 60_000, 80_000));
        s.addBookmark(new Bookmark("Aメロ", 10_000, 30_000));
        s.addBookmark(new Bookmark("Bメロ", 30_000, 60_000));
        assertEquals("Aメロ", s.bookmarks().get(0).name);
        assertEquals(1, s.bookmarkAt(30_000));
        assertEquals(2, s.bookmarkAt(79_999));
        assertEquals(-1, s.bookmarkAt(85_000));
        s.replaceBookmark(0, new Bookmark("Aメロ2", 90_000, 95_000));
        assertEquals("Aメロ2", s.bookmarks().get(2).name);
        s.removeBookmark(0);
        s.removeBookmark(99);
        assertEquals(2, s.bookmarks().size());
    }

    @Test public void escapeRoundTrip() {
        String raw = "100% , = \r\n %41";
        assertEquals(raw, SongState.unescape(SongState.escape(raw)));
        assertEquals("50%", SongState.unescape("50%")); // 末尾の % はそのまま
    }
}
