package com.shotaarakawa.stagesheet.ui;

import android.content.Context;

import com.shotaarakawa.stagesheet.data.Settings;

/**
 * 広告・課金の差し込み口。v0.1 は広告なし・全機能無料で公開してレビューを集める。
 * v0.2 で Play Billing の買い切り「pro_unlock」(¥600: 曲数無制限+セトリ複数)を入れ、
 * 無料版は 10 曲・セトリ1つまでにする。広告を入れる場合も曲一覧だけ(演奏中のステージ画面には絶対に出さない)。
 */
final class Monetization {
    private Monetization() {}

    static final boolean ADS_ENABLED = false;
    static final boolean BILLING_ENABLED = false;

    static final int FREE_SONG_LIMIT = 10;
    static final int FREE_SETLIST_LIMIT = 1;

    /** Pro 機能を使えるか。課金を入れるまでは全員 true。 */
    static boolean isPro(Context c) {
        return !BILLING_ENABLED || new Settings(c).isPro();
    }

    static boolean canAddSong(Context c, int currentCount) {
        return isPro(c) || currentCount < FREE_SONG_LIMIT;
    }

    static boolean canAddSetlist(Context c, int currentCount) {
        return isPro(c) || currentCount < FREE_SETLIST_LIMIT;
    }

    static void showProDialog(Context c, String reason) {
        Ui.dialog(c)
                .setTitle("Pro 版(買い切り ¥600)")
                .setMessage(reason + "\n\nPro 版: 曲数無制限・セトリをいくつでも。広告はステージ画面には出ません。")
                .setPositiveButton("閉じる", null)
                .show();
        // TODO(v0.2): 「購入する」ボタン → BillingClient で pro_unlock を購入 → new Settings(c).setPro(true)。起動時に queryPurchasesAsync で復元。
    }
}
