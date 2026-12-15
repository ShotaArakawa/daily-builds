package com.shotaarakawa.stagesheet.ui;

import com.shotaarakawa.stagesheet.core.ChordPro;
import com.shotaarakawa.stagesheet.core.Display;
import com.shotaarakawa.stagesheet.core.Durations;
import com.shotaarakawa.stagesheet.core.Song;
import com.shotaarakawa.stagesheet.data.SongRow;

import java.util.ArrayList;
import java.util.List;

/** 曲の保存用データづくりと一覧の表示文字。 */
final class Songs {
    private Songs() {}

    /** 本文から曲を作る。曲名は {title:} → ファイル名など → 最初の歌詞行 → 「無題」 */
    static SongRow fromText(String body, String fallbackTitle) {
        Song s = ChordPro.parse(body);
        SongRow r = new SongRow();
        r.body = body;
        r.title = firstNonEmpty(s.title, fallbackTitle, firstLyric(s), "無題");
        r.artist = s.artist;
        return r;
    }

    static String firstLyric(Song s) {
        for (Song.Line l : s.lines) {
            if (l.kind != Song.Kind.LYRIC) continue;
            String t = l.lyric().trim();
            if (!t.isEmpty()) return t.length() > 40 ? t.substring(0, 40) : t;
        }
        return "";
    }

    static String firstNonEmpty(String... v) {
        for (String s : v) if (s != null && !s.trim().isEmpty()) return s.trim();
        return "";
    }

    /** 一覧の2行目: アーティスト・キー・テンポ・長さ */
    static String subtitle(SongRow r) {
        Song s = ChordPro.parse(r.body);
        Display d = new Display(s, r.transpose, r.capo < 0 ? s.capo : r.capo);
        List<String> parts = new ArrayList<>();
        if (!r.artist.isEmpty()) parts.add(r.artist);
        if (!d.soundingKey().isEmpty()) parts.add("キー " + d.soundingKey() + (d.stageCapo > 0 ? "(カポ" + d.stageCapo + ")" : ""));
        if (s.tempo > 0) parts.add("♩=" + s.tempo);
        if (s.durationSec > 0) parts.add(Durations.format(s.durationSec));
        return String.join("・", parts);
    }
}
