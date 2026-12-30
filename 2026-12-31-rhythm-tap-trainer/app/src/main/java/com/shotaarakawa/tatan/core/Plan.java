package com.shotaarakawa.tatan.core;

/** 無料版と Pro 版の線引き(課金を入れたときに使う。v0.1 は全員 Pro 扱い)。 */
public final class Plan {
    private Plan() {}

    public static final String PRICE_LABEL = "¥360";

    /** 無料版は上 6 つのリズム */
    public static boolean canUse(Rhythm r, boolean pro) { return pro || r.free; }

    /** 自分のリズムの入力は Pro */
    public static boolean canCustom(boolean pro) { return pro; }

    /** テンポキープ練習の小節数を選ぶのは Pro(無料版は 2 小節あり → 2 小節なし 固定) */
    public static boolean canChooseGap(boolean pro) { return pro; }

    /** 合格したら自動で +5 BPM は Pro */
    public static boolean canAutoLadder(boolean pro) { return pro; }

    /** 記録グラフの日数 */
    public static int historyDays(boolean pro) { return pro ? 30 : 7; }
}
