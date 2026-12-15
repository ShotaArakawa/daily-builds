package com.shotaarakawa.stagesheet.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * ChordPro 形式([C]歌詞、{title:}、{soc}…)と、「コード行+歌詞行」のテキストを読む。
 * 対応ディレクティブ: title/t, subtitle/st/artist, key, tempo, capo, duration, comment/c/ci/cb/highlight,
 * start_of_chorus/soc, end_of_chorus/eoc, start_of_verse/sov, start_of_bridge/sob, chorus, start_of_tab/sot, end_of_tab/eot。
 * そのほかは無視する(読めない書式があっても落ちない)。
 */
public final class ChordPro {
    private ChordPro() {}

    /** 「Aメロ」「サビ」「Chorus 2:」のような見出しだけの行 */
    private static final Pattern SECTION_WORD = Pattern.compile(
            "^(イントロ|intro|aメロ|bメロ|cメロ|dメロ|サビ|大サビ|落ちサビ|ラスサビ|間奏|アウトロ|outro|エンディング|ending|"
                    + "verse|chorus|pre-chorus|prechorus|bridge|interlude|solo|ソロ|ブリッジ|プリコーラス)\\s*\\d*\\s*[:：]?$",
            Pattern.CASE_INSENSITIVE);

    public static Song parse(String text) {
        Song song = new Song();
        if (text == null) return song;
        String norm = text.replace("\r\n", "\n").replace('\r', '\n')
                .replace('［', '[').replace('］', ']').replace('｛', '{').replace('｝', '}').replace("﻿", "");
        List<String> lines = PlainChordText.convert(Arrays.asList(norm.split("\n", -1)));

        boolean chorus = false;
        boolean tab = false;
        for (String raw : lines) {
            String line = PlainChordText.stripTrailing(raw);
            String t = line.replace('　', ' ').trim();

            if (t.startsWith("{") && t.endsWith("}")) {
                String inner = t.substring(1, t.length() - 1).trim();
                int sep = indexOfSep(inner);
                String name = (sep < 0 ? inner : inner.substring(0, sep)).trim().toLowerCase(Locale.ROOT);
                String value = sep < 0 ? "" : inner.substring(sep + 1).trim();
                switch (name) {
                    case "title": case "t": song.title = value; break;
                    case "subtitle": case "st": if (song.artist.isEmpty()) song.artist = value; break;
                    case "artist": song.artist = value; break;
                    case "key": song.key = Chord.normalize(value); break;
                    case "tempo": song.tempo = digits(value); break;
                    case "capo": song.capo = Math.min(12, digits(value)); break;
                    case "duration": song.durationSec = Durations.parse(value); break;
                    case "comment": case "c": case "comment_italic": case "ci": case "comment_box": case "cb": case "highlight":
                        if (!value.isEmpty()) add(song, new Song.Line(Song.Kind.COMMENT, value, null, chorus));
                        break;
                    case "start_of_chorus": case "soc":
                        chorus = true;
                        add(song, new Song.Line(Song.Kind.SECTION, value.isEmpty() ? "サビ" : value, null, true));
                        break;
                    case "end_of_chorus": case "eoc": chorus = false; break;
                    case "start_of_verse": case "sov":
                        if (!value.isEmpty()) add(song, new Song.Line(Song.Kind.SECTION, value, null, false));
                        break;
                    case "start_of_bridge": case "sob":
                        add(song, new Song.Line(Song.Kind.SECTION, value.isEmpty() ? "ブリッジ" : value, null, false));
                        break;
                    case "chorus":
                        add(song, new Song.Line(Song.Kind.COMMENT, value.isEmpty() ? "サビくり返し" : value, null, false));
                        break;
                    case "start_of_tab": case "sot": tab = true; break;
                    case "end_of_tab": case "eot": tab = false; break;
                    default: break;
                }
                continue;
            }

            if (t.isEmpty()) {
                if (!song.lines.isEmpty() && last(song).kind != Song.Kind.BLANK) add(song, new Song.Line(Song.Kind.BLANK, "", null, chorus));
                continue;
            }
            if (t.startsWith("#")) continue;
            if (tab) { add(song, new Song.Line(Song.Kind.COMMENT, line, null, chorus)); continue; }

            String sec = sectionLabel(t);
            if (sec != null) { add(song, new Song.Line(Song.Kind.SECTION, sec, null, chorus)); continue; }

            add(song, new Song.Line(Song.Kind.LYRIC, "", segments(line), chorus));
        }
        while (!song.lines.isEmpty() && last(song).kind == Song.Kind.BLANK) song.lines.remove(song.lines.size() - 1);
        return song;
    }

    /** [C]夕焼けの[G]帰り道 → (C,夕焼けの)(G,帰り道)。閉じていない [ はそのまま文字として扱う */
    public static List<Song.Segment> segments(String line) {
        List<Song.Segment> out = new ArrayList<>();
        String chord = null;
        StringBuilder text = new StringBuilder();
        int i = 0;
        while (i < line.length()) {
            char c = line.charAt(i);
            if (c == '[') {
                int j = line.indexOf(']', i + 1);
                if (j > i) {
                    if (chord != null || text.length() > 0) out.add(new Song.Segment(chord, text.toString()));
                    String inner = line.substring(i + 1, j).trim();
                    chord = inner.isEmpty() ? null : Chord.normalize(inner);
                    text.setLength(0);
                    i = j + 1;
                    continue;
                }
            }
            text.append(c);
            i++;
        }
        if (chord != null || text.length() > 0) out.add(new Song.Segment(chord, text.toString()));
        return out;
    }

    /** 見出し行なら見出しの文字、違えば null。「【サビ】」「[Aメロ]」「Aメロ」「Chorus:」 */
    static String sectionLabel(String t) {
        if ((t.startsWith("【") && t.endsWith("】")) || (t.startsWith("[") && t.endsWith("]") && t.indexOf('[', 1) < 0)) {
            String inner = t.substring(1, t.length() - 1).trim();
            if (!inner.isEmpty() && !Chord.isChord(inner) && !Chord.isChordLineSymbol(inner) && !inner.equalsIgnoreCase("N.C.")) return inner;
            return null;
        }
        String n = Chord.normalize(t);
        if (SECTION_WORD.matcher(n).matches()) return n.replaceAll("[:：]$", "").trim();
        return null;
    }

    private static int indexOfSep(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ':' || c == '：' || c == ' ') return i;
        }
        return -1;
    }

    private static int digits(String s) {
        java.util.regex.Matcher m = Pattern.compile("\\d{1,4}").matcher(Chord.normalize(s));
        return m.find() ? Integer.parseInt(m.group()) : 0;
    }

    private static void add(Song s, Song.Line l) { s.lines.add(l); }

    private static Song.Line last(Song s) { return s.lines.get(s.lines.size() - 1); }
}
