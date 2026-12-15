package com.shotaarakawa.stagesheet.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 「コード行の下に歌詞行」というよくあるテキスト譜を ChordPro のインライン形式([C]歌詞)に変える。
 * 位置合わせは等幅エディタの見た目(全角=2文字分)で行う。
 *
 * <pre>
 * C       G
 * 夕焼けの 帰り道   →   [C]夕焼けの [G]帰り道
 * </pre>
 */
public final class PlainChordText {
    private PlainChordText() {}

    /** 位置(表示幅)とコード */
    static final class Pos {
        final int col;
        final String chord;
        Pos(int col, String chord) { this.col = col; this.chord = chord; }
    }

    public static List<String> convert(List<String> lines) {
        List<String> out = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (!isChordLine(line)) { out.add(line); continue; }
            String next = i + 1 < lines.size() ? lines.get(i + 1) : null;
            if (next != null && !next.trim().isEmpty() && !isChordLine(next) && !isMarkup(next)) {
                out.add(merge(line, next));
                i++;
            } else {
                out.add(chordsOnly(line));
            }
        }
        return out;
    }

    /** すべての語がコード(か小節線などの記号)で、コードが1つ以上ある行 */
    public static boolean isChordLine(String line) {
        if (line == null || isMarkup(line)) return false;
        String t = line.replace('　', ' ').trim();
        if (t.isEmpty()) return false;
        int chords = 0;
        for (String tok : t.split("\\s+")) {
            if (Chord.isChord(tok)) chords++;
            else if (!Chord.isChordLineSymbol(tok)) return false;
        }
        return chords > 0;
    }

    /** すでに ChordPro の書式([ ] や { })が入っている行・見出し行は触らない */
    static boolean isMarkup(String line) {
        return line.indexOf('[') >= 0 || line.indexOf('{') >= 0 || line.indexOf('【') >= 0;
    }

    static List<Pos> positions(String chordLine) {
        List<Pos> out = new ArrayList<>();
        int col = 0;
        int i = 0;
        String s = chordLine;
        while (i < s.length()) {
            int cp = s.codePointAt(i);
            if (cp == ' ' || cp == '　' || cp == '\t') {
                col += TextWidth.of(cp);
                i += Character.charCount(cp);
                continue;
            }
            int start = col;
            int j = i;
            StringBuilder tok = new StringBuilder();
            while (j < s.length()) {
                int c2 = s.codePointAt(j);
                if (c2 == ' ' || c2 == '　' || c2 == '\t') break;
                tok.appendCodePoint(c2);
                col += TextWidth.of(c2);
                j += Character.charCount(c2);
            }
            String t = tok.toString();
            if (Chord.isChord(t)) out.add(new Pos(start, Chord.normalize(t)));
            else if (Chord.normalize(t).equalsIgnoreCase("N.C.") || Chord.normalize(t).equalsIgnoreCase("NC")) out.add(new Pos(start, "N.C."));
            i = j;
        }
        return out;
    }

    static String merge(String chordLine, String lyric) {
        List<Pos> pos = positions(chordLine);
        StringBuilder b = new StringBuilder(stripTrailing(lyric));
        for (int k = pos.size() - 1; k >= 0; k--) {
            Pos p = pos.get(k);
            String cur = b.toString();
            int idx = TextWidth.indexAtColumn(cur, p.col);
            if (idx < 0) {
                int pad = p.col - TextWidth.of(cur);
                for (int n = 0; n < pad; n++) b.append(' ');
                b.append('[').append(p.chord).append(']');
            } else {
                b.insert(idx, "[" + p.chord + "]");
            }
        }
        return b.toString();
    }

    static String chordsOnly(String chordLine) {
        StringBuilder b = new StringBuilder();
        for (Pos p : positions(chordLine)) {
            if (b.length() > 0) b.append(' ');
            b.append('[').append(p.chord).append(']');
        }
        return b.toString();
    }

    static String stripTrailing(String s) {
        int e = s.length();
        while (e > 0 && (s.charAt(e - 1) == ' ' || s.charAt(e - 1) == '\t' || s.charAt(e - 1) == '　')) e--;
        return s.substring(0, e);
    }
}
