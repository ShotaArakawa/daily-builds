package com.shotaarakawa.osaechord.core;

import java.util.HashMap;
import java.util.Map;

/**
 * 教本に載っている定番の形(レギュラーチューニングのギターのみ)。
 * 自動探索で見つかった形がこれと一致したら点数を下げて上位に出す(「見慣れた C」が 1 番目に来るように)。
 */
final class KnownShapes {
    private KnownShapes() {}

    static final double OPEN_BONUS = 2.5;
    static final double BARRE_BONUS = 3.0;

    private static final Map<String, String[]> OPEN = new HashMap<>();
    /** ルートが 6 弦にある形(E 型)/5 弦にある形(A 型)。数字はルートのフレットからの相対、"x" は鳴らさない */
    private static final Map<String, String[]> E_FORM = new HashMap<>();
    private static final Map<String, String[]> A_FORM = new HashMap<>();

    private static void open(String chord, String... codes) { OPEN.put(chord, codes); }

    static {
        open("C", "x32010"); open("D", "xx0232"); open("E", "022100"); open("G", "320003", "320033"); open("A", "x02220");
        open("Am", "x02210"); open("Em", "022000"); open("Dm", "xx0231");
        open("A7", "x02020"); open("E7", "020100"); open("D7", "xx0212"); open("G7", "320001"); open("C7", "x32310");
        open("B7", "x21202");
        open("Am7", "x02010"); open("Em7", "020000", "022030"); open("Dm7", "xx0211");
        open("CM7", "x32000"); open("FM7", "xx3210"); open("DM7", "xx0222"); open("AM7", "x02120"); open("GM7", "320002");
        open("EM7", "021100");
        open("Asus4", "x02230"); open("Dsus4", "xx0233"); open("Esus4", "022200");
        open("Asus2", "x02200"); open("Dsus2", "xx0230");
        open("Cadd9", "x32030"); open("Gadd9", "300203");
        open("A7sus4", "x02030"); open("E7sus4", "020200"); open("D7sus4", "xx0213");
        open("Am6", "x02212"); open("C6", "x32210"); open("A6", "x02222"); open("E6", "022120");
        open("E5", "022xxx"); open("A5", "x022xx"); open("D5", "xx023x");
        open("Edim", "012320"); open("Ddim7", "xx0101"); open("Bm7(b5)", "x2323x"); open("Em7(b5)", "010030");
        open("Caug", "x32110"); open("Eaug", "032110");

        E_FORM.put("maj", new String[] {"022100"}); E_FORM.put("min", new String[] {"022000"});
        E_FORM.put("7", new String[] {"020100"}); E_FORM.put("m7", new String[] {"020000"});
        E_FORM.put("sus4", new String[] {"022200"}); E_FORM.put("7sus4", new String[] {"020200"});
        E_FORM.put("M7", new String[] {"0x110x"}); E_FORM.put("5", new String[] {"022xxx"});
        E_FORM.put("m7b5", new String[] {"0x00(-1)x"}); E_FORM.put("dim7", new String[] {"0x(-1)0(-1)x"});

        A_FORM.put("maj", new String[] {"x02220"}); A_FORM.put("min", new String[] {"x02210"});
        A_FORM.put("7", new String[] {"x02020"}); A_FORM.put("m7", new String[] {"x02010"});
        A_FORM.put("M7", new String[] {"x02120"}); A_FORM.put("sus4", new String[] {"x02230"});
        A_FORM.put("7sus4", new String[] {"x02030"}); A_FORM.put("m7b5", new String[] {"x0101x"});
        A_FORM.put("dim7", new String[] {"x0121x"}); A_FORM.put("6", new String[] {"x02222"});
        A_FORM.put("9", new String[] {"x0(-1)000"}); A_FORM.put("5", new String[] {"x022xx"});
    }

    /** 相対表記("0x00(-1)x")をルートのフレット r だけずらした絶対フレットに */
    private static int[] shift(String rel, int r) {
        int[] f = new int[6];
        int k = 0;
        for (int i = 0; i < rel.length() && k < 6; i++) {
            char c = rel.charAt(i);
            if (c == 'x') f[k++] = -1;
            else if (c == '(') {
                int end = rel.indexOf(')', i);
                f[k++] = r + Integer.parseInt(rel.substring(i + 1, end));
                i = end;
            } else f[k++] = r + (c - '0');
        }
        return f;
    }

    /** 定番の形ならボーナス(点数から引く値)を返す。違えば 0 */
    static double bonus(Chord chord, Tuning t, int[] frets) {
        if (t != Tuning.GUITAR || chord.isSlash()) return 0;
        String code = codeOf(frets);
        String[] open = OPEN.get(chord.withFlats(false).name());
        if (open == null) open = OPEN.get(chord.withFlats(true).name());
        if (open != null) for (String o : open) if (o.equals(code)) return OPEN_BONUS;
        int re = Note.pc(chord.root - 4), ra = Note.pc(chord.root - 9);
        if (matches(E_FORM.get(chord.type.id), re, frets) || matches(E_FORM.get(chord.type.id), re + 12, frets)) return BARRE_BONUS;
        if (matches(A_FORM.get(chord.type.id), ra, frets) || matches(A_FORM.get(chord.type.id), ra + 12, frets)) return BARRE_BONUS;
        return 0;
    }

    private static boolean matches(String[] forms, int r, int[] frets) {
        if (forms == null || r < 1) return false;
        for (String rel : forms) {
            int[] f = shift(rel, r);
            boolean ok = true;
            for (int i = 0; i < 6 && ok; i++) ok = f[i] == frets[i];
            if (ok) return true;
        }
        return false;
    }

    private static String codeOf(int[] frets) {
        StringBuilder b = new StringBuilder();
        for (int f : frets) b.append(f < 0 ? "x" : f >= 10 ? "(" + f + ")" : String.valueOf(f));
        return b.toString();
    }
}
