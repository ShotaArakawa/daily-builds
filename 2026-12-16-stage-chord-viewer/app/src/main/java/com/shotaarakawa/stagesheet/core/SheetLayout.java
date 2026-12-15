package com.shotaarakawa.stagesheet.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 1曲を画面幅に合わせて並べる(コードは歌詞のその文字の真上)。
 * 文字幅は Measurer で受け取るので、Android では Paint.measureText、テストでは固定幅で計算できる。
 * コードが歌詞より長いときは歌詞の間をあけて重ならないようにする。長い行は区切りで折り返す。
 */
public final class SheetLayout {
    private SheetLayout() {}

    public interface Measurer {
        float chord(String s);
        float lyric(String s);
    }

    public static final class Run {
        public final float x;
        public final String text;
        Run(float x, String text) { this.x = x; this.text = text; }
    }

    public static final class Row {
        public final Song.Kind kind;
        public final boolean chorus;
        public final List<Run> chords = new ArrayList<>();
        public final List<Run> lyrics = new ArrayList<>();
        Row(Song.Kind kind, boolean chorus) { this.kind = kind; this.chorus = chorus; }

        public boolean hasChords() { return !chords.isEmpty(); }

        public boolean hasLyrics() {
            for (Run r : lyrics) if (!r.text.trim().isEmpty()) return true;
            return false;
        }

        /** 行の右端 */
        public float right(Measurer m) {
            float r = 0;
            for (Run c : chords) r = Math.max(r, c.x + m.chord(c.text));
            for (Run l : lyrics) r = Math.max(r, l.x + m.lyric(l.text));
            return r;
        }
    }

    public static List<Row> layout(Song song, Display display, Measurer m, float maxWidth, float chordGap) {
        List<Row> rows = new ArrayList<>();
        for (Song.Line line : song.lines) {
            switch (line.kind) {
                case BLANK:
                    rows.add(new Row(Song.Kind.BLANK, line.chorus));
                    break;
                case SECTION:
                case COMMENT:
                    wrapText(rows, line.kind, line.chorus, line.text, m, maxWidth);
                    break;
                default:
                    layoutLyric(rows, line, display, m, maxWidth, chordGap);
            }
        }
        return rows;
    }

    private static void wrapText(List<Row> rows, Song.Kind kind, boolean chorus, String text, Measurer m, float maxWidth) {
        String rest = text;
        do {
            Row r = new Row(kind, chorus);
            int n = fit(rest, m, maxWidth);
            r.lyrics.add(new Run(0, rest.substring(0, n)));
            rows.add(r);
            rest = rest.substring(n);
        } while (!rest.isEmpty());
    }

    private static void layoutLyric(List<Row> rows, Song.Line line, Display display, Measurer m, float maxWidth, float gap) {
        Row row = new Row(Song.Kind.LYRIC, line.chorus);
        rows.add(row);
        float x = 0;
        for (Song.Segment seg : line.segments) {
            String chord = seg.chord == null ? null : (display == null ? seg.chord : display.chord(seg.chord));
            float cw = chord == null ? 0 : m.chord(chord) + gap;
            String text = seg.text;
            float tw = m.lyric(text);
            float need = Math.max(cw, tw);

            // 入りきらなければ次の行へ(行頭の空白は落とす)
            if (x > 0 && x + Math.min(need, maxWidth) > maxWidth) {
                row = new Row(Song.Kind.LYRIC, line.chorus);
                rows.add(row);
                x = 0;
                text = trimLeading(text);
                tw = m.lyric(text);
                need = Math.max(cw, tw);
            }

            if (chord != null) row.chords.add(new Run(x, chord));
            if (tw <= maxWidth - x) {
                if (!text.isEmpty()) row.lyrics.add(new Run(x, text));
                x += need;
                continue;
            }
            // 1行に入らない長い歌詞は文字単位で折り返す
            String rest = text;
            while (!rest.isEmpty()) {
                int n = fit(rest, m, maxWidth - x);
                row.lyrics.add(new Run(x, rest.substring(0, n)));
                float used = m.lyric(rest.substring(0, n));
                rest = rest.substring(n);
                if (rest.isEmpty()) {
                    x += used;
                } else {
                    row = new Row(Song.Kind.LYRIC, line.chorus);
                    rows.add(row);
                    x = 0;
                    rest = trimLeading(rest);
                }
            }
        }
    }

    /** 幅 width に入る文字数(サロゲートペアは分けない。最低1文字) */
    static int fit(String s, Measurer m, float width) {
        int n = 0;
        while (n < s.length()) {
            int next = n + Character.charCount(s.codePointAt(n));
            if (n > 0 && m.lyric(s.substring(0, next)) > width) break;
            n = next;
        }
        return n;
    }

    private static String trimLeading(String s) {
        int i = 0;
        while (i < s.length() && (s.charAt(i) == ' ' || s.charAt(i) == '　')) i++;
        return s.substring(i);
    }
}
