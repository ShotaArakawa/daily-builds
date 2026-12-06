package com.shotaarakawa.eardrill.core;

import static org.junit.Assert.*;

import org.junit.Test;

public class ToneSynthTest {
    static final int SR = 48000;

    @Test public void a4Is440() {
        assertEquals(440.0, ToneSynth.frequency(69), 1e-9);
        assertEquals(261.6256, ToneSynth.frequency(60), 1e-3);
    }

    @Test public void lengthsFollowStyle() {
        int tail = ToneSynth.samples(ToneSynth.TAIL_SILENCE_SEC, SR);
        assertEquals(2 * ToneSynth.samples(ToneSynth.MELODIC_NOTE_SEC, SR) + tail,
                ToneSynth.render(new int[] {60, 67}, Style.ASCENDING, SR).length);
        assertEquals(ToneSynth.samples(ToneSynth.BLOCK_SEC, SR) + tail,
                ToneSynth.render(new int[] {60, 64, 67, 71}, Style.HARMONIC, SR).length);
        assertEquals(3 * ToneSynth.samples(ToneSynth.ARPEGGIO_NOTE_SEC, SR) + ToneSynth.samples(ToneSynth.BLOCK_SEC, SR) + tail,
                ToneSynth.render(new int[] {60, 64, 67}, Style.ARPEGGIO_THEN_BLOCK, SR).length);
    }

    @Test public void noClippingAndPeakNormalized() {
        short[] pcm = ToneSynth.render(new int[] {48, 51, 54, 57}, Style.HARMONIC, SR);
        int peak = 0;
        for (short s : pcm) peak = Math.max(peak, Math.abs(s));
        assertTrue(peak <= 32767);
        assertEquals(0.8 * 32767, peak, 50);
    }

    @Test public void startsAndEndsSilentNoClicks() {
        short[] pcm = ToneSynth.render(new int[] {60, 72}, Style.ASCENDING, SR);
        assertEquals(0, pcm[0]);
        assertEquals(0, pcm[pcm.length - 1]);
        // 1音目と2音目の境目(リリースで0に戻る)も大きな段差がない
        int boundary = ToneSynth.samples(ToneSynth.MELODIC_NOTE_SEC, SR);
        assertTrue(Math.abs(pcm[boundary - 1]) < 300);
    }

    @Test public void pitchMatchesByZeroCrossings() {
        // 単音 A4 の最初の 0.3 秒のゼロ交差から周波数を推定(倍音があっても基音が支配的)
        short[] pcm = ToneSynth.render(new int[] {69}, Style.HARMONIC, SR);
        int n = ToneSynth.samples(0.3, SR), crossings = 0;
        for (int i = 1; i < n; i++) if (pcm[i - 1] < 0 && pcm[i] >= 0) crossings++;
        double est = crossings / 0.3;
        assertEquals(440, est, 8);
    }

    @Test public void descendingPlaysHighFirst() {
        short[] up = ToneSynth.render(new int[] {57, 69}, Style.DESCENDING, SR);
        short[] dn = ToneSynth.render(new int[] {69, 57}, Style.DESCENDING, SR);
        assertEquals(up.length, dn.length);
        assertFalse(java.util.Arrays.equals(up, dn));
    }
}
