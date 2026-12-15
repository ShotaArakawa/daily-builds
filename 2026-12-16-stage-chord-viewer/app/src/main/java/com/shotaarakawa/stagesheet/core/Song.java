package com.shotaarakawa.stagesheet.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 読み込んだ1曲(タイトル・キー・テンポ・長さ・行)。 */
public final class Song {
    public String title = "";
    public String artist = "";
    public String key = "";
    /** BPM。0 = 不明 */
    public int tempo;
    /** 書かれているカポ位置。0 = なし */
    public int capo;
    /** 曲の長さ(秒)。0 = 不明 */
    public int durationSec;
    public final List<Line> lines = new ArrayList<>();

    public enum Kind { LYRIC, SECTION, COMMENT, BLANK }

    /** コード(なしなら null)と、その下に歌う歌詞 */
    public static final class Segment {
        public final String chord;
        public final String text;

        public Segment(String chord, String text) {
            this.chord = chord;
            this.text = text == null ? "" : text;
        }
    }

    public static final class Line {
        public final Kind kind;
        /** SECTION / COMMENT の文字 */
        public final String text;
        public final List<Segment> segments;
        /** サビの中か(左に線を引く) */
        public final boolean chorus;

        public Line(Kind kind, String text, List<Segment> segments, boolean chorus) {
            this.kind = kind;
            this.text = text == null ? "" : text;
            this.segments = segments == null ? Collections.<Segment>emptyList() : segments;
            this.chorus = chorus;
        }

        public boolean hasChords() {
            for (Segment s : segments) if (s.chord != null) return true;
            return false;
        }

        /** 歌詞だけをつなげた文字列 */
        public String lyric() {
            StringBuilder b = new StringBuilder();
            for (Segment s : segments) b.append(s.text);
            return b.toString();
        }
    }

    /** 最初に出てくるコード(キー未指定のときの推定に使う) */
    public String firstChord() {
        for (Line l : lines) for (Segment s : l.segments) if (s.chord != null && Chord.isChord(s.chord)) return s.chord;
        return "";
    }

    /** キー。{key:} がなければ最初のコードから推定 */
    public String effectiveKey() {
        if (!key.isEmpty()) return key;
        String c = firstChord();
        if (c.isEmpty()) return "";
        int r = Chord.keyRoot(c);
        boolean minor = Chord.isMinorKey(c);
        boolean flat = Chord.normalize(c).length() > 1 && Chord.normalize(c).charAt(1) == 'b';
        return Chord.noteName(r, flat) + (minor ? "m" : "");
    }

    /**
     * {title:} のないテキストで、1行目(コードなし)が曲名そのものなら譜面からは外す(見出しと二重に出さない)。
     * 外したら true
     */
    public boolean dropTitleLine(String songTitle) {
        if (songTitle == null || songTitle.trim().isEmpty() || lines.isEmpty()) return false;
        Line first = lines.get(0);
        if (first.kind != Kind.LYRIC || first.hasChords() || !first.lyric().trim().equals(songTitle.trim())) return false;
        lines.remove(0);
        while (!lines.isEmpty() && lines.get(0).kind == Kind.BLANK) lines.remove(0);
        return true;
    }

    public int lyricLineCount() {
        int n = 0;
        for (Line l : lines) if (l.kind == Kind.LYRIC) n++;
        return n;
    }
}
