package com.shotaarakawa.tempolog.ui;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

import com.shotaarakawa.tempolog.data.Settings;

/**
 * 広告と「広告非表示(買い切り)」の差し込み口。
 *
 * v0.1 は広告 SDK を入れずに公開してレビューと利用者を先に集める方針なので、
 * ADS_ENABLED=false の間は広告枠も購入ボタンも表示しない。
 * 収益化するときは README「広告と広告非表示」の手順で AdMob / Play Billing をここに実装する。
 */
final class Monetization {

    /** AdMob を組み込んだら true にする。 */
    static final boolean ADS_ENABLED = false;

    private Monetization() {}

    static void bind(Activity activity, View adSlot, ViewGroup adContainer, View removeAdsButton, Settings settings) {
        boolean show = ADS_ENABLED && !settings.isPro();
        adSlot.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show) return;
        // TODO(AdMob): AdView(ADAPTIVE_BANNER) を adContainer に追加して loadAd()
        // TODO(Billing): removeAdsButton で BillingClient.launchBillingFlow("remove_ads")、
        //                購入確認後 settings.setPro(true) → bind() を呼び直す
        removeAdsButton.setOnClickListener(v -> { /* Billing 実装後に購入フローを開く */ });
    }
}
