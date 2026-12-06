package com.shotaarakawa.eardrill.ui;

import android.view.View;
import android.view.ViewGroup;

import com.shotaarakawa.eardrill.R;
import com.shotaarakawa.eardrill.core.Course;
import com.shotaarakawa.eardrill.data.Settings;

/**
 * 広告と「上級コース+広告非表示(買い切り ¥480)」の差し込み口。
 *
 * v0.1 は SDK を入れずに公開し、全コース無料・広告なしでレビューと利用者を先に集める。
 * BILLING_ENABLED=false の間は上級コースも解放、広告枠も非表示。
 * 収益化するときは README「広告と上級コースの入れ方」の手順でここに実装する。
 */
final class Monetization {

    /** AdMob を組み込んだら true にする。 */
    static final boolean ADS_ENABLED = false;
    /** Play Billing を組み込んだら true にする(上級コースが購入制になる)。 */
    static final boolean BILLING_ENABLED = false;

    private Monetization() {}

    static boolean isUnlocked(Course course, Settings settings) {
        return !course.pro || !BILLING_ENABLED || settings.isPro();
    }

    static void bindAd(View adSlot, ViewGroup adContainer, Settings settings) {
        boolean show = ADS_ENABLED && !settings.isPro();
        adSlot.setVisibility(show ? View.VISIBLE : View.GONE);
        // TODO(AdMob): show のとき AdView(ADAPTIVE_BANNER) を adContainer に追加して loadAd()
    }

    /** 上級コースの購入フローを開く。 */
    static void startPurchase(android.app.Activity activity, Settings settings, Runnable onPurchased) {
        // TODO(Billing): BillingClient.launchBillingFlow("pro_unlock")、購入確認後
        //                settings.setPro(true) → onPurchased.run()。起動時は queryPurchasesAsync で復元
        android.widget.Toast.makeText(activity, R.string.pro_coming_soon, android.widget.Toast.LENGTH_SHORT).show();
    }
}
