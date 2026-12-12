package com.shotaarakawa.merchregi.ui;

import android.content.Context;

import com.shotaarakawa.merchregi.data.Settings;

/**
 * 広告・課金の差し込み口。v0.1 は広告なし・全機能無料で公開してレビューを集める。
 * v0.2 で AdMob(イベント一覧・売上画面の下にバナー。レジ画面には出さない)と
 * Play Billing の買い切り「pro_unlock」(¥480: 広告非表示+全イベント合計・期間集計)を入れる。
 */
final class Monetization {
    private Monetization() {}

    static final boolean ADS_ENABLED = false;
    static final boolean BILLING_ENABLED = false;

    /** Pro 機能を使えるか。課金を入れるまでは全員 true。 */
    static boolean isPro(Context c) {
        return !BILLING_ENABLED || new Settings(c).isPro();
    }

    // TODO(v0.2): BillingClient で pro_unlock を購入 → new Settings(c).setPro(true)。起動時に queryPurchasesAsync で復元。
    // TODO(v0.2): ADS_ENABLED のとき EventsActivity / SummaryActivity の末尾に AdView(アダプティブバナー)を追加。
}
