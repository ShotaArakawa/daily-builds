package com.shotaarakawa.mimicopi.core;

import java.util.Locale;

/** 再生位置の表示と入力。「1:23.4」「83.4」「1:02:03」のどれでも読める。 */
public final class TimeFormat {
    private TimeFormat() {}

    /** 例: 83_400ms → "1:23.4"。1時間以上は "1:02:03.0"。負の値は 0 扱い。 */
    public static String withTenths(long ms) {
        if (ms < 0) ms = 0;
        long tenths = ms / 100;
        long t = tenths % 10;
        long totalSec = tenths / 10;
        long s = totalSec % 60;
        long m = (totalSec / 60) % 60;
        long h = totalSec / 3600;
        if (h > 0) return String.format(Locale.ROOT, "%d:%02d:%02d.%d", h, m, s, t);
        return String.format(Locale.ROOT, "%d:%02d.%d", m, s, t);
    }

    /** 例: 83_400ms → "1:23"(曲の長さの表示用、切り捨て)。 */
    public static String minSec(long ms) {
        if (ms < 0) ms = 0;
        long totalSec = ms / 1000;
        long s = totalSec % 60;
        long m = (totalSec / 60) % 60;
        long h = totalSec / 3600;
        if (h > 0) return String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.ROOT, "%d:%02d", m, s);
    }

    /**
     * "1:23.4" / "1:23" / "83.4" / "1:02:03" / "１：２３"(全角) を ms に。読めなければ -1。
     */
    public static long parse(String text) {
        if (text == null) return -1;
        String s = toHalfWidth(text.trim());
        if (s.isEmpty()) return -1;
        String[] parts = s.split(":", -1);
        if (parts.length > 3) return -1;
        double total = 0;
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i].trim();
            if (p.isEmpty()) return -1;
            boolean last = i == parts.length - 1;
            if (!p.matches(last ? "\\d+(\\.\\d+)?" : "\\d+")) return -1;
            double v = Double.parseDouble(p);
            // 2つ目以降の区切り(分・秒)は 60 未満
            if (i > 0 && v >= 60) return -1;
            total = total * 60 + v;
        }
        return Math.round(total * 1000);
    }

    static String toHalfWidth(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            if (c >= '０' && c <= '９') b.append((char) ('0' + (c - '０')));
            else if (c == '：') b.append(':');
            else if (c == '．') b.append('.');
            else b.append(c);
        }
        return b.toString();
    }
}
