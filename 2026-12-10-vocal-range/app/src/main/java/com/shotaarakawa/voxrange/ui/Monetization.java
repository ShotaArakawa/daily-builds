package com.shotaarakawa.voxrange.ui;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import com.shotaarakawa.voxrange.R;
import com.shotaarakawa.voxrange.data.Settings;

/**
 * 広告と「Pro(広告非表示+履歴グラフ、買い切り ¥360)」の差し込み口。
 *
 * v0.1 は SDK を入れずに公開し、全機能無料・広告なしでレビューと利用者を先に集める。
 * BILLING_ENABLED=false の間は履歴グラフも解放、広告枠も非表示。
 * 収益化するときは README「広告と Pro の入れ方」の手順でここに実装する。
 */
final class Monetization {

    /** AdMob を組み込んだら true にする。 */
    static final boolean ADS_ENABLED = false;
    /** Play Billing を組み込んだら true にする(履歴グラフが Pro 限定になる)。 */
    static final boolean BILLING_ENABLED = false;

    private Monetization() {}

    static boolean isProUnlocked(Settings settings) {
        return !BILLING_ENABLED || settings.isPro();
    }

    static void bindAd(View adSlot, ViewGroup adContainer, Settings settings) {
        boolean show = ADS_ENABLED && !settings.isPro();
        adSlot.setVisibility(show ? View.VISIBLE : View.GONE);
        // TODO(AdMob): show のとき AdView(ADAPTIVE_BANNER) を adContainer に追加して loadAd()
    }

    static void startPurchase(Activity activity, Settings settings, Runnable onPurchased) {
        // TODO(Billing): BillingClient.launchBillingFlow("pro_unlock")、購入確認後
        //                settings.setPro(true) → onPurchased.run()。起動時は queryPurchasesAsync で復元
        Toast.makeText(activity, R.string.pro_coming_soon, Toast.LENGTH_SHORT).show();
    }
}
