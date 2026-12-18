package com.shotaarakawa.mimicopi.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TempoTest {
    @Test public void clampAndStep() {
        assertEquals(0.75f, Tempo.clampSpeed(0.7499f), 1e-6);
        assertEquals(0.25f, Tempo.clampSpeed(0.01f), 1e-6);
        assertEquals(1.5f, Tempo.clampSpeed(3f), 1e-6);
        assertEquals(1f, Tempo.clampSpeed(Float.NaN), 1e-6);
        // 0.05 を 6 回足しても誤差が残らない
        float v = 0.7f;
        for (int i = 0; i < 6; i++) v = Tempo.stepSpeed(v, 1);
        assertEquals(1.0f, v, 1e-6);
        assertEquals("100%", Tempo.speedLabel(v));
        assertEquals(0.25f, Tempo.stepSpeed(0.25f, -1), 1e-6);
    }

    @Test public void pitchFactor() {
        assertEquals(1.0f, Tempo.pitchFactor(0, 0), 1e-6);
        assertEquals(2.0f, Tempo.pitchFactor(12, 0), 1e-5);
        assertEquals(0.5f, Tempo.pitchFactor(-12, 0), 1e-5);
        assertEquals(1.059463f, Tempo.pitchFactor(1, 0), 1e-5);
        assertEquals(Math.pow(2, 0.5 / 12), Tempo.pitchFactor(0, 50), 1e-5);
        // 範囲外は丸める
        assertEquals(2.0f, Tempo.pitchFactor(20, 0), 1e-5);
        assertEquals(Math.pow(2, 0.5 / 12), Tempo.pitchFactor(0, 90), 1e-5);
    }

    @Test public void labels() {
        assertEquals("原曲キー", Tempo.keyLabel(0, 0));
        assertEquals("+2", Tempo.keyLabel(2, 0));
        assertEquals("-3", Tempo.keyLabel(-3, 0));
        assertEquals("+1 (-20¢)", Tempo.keyLabel(1, -20));
        assertEquals("±0 (+15¢)", Tempo.keyLabel(0, 15));
    }

    @Test public void bpm() {
        assertEquals(90f, Tempo.bpmAt(120, 0.75f), 1e-4);
        assertEquals(0.75f, Tempo.speedForBpm(120, 90), 1e-6);
        assertEquals(1f, Tempo.speedForBpm(0, 90), 1e-6);
        assertEquals(1.5f, Tempo.speedForBpm(100, 400), 1e-6);
    }
}
