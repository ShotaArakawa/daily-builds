package com.shotaarakawa.rokuon.core;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** テイクの一覧(新しい順)。保存形式はテキスト 1 行 1 テイク。 */
public final class TakeList {
    private final List<Take> takes = new ArrayList<>();

    public static TakeList parse(String text) {
        TakeList l = new TakeList();
        if (text == null) return l;
        for (String line : text.split("\n")) {
            if (line.trim().isEmpty()) continue;
            try { l.takes.add(Take.fromLine(line)); } catch (RuntimeException ignored) { /* 壊れた行は飛ばす */ }
        }
        l.sort();
        return l;
    }

    public String serialize() {
        StringBuilder b = new StringBuilder();
        for (Take t : takes) b.append(t.toLine()).append('\n');
        return b.toString();
    }

    public List<Take> all() { return Collections.unmodifiableList(takes); }
    public int size() { return takes.size(); }

    public void add(Take t) { takes.add(t); sort(); }

    public boolean remove(String file) { return takes.removeIf(t -> t.file.equals(file)); }

    public Take find(String file) {
        for (Take t : takes) if (t.file.equals(file)) return t;
        return null;
    }

    private void sort() { takes.sort(Comparator.comparing((Take t) -> t.createdAt).reversed()); }

    /** その日の何本目か(新しいテイクの番号。曲名があれば曲ごとに数える) */
    public int nextNumber(LocalDate day, String song) {
        String s = song == null ? "" : song.trim();
        int n = 0;
        for (Take t : takes) if (t.day().equals(day) && t.song.trim().equals(s)) n++;
        return n + 1;
    }

    /** 曲名で絞り込み(null か空なら全部)、★だけにすることも */
    public List<Take> filter(String song, boolean starredOnly) {
        List<Take> out = new ArrayList<>();
        for (Take t : takes) {
            if (song != null && !song.isEmpty() && !t.song.equals(song)) continue;
            if (starredOnly && t.stars == 0) continue;
            out.add(t);
        }
        return out;
    }

    /** 日付ごとのまとまり(新しい日から) */
    public static Map<LocalDate, List<Take>> byDay(List<Take> list) {
        Map<LocalDate, List<Take>> m = new LinkedHashMap<>();
        for (Take t : list) m.computeIfAbsent(t.day(), d -> new ArrayList<>()).add(t);
        return m;
    }

    /** 使ったことのある曲名(最近使った順) */
    public List<String> songs() {
        LinkedHashSet<String> s = new LinkedHashSet<>();
        for (Take t : takes) if (!t.song.isEmpty()) s.add(t.song);
        return new ArrayList<>(s);
    }

    /** 同じ曲の 1 つ前のテイク(聴き比べ用) */
    public Take previousOfSameSong(Take t) {
        boolean seen = false;
        for (Take x : takes) {
            if (x == t) { seen = true; continue; }
            if (seen && x.song.equals(t.song)) return x;
        }
        return null;
    }
}
