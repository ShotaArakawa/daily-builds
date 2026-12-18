package com.shotaarakawa.mimicopi.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 最近開いた曲(新しい順・重複なし・最大 MAX 件)。保存はタブ区切りのテキスト。 */
public final class Recents {
    public static final int MAX = 50;

    public static final class Item {
        public final String uri;
        public final String title;
        public final long durationMs;

        public Item(String uri, String title, long durationMs) {
            this.uri = uri;
            this.title = title == null || title.isEmpty() ? "(名前なし)" : title;
            this.durationMs = Math.max(0, durationMs);
        }
    }

    private final List<Item> items = new ArrayList<>();

    public List<Item> items() { return Collections.unmodifiableList(items); }

    public int size() { return items.size(); }

    /** 先頭に追加(同じ URI があれば移動し、長さが 0 なら前の長さを引き継ぐ)。 */
    public void touch(Item item) {
        long dur = item.durationMs;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).uri.equals(item.uri)) {
                if (dur == 0) dur = items.get(i).durationMs;
                items.remove(i);
                break;
            }
        }
        items.add(0, new Item(item.uri, item.title, dur));
        while (items.size() > MAX) items.remove(items.size() - 1);
    }

    public void remove(String uri) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).uri.equals(uri)) { items.remove(i); return; }
        }
    }

    public String encode() {
        StringBuilder b = new StringBuilder();
        for (Item it : items) {
            b.append(SongState.escape(it.uri).replace("\t", "%09")).append('\t')
                    .append(SongState.escape(it.title).replace("\t", "%09")).append('\t')
                    .append(it.durationMs).append('\n');
        }
        return b.toString();
    }

    public static Recents decode(String text) {
        Recents r = new Recents();
        if (text == null) return r;
        for (String line : text.split("\n")) {
            String[] p = line.split("\t", -1);
            if (p.length < 2 || p[0].isEmpty()) continue;
            long d = 0;
            if (p.length >= 3) {
                try { d = Long.parseLong(p[2].trim()); } catch (NumberFormatException ignored) { d = 0; }
            }
            Item it = new Item(SongState.unescape(p[0]), SongState.unescape(p[1]), d);
            if (r.items.size() < MAX) r.items.add(it);
        }
        return r;
    }

    /** ファイル名から表示用タイトル(拡張子を落とす)。 */
    public static String titleFromFileName(String name) {
        if (name == null) return "";
        String n = name.trim();
        int slash = Math.max(n.lastIndexOf('/'), n.lastIndexOf('\\'));
        if (slash >= 0) n = n.substring(slash + 1);
        int dot = n.lastIndexOf('.');
        if (dot > 0 && n.length() - dot <= 5) n = n.substring(0, dot);
        return n;
    }
}
