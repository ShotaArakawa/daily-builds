package com.shotaarakawa.tempolog.core;

import java.util.Locale;

/** 表示用の時間フォーマット。 */
public final class TimeFormat {
    private TimeFormat() {}

    /** タイマー表示: 05:09 / 1:02:03 */
    public static String clock(long totalSec) {
        if (totalSec < 0) totalSec = 0;
        long h = totalSec / 3600, m = (totalSec % 3600) / 60, s = totalSec % 60;
        return h > 0
                ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
                : String.format(Locale.ROOT, "%02d:%02d", m, s);
    }

    /** 集計表示: 0m / 45m / 1h 05m */
    public static String compact(long totalSec) {
        if (totalSec < 0) totalSec = 0;
        long totalMin = totalSec / 60;
        long h = totalMin / 60, m = totalMin % 60;
        return h > 0 ? String.format(Locale.ROOT, "%dh %02dm", h, m) : m + "m";
    }

    /** CSV 用に値をエスケープ。 */
    public static String csv(String v) {
        if (v == null) return "";
        if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
