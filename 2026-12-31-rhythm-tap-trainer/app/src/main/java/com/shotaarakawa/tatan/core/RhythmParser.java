package com.shotaarakawa.tatan.core;

import java.util.ArrayList;
import java.util.List;

/**
 * リズムの記法を読む。
 * <ul>
 *   <li>小節は「|」で区切る。拍はスペースで区切る(1 小節の拍数 = 最初の小節の拍のかたまりの数)</li>
 *   <li>1 拍のかたまりの文字数 = その拍の分割数。「x」= 叩く、「-」= 休み(伸ばし)</li>
 *   <li>例: 「x x x x」= 4 分 / 「xx xx xx xx」= 8 分 / 「-x -x -x -x」= 裏拍 / 「xxx xxx」= 3 連 / 「x--x x--x」= タッカ</li>
 * </ul>
 * 全角(|・スペース・x・ー)も受け付ける。
 */
public final class RhythmParser {
    private RhythmParser() {}

    public static final int MAX_BEATS_PER_BAR = 8;
    public static final int MAX_BARS = 4;
    public static final int MAX_DIVISION = 8;

    public static Rhythm parse(String text) {
        return parse("custom", "自分のリズム", "", text, 3, false);
    }

    public static Rhythm parse(String id, String name, String hint, String text, int level, boolean free) {
        if (text == null) throw new IllegalArgumentException("リズムが空です");
        String s = normalize(text);
        if (s.isEmpty()) throw new IllegalArgumentException("リズムが空です");
        String[] barTexts = s.split("\\|", -1);
        List<String[]> bars = new ArrayList<>();
        for (String b : barTexts) {
            String t = b.trim();
            if (t.isEmpty()) continue; // 「x x x x |」のような末尾の区切りは許す
            bars.add(t.split(" +"));
        }
        if (bars.isEmpty()) throw new IllegalArgumentException("リズムが空です");
        if (bars.size() > MAX_BARS) throw new IllegalArgumentException("小節は " + MAX_BARS + " つまでです");
        int bpb = bars.get(0).length;
        if (bpb > MAX_BEATS_PER_BAR) throw new IllegalArgumentException("1 小節は " + MAX_BEATS_PER_BAR + " 拍までです");
        List<Double> on = new ArrayList<>();
        List<Boolean> onBeat = new ArrayList<>();
        int[] divs = new int[bpb * bars.size()];
        for (int bi = 0; bi < bars.size(); bi++) {
            String[] beats = bars.get(bi);
            if (beats.length != bpb) {
                throw new IllegalArgumentException((bi + 1) + " 小節目の拍の数(" + beats.length + ")が 1 小節目(" + bpb + ")と違います");
            }
            for (int k = 0; k < bpb; k++) {
                String g = beats[k];
                int n = g.length();
                if (n > MAX_DIVISION) throw new IllegalArgumentException("1 拍は " + MAX_DIVISION + " つまでに分けられます(「" + g + "」)");
                divs[bi * bpb + k] = n;
                for (int j = 0; j < n; j++) {
                    char c = g.charAt(j);
                    if (c == 'x') {
                        on.add(bi * bpb + k + (double) j / n);
                        onBeat.add(j == 0);
                    } else if (c != '-') {
                        throw new IllegalArgumentException("使えない文字「" + c + "」があります(x = 叩く、- = 休み)");
                    }
                }
            }
        }
        if (on.isEmpty()) throw new IllegalArgumentException("叩く音(x)がありません");
        double[] o = new double[on.size()];
        boolean[] ob = new boolean[on.size()];
        for (int i = 0; i < o.length; i++) {
            o[i] = on.get(i);
            ob[i] = onBeat.get(i);
        }
        return new Rhythm(id, name, hint, text.trim(), bpb, bars.size(), o, ob, divs, level, free);
    }

    /** 全角・似た記号を半角の x / - / | / スペースにそろえる */
    static String normalize(String text) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case 'X': case 'x': case 'ｘ': case 'Ｘ': case 'o': case 'O': case '○': case '●': case '×':
                    b.append('x');
                    break;
                case '-': case '－': case 'ー': case '―': case '_': case '.': case '・': case '＿':
                    b.append('-');
                    break;
                case '|': case '｜': case '/': case '／':
                    b.append('|');
                    break;
                case ' ': case '　': case '\t': case '\n': case '\r': case ',': case '、':
                    b.append(' ');
                    break;
                default:
                    b.append(c);
            }
        }
        return b.toString().trim();
    }
}
