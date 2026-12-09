package com.shotaarakawa.voxrange.core;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public class GuideAndShareTest {
    @Test public void voiceGuideTypicalRanges() {
        assertEquals(VoiceGuide.Type.BASS, VoiceGuide.closest(39, 62));
        assertEquals(VoiceGuide.Type.TENOR, VoiceGuide.closest(48, 71));
        assertEquals(VoiceGuide.Type.SOPRANO, VoiceGuide.closest(61, 86));
        assertEquals(VoiceGuide.Type.ALTO, VoiceGuide.closest(53, 76));
        assertNull("too narrow to judge", VoiceGuide.closest(60, 63));
    }

    @Test public void shareTextJa() {
        String s = ShareText.rangeJa(45, 72);
        assertTrue(s, s.startsWith("私の音域は mid1A〜hiC(2オクターブと3音)"));
        assertTrue(s.contains("#音域チェッカー"));
        assertTrue(s.contains(ShareText.STORE_URL));
        assertTrue(ShareText.rangeJa(48, 72).contains("(2オクターブ)"));
        assertTrue(ShareText.rangeJa(60, 67).contains("(7音)"));
    }

    @Test public void shareTextEn() {
        String s = ShareText.rangeEn(45, 72);
        assertTrue(s, s.startsWith("My vocal range: A2–C5 (2 oct + 3 st)"));
    }

    @Test public void historyBestAndGain() {
        assertNull(RangeRecord.personalBest(Collections.emptyList()));
        RangeRecord a = new RangeRecord(1000, 48, 66);
        RangeRecord b = new RangeRecord(2000, 46, 68);
        RangeRecord c = new RangeRecord(3000, 50, 69);
        RangeRecord best = RangeRecord.personalBest(Arrays.asList(a, b, c));
        assertEquals(46, best.low);
        assertEquals(69, best.high);
        assertEquals(3000, best.timeMillis);
        assertEquals(3, RangeRecord.highGain(Arrays.asList(a, b, c)));
        assertEquals(0, RangeRecord.highGain(Collections.singletonList(a)));
        assertEquals(18, a.width());
    }

    @Test(expected = IllegalArgumentException.class)
    public void invertedRecordRejected() {
        new RangeRecord(0, 70, 60);
    }
}
