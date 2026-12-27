package com.shotaarakawa.onteidrill.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 自分で作るメニュー(Pro)の入力を読む。2 通りの書き方を受け付ける:
 *  - ドレミ(移動ド): 「ドレミファソ」「ド ミ ソ 高いド」「ソ, ド」(「,」= 1 つ下のオクターブ、「'」「↑」= 1 つ上)
 *  - 半音の数: 「0 2 4 5 7」「0,4,7,12」
 * 全角・空白・「・」「-」区切りに対応。読めなければ null。
 */
public final class PatternParser {
    private PatternParser() {}

    public static final int MAX_NOTES = 24;

    public static int[] parse(String text) {
        if (text == null) return null;
        String s = normalize(text);
        if (s.isEmpty()) return null;
        int[] r = s.matches("[-0-9 ,]+") ? parseNumbers(s) : parseDoremi(s);
        if (r == null || r.length == 0 || r.length > MAX_NOTES) return null;
        for (int v : r) if (v < -12 || v > 24) return null;
        return r;
    }

    private static String normalize(String text) {
        StringBuilder b = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c >= '！' && c <= '～') c = (char) (c - 0xFEE0);
            else if (c == '　' || c == '・' || c == '、') c = ' ';
            else if (c == '♯') c = '#';
            else if (c == '♭') c = 'b';
            else if (c == '’' || c == '′') c = '\'';
            else if (c == 'ー' || c == '−' || c == '‐') c = '-';
            b.append(c);
        }
        return b.toString().trim();
    }

    private static int[] parseNumbers(String s) {
        List<Integer> out = new ArrayList<>();
        for (String tok : s.split("[ ,]+")) {
            if (tok.isEmpty()) continue;
            try {
                out.add(Integer.parseInt(tok));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return toArray(out);
    }

    private static final String[] NAMES = {"ファ", "ド", "レ", "ミ", "ソ", "ラ", "シ"};
    private static final int[] NAME_PC = {5, 0, 2, 4, 7, 9, 11};

    private static int[] parseDoremi(String s) {
        List<Integer> out = new ArrayList<>();
        int i = 0;
        int n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (c == ' ' || c == '-') { i++; continue; }
            int octave = 0;
            if (s.startsWith("高い", i)) { octave = 1; i += 2; }
            else if (s.startsWith("低い", i)) { octave = -1; i += 2; }
            int pc = -1;
            for (int k = 0; k < NAMES.length; k++) {
                if (s.startsWith(NAMES[k], i)) {
                    pc = NAME_PC[k];
                    i += NAMES[k].length();
                    break;
                }
            }
            if (pc < 0) return null;
            while (i < n) {
                char m = s.charAt(i);
                if (m == '#') pc++;
                else if (m == 'b') pc--;
                else if (m == '\'' || m == '↑') octave++;
                else if (m == ',' || m == '↓') octave--;
                else break;
                i++;
            }
            out.add(pc + 12 * octave);
        }
        return toArray(out);
    }

    private static int[] toArray(List<Integer> l) {
        int[] a = new int[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = l.get(i);
        return a;
    }

    /** 入力から「自分のメニュー」を作る(各 1 拍・最後 2 拍)。 */
    public static Exercise toExercise(int[] steps) {
        return Exercise.even("custom", "自分のメニュー", "入力した並びで練習", steps, 1, steps.length == 1 ? 4 : 2, false);
    }
}
