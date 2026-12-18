package com.shotaarakawa.mimicopi.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class BookmarkTest {
    @Test public void rangeAndPoint() {
        Bookmark b = new Bookmark("サビ", 62_300, 84_800);
        assertTrue(b.isRange());
        assertEquals("サビ  1:02.3〜1:24.8", b.label());
        assertEquals(new Loop(62_300, 84_800, true), b.toLoop());
        Bookmark p = new Bookmark("  ", 5_000, 5_100);
        assertFalse(p.isRange());
        assertEquals("区間", p.name);
        assertEquals(Loop.NONE, p.toLoop());
    }

    @Test public void suggestions() {
        assertEquals("イントロ", Bookmark.suggestName(0));
        assertEquals("サビ", Bookmark.suggestName(3));
        assertEquals("区間 10", Bookmark.suggestName(9));
    }

    @Test public void freeLimit() {
        assertTrue(Plan.canAddBookmark(false, 2));
        assertFalse(Plan.canAddBookmark(false, Plan.FREE_BOOKMARKS_PER_SONG));
        assertTrue(Plan.canAddBookmark(true, 100));
        assertFalse(Plan.canFineTune(false));
    }
}
