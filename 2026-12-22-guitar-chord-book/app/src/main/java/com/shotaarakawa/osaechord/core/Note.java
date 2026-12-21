package com.shotaarakawa.osaechord.core;

/** 音名(ピッチクラス 0=C … 11=B)と MIDI ノート番号の変換。 */
public final class Note {
    private Note() {}

    private static final String[] SHARP = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
    private static final String[] FLAT = {"C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B"};
    private static final int[] NATURAL = {9, 11, 0, 2, 4, 5, 7}; // A B C D E F G

    public static int pc(int midi) { return ((midi % 12) + 12) % 12; }

    public static String name(int pc, boolean flats) { return (flats ? FLAT : SHARP)[pc(pc)]; }

    /** 例: 40 → "E2"(中央ハ = C4 = 60) */
    public static String nameWithOctave(int midi, boolean flats) {
        return name(midi, flats) + (Math.floorDiv(midi, 12) - 1);
    }

    /**
     * 文字列の先頭にある音名を読む。戻り値は {pc, 読んだ文字数}、読めなければ null。
     * 全角英字・♯♭・小文字も受け付ける("ｃ＃" "db" "B♭")。
     */
    public static int[] parsePrefix(String s) {
        if (s == null || s.isEmpty()) return null;
        char c = Character.toUpperCase(s.charAt(0));
        if (c < 'A' || c > 'G') return null;
        int pc = NATURAL[c - 'A'];
        int used = 1;
        while (used < s.length()) {
            char a = s.charAt(used);
            if (a == '#' || a == '♯') pc++;
            else if (a == 'b' || a == '♭') {
                // "Bb" はフラット、"Cb5" のような曖昧さはなく、"b" の直後が音程記号(5,9 など)でもフラット扱いでよい
                pc--;
            } else break;
            used++;
            if (used >= 3) break; // ダブルシャープ/フラットまで
        }
        return new int[] {pc(pc), used};
    }

    /** "C" "F#" "Bb" などをピッチクラスに。読めなければ -1。 */
    public static int parse(String s) {
        if (s == null) return -1;
        String t = Chord.normalizeWidth(s.trim());
        int[] r = parsePrefix(t);
        return r != null && r[1] == t.length() ? r[0] : -1;
    }
}
