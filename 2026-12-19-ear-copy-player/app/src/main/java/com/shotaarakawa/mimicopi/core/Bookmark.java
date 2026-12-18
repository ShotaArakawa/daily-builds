package com.shotaarakawa.mimicopi.core;

/**
 * 区間ブックマーク(例: 「サビ」1:02.3〜1:24.8)。タップするとその区間でループする。
 * end が Loop.UNSET のものは「位置だけ」のしおり(タップでそこへ飛ぶ)。
 */
public final class Bookmark {
    public final String name;
    public final long start;
    public final long end;

    public Bookmark(String name, long start, long end) {
        this.name = name == null || name.trim().isEmpty() ? "区間" : name.trim();
        this.start = Math.max(0, start);
        this.end = end >= 0 && end - this.start >= Loop.MIN_LENGTH_MS ? end : Loop.UNSET;
    }

    public boolean isRange() { return end >= 0; }

    public Loop toLoop() {
        return isRange() ? new Loop(start, end, true) : Loop.NONE;
    }

    public Bookmark renamed(String newName) { return new Bookmark(newName, start, end); }

    /** 一覧での表示: 「サビ 1:02.3〜1:24.8」 */
    public String label() {
        String t = TimeFormat.withTenths(start);
        if (isRange()) t += "〜" + TimeFormat.withTenths(end);
        return name + "  " + t;
    }

    /** よく使う名前(新規作成のときの候補)。 */
    public static final String[] NAME_SUGGESTIONS = {"イントロ", "Aメロ", "Bメロ", "サビ", "間奏", "ソロ", "Cメロ", "大サビ", "アウトロ"};

    /** 既存の数から次の候補名(Aメロ→Bメロ→サビ…)。候補を使い切ったら「区間 n」。 */
    public static String suggestName(int existingCount) {
        if (existingCount >= 0 && existingCount < NAME_SUGGESTIONS.length) return NAME_SUGGESTIONS[existingCount];
        return "区間 " + (existingCount + 1);
    }

    @Override public boolean equals(Object o) {
        if (!(o instanceof Bookmark)) return false;
        Bookmark b = (Bookmark) o;
        return b.name.equals(name) && b.start == start && b.end == end;
    }

    @Override public int hashCode() { return name.hashCode() * 31 + (int) (start ^ end); }
}
