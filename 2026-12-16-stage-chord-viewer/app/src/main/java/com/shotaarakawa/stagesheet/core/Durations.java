package com.shotaarakawa.stagesheet.core;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 曲の長さ「3:45」「225」「3分45秒」の読み書き。 */
public final class Durations {
    private Durations() {}

    private static final Pattern CLOCK = Pattern.compile("^(\\d{1,2}):(\\d{1,2})$");
    private static final Pattern JA = Pattern.compile("^(?:(\\d{1,2})分)?(?:(\\d{1,2})秒)?$");

    /** 秒。読めなければ 0 */
    public static int parse(String raw) {
        if (raw == null) return 0;
        String s = Chord.normalize(raw).replace(" ", "");
        if (s.isEmpty()) return 0;
        Matcher m = CLOCK.matcher(s);
        if (m.matches()) {
            int sec = Integer.parseInt(m.group(2));
            return sec >= 60 ? 0 : Integer.parseInt(m.group(1)) * 60 + sec;
        }
        if (s.matches("\\d{1,4}")) return Integer.parseInt(s);
        m = JA.matcher(s);
        if (m.matches() && (m.group(1) != null || m.group(2) != null)) {
            int min = m.group(1) == null ? 0 : Integer.parseInt(m.group(1));
            int sec = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
            return sec >= 60 ? 0 : min * 60 + sec;
        }
        return 0;
    }

    public static String format(int sec) {
        if (sec <= 0) return "";
        return (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60);
    }
}
