package com.shotaarakawa.onteidrill.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** 日ごとの平均点の棒グラフ(練習しなかった日は点だけ)。 */
public final class HistoryChartView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int[] values = new int[0];

    public HistoryChartView(Context c) {
        super(c);
    }

    public void setValues(int[] v) {
        values = v.clone();
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        int n = values.length;
        if (n == 0) return;
        float d = getResources().getDisplayMetrics().density;
        float w = getWidth(), h = getHeight();
        float slot = w / n;
        float barW = Math.max(2 * d, slot * 0.6f);
        float base = h - 2 * d;
        for (int i = 0; i < n; i++) {
            float cx = slot * i + slot / 2;
            int v = values[i];
            if (v < 0) {
                paint.setColor(Ui.LINE);
                c.drawCircle(cx, base - 2 * d, 2 * d, paint);
                continue;
            }
            float top = base - (base - 4 * d) * v / 100f;
            paint.setColor(i == n - 1 ? Ui.ACCENT : PitchRollView.scoreColor(v));
            c.drawRoundRect(cx - barW / 2, top, cx + barW / 2, base, 2 * d, 2 * d, paint);
        }
    }
}
