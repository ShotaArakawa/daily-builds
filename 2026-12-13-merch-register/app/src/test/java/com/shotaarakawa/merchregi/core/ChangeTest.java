package com.shotaarakawa.merchregi.core;

import static org.junit.Assert.*;
import java.util.Arrays;
import java.util.Map;
import org.junit.Test;

public class ChangeTest {
    @Test public void changeAndShortfall() {
        assertEquals(500, Change.of(4500, 5000));
        assertEquals(0, Change.of(3000, 3000));
        assertEquals(-1000, Change.of(4000, 3000));
    }

    @Test public void quickAmounts() {
        assertEquals(Arrays.asList(2500L, 3000L, 5000L, 10000L), Change.quickAmounts(2500));
        assertEquals(Arrays.asList(3000L, 5000L, 10000L), Change.quickAmounts(3000));
        assertEquals(Arrays.asList(12000L, 15000L, 20000L), Change.quickAmounts(12000));
        assertEquals(Arrays.asList(300L, 1000L, 5000L, 10000L), Change.quickAmounts(300));
        assertEquals(Arrays.asList(5000L, 10000L), Change.quickAmounts(5000));
        assertEquals(Arrays.asList(10000L), Change.quickAmounts(10000));
        assertEquals(Arrays.asList(0L), Change.quickAmounts(0));
        // 候補はいつも合計以上で、最大 4 つ
        for (long t = 1; t < 40000; t += 137) {
            java.util.List<Long> q = Change.quickAmounts(t);
            assertTrue(q.size() <= 4);
            assertEquals(Long.valueOf(t), q.get(0));
            for (long v : q) assertTrue(v >= t);
        }
    }

    @Test public void breakdownUsesFewestPieces() {
        Map<Integer, Integer> m = Change.breakdown(3500);
        assertEquals(Integer.valueOf(3), m.get(1000));
        assertEquals(Integer.valueOf(1), m.get(500));
        assertEquals(2, m.size());
        assertEquals("5千円札×1 千円札×4 500円玉×1 100円玉×2 50円玉×1 10円玉×4 5円玉×1 1円玉×4",
                Change.describe(9799));
        assertTrue(Change.breakdown(0).isEmpty());
        assertTrue(Change.breakdown(-100).isEmpty());
        // 内訳を足すと元の額に戻る
        for (long v = 0; v < 30000; v += 77) {
            long sum = 0;
            for (Map.Entry<Integer, Integer> e : Change.breakdown(v).entrySet()) sum += (long) e.getKey() * e.getValue();
            assertEquals(v, sum);
        }
    }
}
