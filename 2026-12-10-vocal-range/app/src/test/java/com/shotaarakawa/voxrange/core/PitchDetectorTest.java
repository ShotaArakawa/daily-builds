package com.shotaarakawa.voxrange.core;

import static org.junit.Assert.*;

import java.util.Random;

import org.junit.Test;

public class PitchDetectorTest {
    static final int SR = 44100;
    static final int N = 2048;

    /** 声っぽい波形: 倍音を含む(高次ほど小さい)、任意で位相をずらす。 */
    static float[] voice(double hz, double amp, double phase0, int harmonics) {
        float[] f = new float[N];
        for (int i = 0; i < N; i++) {
            double t = (double) i / SR;
            double s = 0;
            for (int h = 1; h <= harmonics; h++) {
                s += Math.sin(2 * Math.PI * hz * h * t + phase0 * h) / h;
            }
            f[i] = (float) (amp * s / 1.6);
        }
        return f;
    }

    static double centsError(double detected, double truth) {
        return 1200 * Math.log(detected / truth) / Math.log(2);
    }

    @Test public void sineAcrossVocalRange() {
        PitchDetector d = new PitchDetector(SR, N);
        for (int midi = 38; midi <= 88; midi++) {           // D2〜E6
            double hz = Notes.midiToHz(midi);
            PitchResult r = d.detect(voice(hz, 0.5, 0.3, 1));
            assertTrue("voiced at " + Notes.scientific(midi), r.voiced);
            assertEquals("cents at " + Notes.scientific(midi), 0, centsError(r.hz, hz), 5);
        }
    }

    @Test public void harmonicRichVoiceNoOctaveError() {
        PitchDetector d = new PitchDetector(SR, N);
        for (int midi = 40; midi <= 84; midi += 3) {
            double hz = Notes.midiToHz(midi);
            PitchResult r = d.detect(voice(hz, 0.4, 1.1, 8));
            assertTrue(r.voiced);
            assertEquals("note at " + Notes.scientific(midi), midi, Math.round(r.midi()));
            assertTrue("clarity", r.clarity > 0.85);
        }
    }

    @Test public void detuneIsMeasuredInCents() {
        PitchDetector d = new PitchDetector(SR, N);
        double hz = Notes.midiToHz(69.3);       // 30 セント高い A4
        PitchResult r = d.detect(voice(hz, 0.5, 0, 4));
        assertEquals(30, Notes.centsOff(r.midi()), 3);
    }

    @Test public void silenceAndNoiseAreUnvoiced() {
        PitchDetector d = new PitchDetector(SR, N);
        assertFalse(d.detect(new float[N]).voiced);
        assertFalse(d.detect(voice(220, 0.005, 0, 1)).voiced);   // 小さすぎる
        Random rnd = new Random(7);
        float[] noise = new float[N];
        int voiced = 0;
        for (int k = 0; k < 20; k++) {
            for (int i = 0; i < N; i++) noise[i] = (float) (rnd.nextGaussian() * 0.2);
            if (d.detect(noise).voiced) voiced++;
        }
        assertEquals("white noise must not look like a pitch", 0, voiced);
    }

    @Test public void moderateNoiseStillDetected() {
        PitchDetector d = new PitchDetector(SR, N);
        Random rnd = new Random(3);
        float[] f = voice(330, 0.5, 0.2, 5);
        for (int i = 0; i < N; i++) f[i] += (float) (rnd.nextGaussian() * 0.03);
        PitchResult r = d.detect(f);
        assertTrue(r.voiced);
        assertEquals(Math.round(Notes.hzToMidi(330)), Math.round(r.midi()));
    }

    @Test(expected = IllegalArgumentException.class)
    public void frameTooShortRejected() {
        new PitchDetector(SR, 256);   // 60Hz の周期が入らない
    }
}
