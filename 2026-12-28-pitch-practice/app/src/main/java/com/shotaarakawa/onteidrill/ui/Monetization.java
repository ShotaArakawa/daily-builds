package com.shotaarakawa.onteidrill.ui;

import android.content.Context;

import com.shotaarakawa.onteidrill.core.Plan;
import com.shotaarakawa.onteidrill.data.Prefs;

/**
 * 広告・課金の差し込み口。v0.1 は広告なし・全機能無料で公開してレビューを集める。
 * v0.2 で Play Billing の買い切り「pro_unlock」(¥480)を入れる。無料版はメニュー 3 つ・主音は ± で 1 つずつ・7 日の記録。
 * 広告はメニュー画面のいちばん下にバナー 1 枚だけ(練習中・結果の画面には出さない)。
 */
final class Monetization {
    private Monetization() {}

    static final boolean ADS_ENABLED = false;
    static final boolean BILLING_ENABLED = false;

    /** Pro 機能を使えるか。課金を入れるまでは全員 true。 */
    static boolean isPro(Context c) {
        return !BILLING_ENABLED || new Prefs(c).isPro();
    }

    static void showProDialog(Context c, String reason) {
        Ui.dialog(c)
                .setTitle("Pro 版(買い切り " + Plan.PRICE_LABEL + ")")
                .setMessage(reason + "\n\nPro 版: 全 8 メニュー・自分のメニュー作成・半音ずつ自動で上げ下げ・30 日の記録グラフ・広告なし。")
                .setPositiveButton("閉じる", null)
                .show();
        // TODO(v0.2): 「購入する」ボタン → BillingClient で pro_unlock を購入 → new Prefs(c).setPro(true)。起動時に queryPurchasesAsync で復元。
    }
}
