package com.shotaarakawa.tempolog.core;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class MetronomeTest {

    private static List<long[]> collect(MetronomeClock c, int totalFrames, int block) {
        List<long[]> ticks = new ArrayList<>();
        long[] pos = {0};
        for (int done = 0; done < totalFrames; done += block) {
            int n = Math.min(block, totalFrames - done);
            final long base = done;
            c.process(n, (off, type, beat, idx) -> ticks.add(new long[]{base + off, type.ordinal(), beat}));
        }
        return ticks;
    }

    @Test public void ticksLandOnExactFrames() {
        MetronomeClock c = new MetronomeClock(48000);
        c.setBpm(120);
        List<long[]> t = collect(c, 48000 * 2, 256);
        assertEquals(4, t.size());
        assertEquals(0, t.get(0)[0]);
        assertEquals(24000, t.get(1)[0]);
        assertEquals(48000, t.get(2)[0]);
        assertEquals(72000, t.get(3)[0]);
    }

    @Test public void noDriftOverLongSessionWithOddTempo() {
        MetronomeClock c = new MetronomeClock(44100);
        c.setBpm(137);
        int total = 44100 * 600 + 1000; // 10分強(拍がちょうど境界に来ない長さ)
        List<long[]> t = collect(c, total, 441);
        double fpt = 44100 * 60.0 / 137;
        int expected = (int) Math.floor((total - 1) / fpt) + 1;
        assertEquals(expected, t.size());
        long last = t.get(t.size() - 1)[0];
        assertEquals(Math.floor((t.size() - 1) * fpt), last, 1.0);
    }

    @Test public void blockSizeDoesNotChangeTiming() {
        MetronomeClock a = new MetronomeClock(48000);
        MetronomeClock b = new MetronomeClock(48000);
        a.setBpm(173); b.setBpm(173);
        a.setSubdivision(3); b.setSubdivision(3);
        List<long[]> ta = collect(a, 48000 * 30, 64);
        List<long[]> tb = collect(b, 48000 * 30, 1000);
        assertEquals(ta.size(), tb.size());
        for (int i = 0; i < ta.size(); i++) assertEquals(ta.get(i)[0], tb.get(i)[0]);
    }

    @Test public void accentAndSubdivisionPattern() {
        MetronomeClock c = new MetronomeClock(48000);
        c.setBeatsPerBar(3);
        c.setSubdivision(2);
        MetronomeClock.TickType[] expect = {
                MetronomeClock.TickType.ACCENT, MetronomeClock.TickType.SUB,
                MetronomeClock.TickType.BEAT, MetronomeClock.TickType.SUB,
                MetronomeClock.TickType.BEAT, MetronomeClock.TickType.SUB,
                MetronomeClock.TickType.ACCENT};
        for (int i = 0; i < expect.length; i++) assertEquals("tick " + i, expect[i], c.typeOf(i));
        assertEquals(1, c.beatInBar(2));
        assertEquals(0, c.beatInBar(6));
        c.setAccentFirstBeat(false);
        assertEquals(MetronomeClock.TickType.BEAT, c.typeOf(0));
    }

    @Test public void tempoClampedToRange() {
        MetronomeClock c = new MetronomeClock(48000);
        c.setBpm(5);
        assertEquals(MetronomeClock.MIN_BPM, c.getBpm(), 0);
        c.setBpm(1000);
        assertEquals(MetronomeClock.MAX_BPM, c.getBpm(), 0);
        assertEquals(30, MetronomeClock.clampBpm(12.4));
        assertEquals(121, MetronomeClock.clampBpm(120.6));
    }

    @Test public void tapTempoAveragesAndResets() {
        TapTempo tt = new TapTempo();
        assertEquals(-1, tt.tap(1000));
        assertEquals(120, tt.tap(1500));
        assertEquals(120, tt.tap(2000));
        // 揺れがあっても平均を取る
        assertEquals(MetronomeClock.clampBpm(60000.0 / ((2520 - 1000) / 3.0)), tt.tap(2520));
        // 2秒以上空いたら数え直し
        assertEquals(-1, tt.tap(6000));
        assertEquals(100, tt.tap(6600));
        // 6回を超えたら古いものから捨てる
        for (int i = 2; i < 10; i++) tt.tap(6000 + i * 600L);
        assertEquals(6, tt.tapCount());
        assertEquals(-1, tt.tap(10)); // 時刻の逆行
    }

    @Test public void clickSoundsAreBoundedAndDecay() {
        for (ClickSynth.Sound snd : ClickSynth.Sound.values()) {
            short[] acc = ClickSynth.render(MetronomeClock.TickType.ACCENT, snd, 48000);
            short[] beat = ClickSynth.render(MetronomeClock.TickType.BEAT, snd, 48000);
            short[] sub = ClickSynth.render(MetronomeClock.TickType.SUB, snd, 48000);
            assertTrue(peak(acc) > peak(beat));
            assertTrue(peak(beat) > peak(sub));
            assertEquals(0, acc[0]);
            assertEquals(0, acc[acc.length - 1]);
            assertTrue(acc.length < 48000 / 20); // 50ms 未満(300BPM の16分でも重なりにくい)
        }
    }

    @Test public void rendererContinuesClickAcrossBuffers() {
        MetronomeClock c = new MetronomeClock(48000);
        c.setBpm(60);
        ClickRenderer r = new ClickRenderer(c);
        r.reset();
        short[] buf = new short[64];
        List<Long> beats = new ArrayList<>();
        r.render(buf, 64, (f, t, b) -> beats.add(f));
        r.render(buf, 64, (f, t, b) -> beats.add(f));
        assertEquals(1, beats.size());
        assertTrue("2つ目のバッファでもクリックが鳴り続ける", peak(buf) > 1000);
        // 1秒後まで進めて2拍目が来ること
        for (int i = 0; i < 48000 / 64; i++) r.render(buf, 64, (f, t, b) -> beats.add(f));
        assertEquals(2, beats.size());
        assertEquals(48000L, (long) beats.get(1));
    }

    @Test public void rendererVolumeZeroIsSilent() {
        ClickRenderer r = new ClickRenderer(new MetronomeClock(44100));
        r.setVolume(0f);
        short[] buf = new short[512];
        r.render(buf, 512, null);
        assertEquals(0, peak(buf));
    }

    private static int peak(short[] s) {
        int p = 0;
        for (short v : s) p = Math.max(p, Math.abs(v));
        return p;
    }
}
