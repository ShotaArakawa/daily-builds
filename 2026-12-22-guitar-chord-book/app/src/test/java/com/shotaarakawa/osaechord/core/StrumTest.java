package com.shotaarakawa.osaechord.core;

import static org.junit.Assert.*;

import org.junit.Test;

public class StrumTest {
    @Test public void lengthAndLevel() {
        int sr = 22050;
        short[] pcm = Strum.render(new int[] {48, 52, 55, 60, 64}, sr, 15, 1.5, false);
        assertEquals((int) Math.round(1.5 * sr), pcm.length);
        int peak = 0;
        for (short s : pcm) peak = Math.max(peak, Math.abs(s));
        assertTrue(peak > 20000);
        assertTrue(peak <= 32000);
        assertEquals(0, pcm[pcm.length - 1]);
    }

    @Test public void stringsEnterOneByOne() {
        int sr = 22050;
        short[] pcm = Strum.render(new int[] {40, 64}, sr, 100, 0.5, false);
        // 2 本目は 100ms 後。最初の 80ms はまだ 1 本だけ → 音はあるが、2 本目の前後でエネルギーが増える
        double e1 = energy(pcm, sr * 60 / 1000, sr * 95 / 1000);
        double e2 = energy(pcm, sr * 105 / 1000, sr * 140 / 1000);
        assertTrue(e1 > 0);
        assertTrue(e2 > e1);
    }

    @Test public void pitchOfSingleString() {
        int sr = 44100;
        short[] pcm = Strum.render(new int[] {57}, sr, 0, 0.6, false); // A3 = 220Hz
        // 自己相関でいちばん強い周期
        int from = sr / 10, n = sr / 5;
        int bestLag = 0;
        double best = -1;
        for (int lag = sr / 400; lag < sr / 100; lag++) {
            double c = 0;
            for (int i = from; i < from + n; i++) c += pcm[i] * (double) pcm[i + lag];
            if (c > best) { best = c; bestLag = lag; }
        }
        double f = sr / (double) bestLag;
        assertEquals(220.0, f, 220.0 * 0.03);
    }

    @Test public void deterministic() {
        assertArrayEquals(Strum.render(new int[] {50, 57}, 8000, 10, 0.3, true), Strum.render(new int[] {50, 57}, 8000, 10, 0.3, true));
    }

    private static double energy(short[] p, int a, int b) {
        double e = 0;
        for (int i = a; i < b; i++) e += p[i] * (double) p[i];
        return e / (b - a);
    }
}
