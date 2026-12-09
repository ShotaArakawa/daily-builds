package com.shotaarakawa.voxrange.core;

import static org.junit.Assert.*;

import java.util.Random;

import org.junit.Test;

/**
 * マイク入力と同じ流れ(44.1kHz・2048 窓・1024 ずらし)で、
 * 合成した「歌声」(倍音・ビブラート・ノイズ・音の間の息継ぎ・一瞬の裏返り)から音域を測れるか。
 */
public class PipelineTest {
    static final int SR = 44100, FRAME = 2048, HOP = 1024;

    /** midi の列を、各 holdSec 秒ずつ伸ばして歌った波形。音の間に 0.1 秒の無音。 */
    static float[] sing(int[] notes, double holdSec, long seed) {
        Random rnd = new Random(seed);
        int perNote = (int) (holdSec * SR), gap = (int) (0.1 * SR);
        float[] out = new float[notes.length * (perNote + gap)];
        int pos = 0;
        double phase = 0;
        for (int note : notes) {
            for (int i = 0; i < perNote; i++) {
                double t = (double) i / SR;
                double vib = 0.3 * Math.sin(2 * Math.PI * 5.5 * t) * Math.min(1, t / 0.3); // 遅れてかかるビブラート
                double hz = Notes.midiToHz(note + vib);
                phase += 2 * Math.PI * hz / SR;
                double s = 0;
                for (int h = 1; h <= 6; h++) s += Math.sin(phase * h) / (h * h);
                double env = Math.min(1, Math.min(i, perNote - i) / (0.03 * SR));
                out[pos++] = (float) (0.3 * env * s + rnd.nextGaussian() * 0.01);
            }
            for (int i = 0; i < gap; i++) out[pos++] = (float) (rnd.nextGaussian() * 0.002);
        }
        return out;
    }

    static RangeTracker run(float[] audio) {
        PitchDetector d = new PitchDetector(SR, FRAME);
        RangeTracker t = RangeTracker.standard();
        float[] frame = new float[FRAME];
        for (int start = 0; start + FRAME <= audio.length; start += HOP) {
            System.arraycopy(audio, start, frame, 0, FRAME);
            t.feed(d.detect(frame));
        }
        return t;
    }

    @Test public void maleScaleIsMeasured() {
        int[] notes = new int[20];
        for (int i = 0; i < notes.length; i++) notes[i] = 45 + i;   // mid1A → hiE
        RangeTracker t = run(sing(notes, 0.5, 1));
        assertEquals(45, t.lowest());
        assertEquals(64, t.highest());
    }

    @Test public void femaleHighNotesAreMeasured() {
        RangeTracker t = run(sing(new int[]{57, 64, 72, 79, 84}, 0.5, 2));   // mid2A → hihiC
        assertEquals(57, t.lowest());
        assertEquals(84, t.highest());
    }

    @Test public void briefCrackDoesNotCount() {
        // 0.1 秒だけの高い音(裏返り)は記録しない
        float[] a = sing(new int[]{55, 60}, 0.5, 3);
        float[] crack = sing(new int[]{80}, 0.1, 4);
        float[] all = new float[a.length + crack.length];
        System.arraycopy(a, 0, all, 0, a.length);
        System.arraycopy(crack, 0, all, a.length, crack.length);
        RangeTracker t = run(all);
        assertEquals(55, t.lowest());
        assertEquals(60, t.highest());
    }

    @Test public void fastEnoughForRealtime() {
        PitchDetector d = new PitchDetector(SR, FRAME);
        float[] a = sing(new int[]{48}, 1.0, 5);
        float[] frame = new float[FRAME];
        System.arraycopy(a, 4000, frame, 0, FRAME);
        for (int i = 0; i < 50; i++) d.detect(frame);   // ウォームアップ
        long t0 = System.nanoTime();
        int n = 200;
        for (int i = 0; i < n; i++) d.detect(frame);
        double msPerFrame = (System.nanoTime() - t0) / 1e6 / n;
        // ホップ間隔は 1024/44100 = 23ms。PC で 5ms 未満なら中位スマホでも余裕がある
        assertTrue("ms/frame = " + msPerFrame, msPerFrame < 5);
        System.out.printf("PitchDetector: %.2f ms/frame%n", msPerFrame);
    }
}
