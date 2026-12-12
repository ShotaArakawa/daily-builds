package com.shotaarakawa.merchregi.core;

import static org.junit.Assert.*;
import org.junit.Test;

public class YenTest {
    @Test public void formatsWithCommas() {
        assertEquals("¥0", Yen.format(0));
        assertEquals("¥500", Yen.format(500));
        assertEquals("¥1,000", Yen.format(1000));
        assertEquals("¥1,234,567", Yen.format(1234567));
        assertEquals("-¥3,500", Yen.format(-3500));
    }

    @Test public void parsesLooseInput() {
        assertEquals(1500, Yen.parse("1500"));
        assertEquals(1500, Yen.parse("¥1,500"));
        assertEquals(1500, Yen.parse("1,500円"));
        assertEquals(1500, Yen.parse("１５００"));
        assertEquals(3000, Yen.parse(" ￥3，000 "));
        assertEquals(0, Yen.parse("0"));
    }

    @Test public void rejectsGarbage() {
        assertEquals(-1, Yen.parse(""));
        assertEquals(-1, Yen.parse(null));
        assertEquals(-1, Yen.parse("abc"));
        assertEquals(-1, Yen.parse("-500"));
        assertEquals(-1, Yen.parse("1.5"));
        assertEquals(-1, Yen.parse("99999999999"));
    }
}
