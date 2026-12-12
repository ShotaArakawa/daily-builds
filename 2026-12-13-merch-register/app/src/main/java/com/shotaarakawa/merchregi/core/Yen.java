package com.shotaarakawa.merchregi.core;

/** 金額は「円」の整数(long)で扱う。小数は使わない。 */
public final class Yen {
    private Yen() {}

    /** 1234 → "¥1,234"、-500 → "-¥500" */
    public static String format(long yen) {
        String body = group(Math.abs(yen));
        return (yen < 0 ? "-¥" : "¥") + body;
    }

    /** 1234 → "1,234"(記号なし) */
    public static String group(long v) {
        String s = Long.toString(Math.abs(v));
        StringBuilder b = new StringBuilder();
        int n = s.length();
        for (int i = 0; i < n; i++) {
            if (i > 0 && (n - i) % 3 == 0) b.append(',');
            b.append(s.charAt(i));
        }
        return (v < 0 ? "-" : "") + b;
    }

    /**
     * 入力欄の文字列を金額として読む。"¥1,500" "1500円" "1500" "１５００"(全角)を受け付ける。
     * 数字が無い・大きすぎる場合は -1。
     */
    public static long parse(String text) {
        if (text == null) return -1;
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '０' && c <= '９') c = (char) ('0' + (c - '０'));
            if (c >= '0' && c <= '9') digits.append(c);
            else if (c == ',' || c == '，' || c == '¥' || c == '￥' || c == '円' || c == ' ' || c == '　') continue;
            else return -1;
        }
        if (digits.length() == 0 || digits.length() > 10) return -1;
        return Long.parseLong(digits.toString());
    }
}
