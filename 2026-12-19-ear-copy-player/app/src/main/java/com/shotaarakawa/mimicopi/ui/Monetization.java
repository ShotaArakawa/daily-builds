package com.shotaarakawa.mimicopi.ui;

import android.content.Context;

import com.shotaarakawa.mimicopi.core.Plan;
import com.shotaarakawa.mimicopi.data.Settings;

/**
 * 広告・課金の差し込み口。v0.1 は広告なし・全機能無料で公開してレビューを集める。
 * v0.2 で Play Billing の買い切り「pro_unlock」(¥480: ブックマーク無制限+セント微調整+広告非表示)を入れ、
 * 無料版はブックマーク 1 曲 3 個までにする。広告は曲一覧の下にバナー 1 枚だけ(再生画面には出さない)。
 */
final class Monetization {
    private Monetization() {}

    static final boolean ADS_ENABLED = false;
    static final boolean BILLING_ENABLED = false;

    /** Pro 機能を使えるか。課金を入れるまでは全員 true。 */
    static boolean isPro(Context c) {
        return !BILLING_ENABLED || new Settings(c).isPro();
    }

    static void showProDialog(Context c, String reason) {
        Ui.dialog(c)
                .setTitle("Pro 版(買い切り " + Plan.PRICE_LABEL + ")")
                .setMessage(reason + "\n\nPro 版: 区間ブックマーク無制限・セント単位のキー微調整・広告なし。")
                .setPositiveButton("閉じる", null)
                .show();
        // TODO(v0.2): 「購入する」ボタン → BillingClient で pro_unlock を購入 → new Settings(c).setPro(true)。起動時に queryPurchasesAsync で復元。
    }
}
