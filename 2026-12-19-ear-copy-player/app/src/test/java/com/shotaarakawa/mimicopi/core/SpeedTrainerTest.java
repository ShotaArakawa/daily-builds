package com.shotaarakawa.mimicopi.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SpeedTrainerTest {
    @Test public void stepsUpEveryTwoLoops() {
        SpeedTrainer t = SpeedTrainer.defaults(); // 70% → 100%, +5%, 2 周ごと
        assertEquals(0.70f, t.currentSpeed(), 1e-6);
        assertEquals(0.70f, t.onLoopCompleted(), 1e-6);
        assertEquals(0.75f, t.onLoopCompleted(), 1e-6);
        assertEquals(10, t.loopsRemaining());
        for (int i = 0; i < 20; i++) t.onLoopCompleted();
        assertEquals(1.0f, t.currentSpeed(), 1e-6);
        assertTrue(t.reachedTarget());
        assertEquals(0, t.loopsRemaining());
    }

    @Test public void neverOvershoots() {
        SpeedTrainer t = new SpeedTrainer(0.5f, 0.9f, 0.15f, 1);
        assertEquals(0.65f, t.speedAfter(1), 1e-6);
        assertEquals(0.8f, t.speedAfter(2), 1e-6);
        assertEquals(0.9f, t.speedAfter(3), 1e-6);
        assertEquals(0.9f, t.speedAfter(30), 1e-6);
    }

    @Test public void canGoDown() {
        SpeedTrainer t = new SpeedTrainer(1.0f, 0.8f, 0.1f, 1);
        assertEquals(0.9f, t.speedAfter(1), 1e-6);
        assertEquals(0.8f, t.speedAfter(5), 1e-6);
    }

    @Test public void resetAndSanitize() {
        SpeedTrainer t = new SpeedTrainer(0.6f, 1f, 0f, 0);
        assertEquals(Tempo.SPEED_STEP, t.step, 1e-6);
        assertEquals(1, t.loopsPerStep);
        t.onLoopCompleted();
        assertFalse(t.reachedTarget());
        t.reset();
        assertEquals(0, t.loopsDone());
        assertEquals(0.6f, t.currentSpeed(), 1e-6);
    }
}
