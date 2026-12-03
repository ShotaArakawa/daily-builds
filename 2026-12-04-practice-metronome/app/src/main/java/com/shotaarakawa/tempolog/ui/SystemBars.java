package com.shotaarakawa.tempolog.ui;

import android.os.Build;
import android.view.View;
import android.view.WindowInsets;

/** targetSdk 35 では edge-to-edge が強制されるため、ステータスバー/ナビバー分の余白を足す。 */
final class SystemBars {
    private SystemBars() {}

    static void pad(View v) {
        if (Build.VERSION.SDK_INT < 35) return; // 旧OSはシステムが余白を確保する
        final int l = v.getPaddingLeft(), t = v.getPaddingTop(), r = v.getPaddingRight(), b = v.getPaddingBottom();
        v.setOnApplyWindowInsetsListener((view, insets) -> {
            android.graphics.Insets i = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            view.setPadding(l + i.left, t + i.top, r + i.right, b + i.bottom);
            return insets;
        });
        v.requestApplyInsets();
    }
}
