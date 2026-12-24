package com.shotaarakawa.rokuon.core;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 表示用の文字列。 */
public final class Format {
    private Format() {}

    private static final String[] DOW = {"月", "火", "水", "木", "金", "土", "日"};

    /** 0:07 / 3:25 / 1:02:03 */
    public static String duration(long ms) {
        long s = Math.max(0, ms) / 1000;
        long h = s / 3600, m = (s / 60) % 60, sec = s % 60;
        return h > 0 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, sec) : String.format(java.util.Locale.ROOT, "%d:%02d", m, sec);
    }

    /** 録音中の経過時間(0:07.3) */
    public static String elapsed(long ms) {
        return duration(ms) + "." + (Math.max(0, ms) % 1000) / 100;
    }

    /** 練習時間の合計(45分 / 1時間20分) */
    public static String minutes(long ms) {
        long min = Math.round(ms / 60000.0);
        if (ms > 0 && min == 0) return "1分未満";
        return min >= 60 ? (min / 60) + "時間" + (min % 60 == 0 ? "" : (min % 60) + "分") : min + "分";
    }

    public static String dow(DayOfWeek d) { return DOW[d.getValue() - 1]; }

    /** 一覧の日付見出し: 今日 / 昨日 / 12/23(水) */
    public static String dayHeader(LocalDate day, LocalDate today) {
        if (day.equals(today)) return "今日";
        if (day.equals(today.minusDays(1))) return "昨日";
        String md = day.getMonthValue() + "/" + day.getDayOfMonth() + "(" + dow(day.getDayOfWeek()) + ")";
        return day.getYear() == today.getYear() ? md : day.getYear() + "/" + md;
    }

    /** 新しいテイクの名前: 「曲名 #3」か「12/25 夜 #3」 */
    public static String defaultTitle(String song, LocalDateTime at, int numberInDay) {
        if (song != null && !song.trim().isEmpty()) return song.trim() + " #" + numberInDay;
        return at.getMonthValue() + "/" + at.getDayOfMonth() + " " + partOfDay(at.getHour()) + " #" + numberInDay;
    }

    public static String partOfDay(int hour) {
        if (hour < 5) return "深夜";
        if (hour < 11) return "朝";
        if (hour < 17) return "昼";
        if (hour < 23) return "夜";
        return "深夜";
    }

    /** ファイル名(英数字のみ): take_20261225_213005.wav */
    public static String fileName(LocalDateTime at) {
        return String.format(java.util.Locale.ROOT, "take_%04d%02d%02d_%02d%02d%02d.wav", at.getYear(), at.getMonthValue(), at.getDayOfMonth(),
                at.getHour(), at.getMinute(), at.getSecond());
    }

    /** 共有するときのファイル名(曲名を入れる。ファイル名に使えない文字は _ に) */
    public static String shareName(String title) {
        String s = title == null ? "" : title.trim().replaceAll("[\\\\/:*?\"<>|#&'\\s]+", "_");
        if (s.isEmpty()) s = "take";
        if (s.length() > 40) s = s.substring(0, 40);
        return s + ".wav";
    }
}
