package com.shotaarakawa.rokuon.core;

/** 無料版と Pro 版の線引き(課金を入れたときに使う。v0.1 は全員 Pro 扱い)。 */
public final class Plan {
    private Plan() {}

    public static final String PRICE_LABEL = "¥480";
    /** 無料版で残せるテイク数 */
    public static final int FREE_TAKES = 30;
    /** 無料版の 1 テイクの長さの上限(ライブ 1 本通しは Pro) */
    public static final long FREE_MAX_MS = 20 * 60 * 1000L;

    public static boolean canAddTake(int currentCount, boolean pro) { return pro || currentCount < FREE_TAKES; }

    public static long maxRecordMs(boolean pro) { return pro ? 3 * 60 * 60 * 1000L : FREE_MAX_MS; }

    /** 同じ曲の前のテイクとの聴き比べは Pro */
    public static boolean canCompare(boolean pro) { return pro; }
}
