package com.shotaarakawa.mimicopi.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TimeFormatTest {
    @Test public void tenths() {
        assertEquals("0:00.0", TimeFormat.withTenths(0));
        assertEquals("1:23.4", TimeFormat.withTenths(83_499));
        assertEquals("1:02:03.0", TimeFormat.withTenths(3_723_000));
        assertEquals("0:00.0", TimeFormat.withTenths(-5));
    }

    @Test public void minSec() {
        assertEquals("4:05", TimeFormat.minSec(245_999));
        assertEquals("1:00:00", TimeFormat.minSec(3_600_000));
    }

    @Test public void parseVariants() {
        assertEquals(83_400, TimeFormat.parse("1:23.4"));
        assertEquals(83_000, TimeFormat.parse("1:23"));
        assertEquals(83_400, TimeFormat.parse("83.4"));
        assertEquals(3_723_000, TimeFormat.parse("1:02:03"));
        assertEquals(83_000, TimeFormat.parse("１：２３"));
    }

    @Test public void parseRejectsGarbage() {
        assertEquals(-1, TimeFormat.parse(""));
        assertEquals(-1, TimeFormat.parse("abc"));
        assertEquals(-1, TimeFormat.parse("1:75"));
        assertEquals(-1, TimeFormat.parse("1::2"));
        assertEquals(-1, TimeFormat.parse(null));
    }

    @Test public void roundTrip() {
        for (long ms = 0; ms < 4_000_000; ms += 12_345) {
            long t = (ms / 100) * 100;
            assertEquals(t, TimeFormat.parse(TimeFormat.withTenths(ms)));
        }
    }
}
