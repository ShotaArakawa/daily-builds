package com.shotaarakawa.osaechord.core;

/** 無料版と Pro 版の線引き(課金を入れたときに使う。v0.1 は全員 Pro 扱い)。 */
public final class Plan {
    private Plan() {}

    public static final String PRICE_LABEL = "¥360";
    /** 無料版のお気に入り上限 */
    public static final int FREE_FAVORITES = 12;
    /** 一覧に出す押さえ方の数 */
    public static final int VOICINGS_SHOWN = 8;

    public static int favoriteLimit(boolean pro) { return pro ? 0 : FREE_FAVORITES; }

    /** ドロップD・オープンG などの変則チューニングは Pro */
    public static boolean canUse(Tuning t, boolean pro) { return pro || !t.pro; }
}
