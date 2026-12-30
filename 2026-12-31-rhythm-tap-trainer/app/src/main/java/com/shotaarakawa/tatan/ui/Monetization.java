package com.shotaarakawa.tatan.ui;

import android.content.Context;

import com.shotaarakawa.tatan.core.Plan;
import com.shotaarakawa.tatan.data.Prefs;

/**
 * 広告・課金の差し込み口。v0.1 は広告なし・全機能無料で公開してレビューを集める。
 * v0.2 で Play Billing の買い切り「pro_unlock」(¥360)を入れる。無料版はリズム 6 つ・テンポキープは 2+2 小節固定・7 日の記録。
 * 広告はメニュー画面のいちばん下にバナー 1 枚だけ(叩いている途中・結果の画面には出さない)。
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
                .setMessage(reason + "\n\nPro 版: 全 16 リズム・自分のリズム入力・テンポキープの小節数を選べる・合格したら自動で +5 BPM・30 日の記録グラフ・広告なし。")
                .setPositiveButton("閉じる", null)
                .show();
        // TODO(v0.2): 「購入する」ボタン → BillingClient で pro_unlock を購入 → new Prefs(c).setPro(true)。起動時に queryPurchasesAsync で復元。
    }
}
