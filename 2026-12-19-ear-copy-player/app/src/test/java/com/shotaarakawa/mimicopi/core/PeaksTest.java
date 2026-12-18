package com.shotaarakawa.mimicopi.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PeaksTest {
    /** 前半は小さい音、後半は大きい音のステレオ 1 秒 → 後半のビンが大きい */
    @Test public void quietThenLoud() {
        int sr = 44100;
        Peaks p = new Peaks(sr);
        short[] buf = new short[2048 * 2];
        int frame = 0;
        while (frame < sr) {
            int n = Math.min(2048, sr - frame);
            for (int i = 0; i < n; i++) {
                double amp = (frame + i) < sr / 2 ? 0.1 : 0.8;
                short v = (short) Math.round(Math.sin(2 * Math.PI * 440 * (frame + i) / sr) * amp * 32767);
                buf[2 * i] = v;
                buf[2 * i + 1] = (short) (v / 2); // 右は小さい → 左の値が使われる
            }
            p.addPcm16(buf, n * 2, 2);
            frame += n;
        }
        assertEquals(100, p.blockCount());
        float[] bins = p.toBins(10);
        assertEquals(1f, bins[9], 1e-3);
        assertEquals(Math.sqrt(0.1 / 0.8), bins[0], 0.02);
        for (int i = 0; i < 5; i++) assertTrue(bins[i] < bins[5 + i]);
    }

    @Test public void moreBinsThanBlocks() {
        Peaks p = new Peaks(1000); // 10 フレームで 1 ブロック
        for (int i = 0; i < 25; i++) p.addFrame(i < 10 ? 0.5f : 1f);
        float[] bins = p.toBins(8);
        assertEquals(8, bins.length);
        for (float v : bins) assertTrue(v > 0);
    }

    @Test public void emptyAndSilent() {
        assertEquals(0f, new Peaks(44100).toBins(4)[0], 0f);
        Peaks s = new Peaks(100);
        for (int i = 0; i < 10; i++) s.addFrame(0f);
        assertEquals(0f, s.toBins(4)[3], 0f);
    }

    @Test public void quantizeRoundTrip() {
        float[] f = {0f, 0.5f, 1f, 1.5f, -1f};
        float[] r = Peaks.dequantize(Peaks.quantize(f));
        assertEquals(0f, r[0], 1e-6);
        assertEquals(0.5f, r[1], 0.003);
        assertEquals(1f, r[2], 1e-6);
        assertEquals(1f, r[3], 1e-6);
        assertEquals(0f, r[4], 1e-6);
    }
}
