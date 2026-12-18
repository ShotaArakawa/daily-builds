package com.shotaarakawa.mimicopi.core;

/**
 * 無料版と Pro(買い切り ¥480)の差。課金を入れるまでは BILLING_ENABLED=false で全員 Pro 扱い。
 * 無料: 速度・キー・A-B ループ・5秒戻し・だんだん速く・ブックマーク 1 曲 3 個まで(広告あり予定)
 * Pro : ブックマーク無制限・セント単位の微調整・広告なし
 */
public final class Plan {
    private Plan() {}

    public static final int FREE_BOOKMARKS_PER_SONG = 3;
    public static final String PRICE_LABEL = "¥480";

    public static boolean canAddBookmark(boolean pro, int currentCount) {
        return pro || currentCount < FREE_BOOKMARKS_PER_SONG;
    }

    public static boolean canFineTune(boolean pro) {
        return pro;
    }
}
