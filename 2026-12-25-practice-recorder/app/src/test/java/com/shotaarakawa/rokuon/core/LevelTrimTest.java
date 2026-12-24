package com.shotaarakawa.rokuon.core;

import static org.junit.Assert.*;

import org.junit.Test;

public class LevelTrimTest {
    @Test public void dbConversion() {
        assertEquals(0, Level.toDb(1), 1e-9);
        assertEquals(-6.02, Level.toDb(0.5), 0.01);
        assertEquals(Level.FLOOR_DB, Level.toDb(0), 0);
        assertEquals(Level.FLOOR_DB, Level.toDb(1e-9), 0);
    }

    @Test public void sineRmsIsPeakOverRoot2() {
        short[] s = WavTest.sine(44100, 1000, 0.2, 0.5);
        assertEquals(0.5, Level.peak(s, 0, s.length), 0.001);
        assertEquals(0.5 / Math.sqrt(2), Level.rms(s, 0, s.length), 0.002);
    }

    @Test public void clipDetection() {
        short[] s = WavTest.sine(44100, 1000, 0.05, 0.5);
        assertFalse(Level.clipped(s, 0, s.length));
        s[10] = Short.MIN_VALUE;
        assertTrue(Level.clipped(s, 0, s.length));
    }

    @Test public void meterRisesInstantlyFallsSlowly() {
        Level.Meter m = new Level.Meter();
        m.update(-6, false, 50);
        assertEquals(-6, m.shownDb(), 1e-9);
        m.update(-60, false, 500); // 0.5 秒で 12dB 下がる
        assertEquals(-18, m.shownDb(), 1e-6);
        assertEquals(-6, m.holdDb(), 1e-9); // ピークは保持
        m.update(-60, false, 1100);
        assertTrue(m.holdDb() < -6); // 保持時間を過ぎたら下がる
    }

    @Test public void clipLampHoldsThenGoesOut() {
        Level.Meter m = new Level.Meter();
        assertFalse(m.clipLit());
        m.update(0, true, 50);
        assertTrue(m.clipLit());
        m.update(-20, false, 2000);
        assertTrue(m.clipLit());
        m.update(-20, false, 1000);
        assertFalse(m.clipLit());
    }

    @Test public void positionAndAdvice() {
        assertEquals(0, Level.position(-80), 0);
        assertEquals(1, Level.position(0), 0);
        assertEquals(0.5, Level.position(-30), 1e-6);
        assertTrue(Level.advice(-0.5, false).startsWith("大きすぎ"));
        assertTrue(Level.advice(-12, true).startsWith("大きすぎ"));
        assertEquals("ちょうどいい", Level.advice(-12, false));
        assertTrue(Level.advice(-40, false).startsWith("小さめ"));
    }

    /** 無音 1 秒 + 音 2 秒 + 無音 1.5 秒(背景ノイズ -60dB 程度) */
    static short[] padded(int sr) {
        short[] s = new short[(int) (sr * 4.5)];
        java.util.Random r = new java.util.Random(1);
        for (int i = 0; i < s.length; i++) s[i] = (short) (r.nextGaussian() * 30);
        short[] tone = WavTest.sine(sr, 330, 2, 0.4);
        System.arraycopy(tone, 0, s, sr, tone.length);
        return s;
    }

    @Test public void trimFindsSoundWithPadding() {
        int sr = 44100;
        Trim.Range r = Trim.decide(padded(sr), sr);
        assertNotNull(r);
        double startSec = r.start / (double) sr, endSec = r.end / (double) sr;
        assertEquals(1.0 - 0.3, startSec, 0.03);
        assertEquals(3.0 + 0.3, endSec, 0.03);
    }

    @Test public void trimAllSilenceReturnsNull() {
        short[] s = new short[44100];
        assertNull(Trim.find(s, 44100, Trim.DEFAULT_THRESHOLD_DB, Trim.PAD_MS));
        assertNull(Trim.decide(s, 44100));
    }

    @Test public void trimSkipsWhenNothingToCut() {
        short[] s = WavTest.sine(44100, 330, 2, 0.4);
        assertNull(Trim.decide(s, 44100));
    }

    @Test public void trimKeepsQuietButAudiblePlaying() {
        // -30dB の小さな演奏は切らない
        int sr = 22050;
        short[] s = new short[sr * 3];
        short[] tone = WavTest.sine(sr, 200, 1, 0.045);
        System.arraycopy(tone, 0, s, sr, tone.length);
        Trim.Range r = Trim.decide(s, sr);
        assertNotNull(r);
        assertTrue(r.length() >= sr);
    }

    @Test public void waveformPeaks() {
        short[] s = new short[1000];
        s[250] = 16384;
        s[900] = -32768;
        float[] p = Waveform.peaks(s, 10);
        assertEquals(10, p.length);
        assertEquals(0.5, p[2], 1e-6);
        assertEquals(1.0, p[9], 1e-6);
        assertEquals(0, p[0], 0);
        float[] n = Waveform.normalized(p);
        assertEquals(0.5, n[2], 1e-6);
        assertEquals(0, Waveform.peaks(new short[0], 5)[0], 0);
        // 列数がサンプル数より多くても落ちない
        assertEquals(50, Waveform.peaks(new short[]{1, 2, 3}, 50).length);
    }

    @Test public void countInLengthAndAccent() {
        int sr = 44100;
        short[] c = CountIn.clicks(120, 4, sr);
        assertEquals(sr * 2, c.length); // 120BPM × 4 拍 = 2 秒
        assertTrue(Level.peak(c, 0, 1000) > 0.3);
        assertTrue(Level.peak(c, sr / 2, sr / 2 + 1000) > 0.3);
        assertEquals(0, Level.peak(c, sr / 4, sr / 4 + 1000), 1e-3); // 拍の間は無音
        assertEquals(40, CountIn.clampBpm(10));
        assertEquals(500, CountIn.beatMs(120));
    }
}
