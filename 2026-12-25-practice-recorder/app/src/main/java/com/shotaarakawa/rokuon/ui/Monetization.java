package com.shotaarakawa.rokuon.ui;

import android.content.Context;

import com.shotaarakawa.rokuon.core.Plan;
import com.shotaarakawa.rokuon.data.Prefs;

/**
 * 広告・課金の差し込み口。v0.1 は広告なし・全機能無料で公開してレビューを集める。
 * v0.2 で Play Billing の買い切り「pro_unlock」(¥480: テイク無制限・1 テイク 3 時間まで・聴き比べ・広告非表示)を入れ、
 * 無料版はテイク 30 個・1 テイク 20 分まで。広告は一覧のいちばん下にバナー 1 枚だけ(録音中・再生中の画面には出さない)。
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
                .setMessage(reason + "\n\nPro 版: テイク無制限・1 テイク 3 時間まで(ライブ・スタジオ練習を通しで)・前のテイクとの聴き比べ・広告なし。")
                .setPositiveButton("閉じる", null)
                .show();
        // TODO(v0.2): 「購入する」ボタン → BillingClient で pro_unlock を購入 → new Prefs(c).setPro(true)。起動時に queryPurchasesAsync で復元。
    }
}
