package com.shotaarakawa.voxrange.core;

import static org.junit.Assert.*;

import java.util.List;

import org.junit.Test;

public class KeySuggesterTest {
    static int n(String s) { return Notes.parse(s); }

    @Test public void comfortableSongKeepsOriginalKey() {
        KeySuggester.Option o = KeySuggester.best(n("mid1A"), n("hiC"), n("mid1C#"), n("mid2A"));
        assertEquals(0, o.keyShift);
        assertEquals(0, o.octave);
        assertEquals(KeySuggester.Fit.COMFORTABLE, o.fit());
    }

    @Test public void tooHighSongIsLowered() {
        // 男性(mid1A〜mid2G)が hiB まで出る曲 → 下げる
        KeySuggester.Option o = KeySuggester.best(n("mid1A"), n("mid2G"), n("mid1E"), n("hiB"));
        assertTrue(o.keyShift < 0);
        assertEquals(0, o.octave);
        assertEquals(0, o.overflow());
        assertTrue(o.roomHigh >= 0);
    }

    @Test public void maleSingingFemaleSongDropsAnOctave() {
        // 男性 mid1C〜mid2G、女性曲 mid2E〜hiF → 原曲オクターブでは -7 でも届かないので 1オクターブ下
        KeySuggester.Option o = KeySuggester.best(n("mid1C"), n("mid2G"), n("mid2E"), n("hiF"));
        assertEquals(-1, o.octave);
        assertEquals(KeySuggester.Fit.COMFORTABLE, o.fit());
        assertTrue(Math.abs(o.keyShift) <= KeySuggester.MAX_SHIFT);
    }

    @Test public void tooWideSongOverflowsEvenly() {
        // 1オクターブしか出ない人に 2オクターブの曲 → はみ出しは避けられないが上下に分ける
        KeySuggester.Option o = KeySuggester.best(60, 72, 50, 74);
        assertEquals(KeySuggester.Fit.OUT, o.fit());
        assertEquals(12, o.overflow());
        assertTrue(Math.abs(o.roomLow - o.roomHigh) <= 1);
    }

    @Test public void prefersSmallerShiftThenLowering() {
        // ちょうど余裕 2 を取れる移調が複数ある場合は小さい方
        KeySuggester.Option o = KeySuggester.best(48, 72, 48, 64);
        assertEquals(KeySuggester.Fit.COMFORTABLE, o.fit());
        assertEquals(2, o.keyShift);
        KeySuggester.Option down = KeySuggester.best(48, 60, 49, 59);
        assertEquals(KeySuggester.Fit.TIGHT, down.fit());
        assertEquals(0, down.keyShift);
    }

    @Test public void tableHasFifteenKeysWithFits() {
        List<KeySuggester.Option> t = KeySuggester.table(n("mid1A"), n("mid2G"), n("mid1E"), n("hiB"), 0);
        assertEquals(15, t.size());
        assertEquals(-7, t.get(0).keyShift);
        assertEquals(7, t.get(14).keyShift);
        assertEquals(KeySuggester.Fit.OUT, t.get(7).fit());    // 原曲キーは高すぎる
        assertEquals(KeySuggester.Fit.OUT, t.get(14).fit());
    }

    @Test(expected = IllegalArgumentException.class)
    public void invertedRangeRejected() {
        KeySuggester.best(70, 60, 50, 60);
    }
}
