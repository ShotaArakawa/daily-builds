package com.shotaarakawa.onteidrill.core;

/** 無料版と Pro 版の線引き(課金を入れたときに使う。v0.1 は全員 Pro 扱い)。 */
public final class Plan {
    private Plan() {}

    public static final String PRICE_LABEL = "¥480";

    /** 無料版は上 3 つのメニュー(ロングトーン・5音スケール・ドミソ) */
    public static boolean canUse(Exercise ex, boolean pro) { return pro || ex.free; }

    /** 半音ずつ自動で上げていく練習は Pro(無料版は ±ボタンで 1 つずつ) */
    public static boolean canLadder(boolean pro) { return pro; }

    /** 自分で並びを入力するメニューは Pro */
    public static boolean canCustom(boolean pro) { return pro; }

    /** 履歴グラフ(30 日)は Pro。無料版は直近 7 日 */
    public static int historyDays(boolean pro) { return pro ? 30 : 7; }
}
