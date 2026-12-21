package com.shotaarakawa.osaechord.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** お気に入りの押さえ方(調弦・コード名・形)。保存は 1 行 1 件のテキスト("guitar|Cadd9|x32030")。 */
public final class Favorites {
    public static final class Item {
        public final String tuningId;
        public final String chordName;
        public final String code;

        public Item(String tuningId, String chordName, String code) {
            this.tuningId = tuningId;
            this.chordName = chordName;
            this.code = code;
        }

        String key() { return tuningId + "|" + chordName + "|" + code; }

        @Override public boolean equals(Object o) { return o instanceof Item && ((Item) o).key().equals(key()); }

        @Override public int hashCode() { return key().hashCode(); }
    }

    private final List<Item> items = new ArrayList<>();

    public List<Item> items() { return Collections.unmodifiableList(items); }

    public int size() { return items.size(); }

    public boolean contains(Item it) { return items.contains(it); }

    /** 先頭に追加。limit を超えるなら追加せず false(無料版の上限) */
    public boolean add(Item it, int limit) {
        if (items.contains(it)) return true;
        if (limit > 0 && items.size() >= limit) return false;
        items.add(0, it);
        return true;
    }

    public void remove(Item it) { items.remove(it); }

    /** 追加済みなら外す、なければ追加。戻り値は追加後に含まれているか(上限なら false) */
    public boolean toggle(Item it, int limit) {
        if (items.contains(it)) { items.remove(it); return false; }
        return add(it, limit);
    }

    public String encode() {
        StringBuilder b = new StringBuilder();
        for (Item it : items) {
            if (b.length() > 0) b.append('\n');
            b.append(it.key());
        }
        return b.toString();
    }

    public static Favorites decode(String s) {
        Favorites f = new Favorites();
        if (s == null) return f;
        for (String line : s.split("\n")) {
            String[] p = line.split("\\|", -1);
            if (p.length != 3 || p[0].isEmpty() || p[1].isEmpty() || p[2].isEmpty()) continue;
            Item it = new Item(p[0], p[1], p[2]);
            if (!f.items.contains(it)) f.items.add(it);
        }
        return f;
    }
}
