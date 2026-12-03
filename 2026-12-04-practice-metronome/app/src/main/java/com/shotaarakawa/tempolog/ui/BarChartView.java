package com.shotaarakawa.tempolog.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import com.shotaarakawa.tempolog.R;

/** 直近の日ごとの練習時間(分)を棒グラフで表示する。ライブラリ不要の軽量版。 */
public final class BarChartView extends View {

    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint empty = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private long[] seconds = new long[0];
    private String[] labels = new String[0];

    public BarChartView(Context c, AttributeSet a) {
        super(c, a);
        bar.setColor(c.getColor(R.color.accent));
        empty.setColor(0xFF3A3656);
        label.setColor(c.getColor(R.color.muted));
        label.setTextAlign(Paint.Align.CENTER);
        label.setTextSize(android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_SP, 11, getResources().getDisplayMetrics()));
    }

    public void setData(long[] seconds, String[] labels) {
        this.seconds = seconds;
        this.labels = labels;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int n = seconds.length;
        if (n == 0) return;
        float w = getWidth(), h = getHeight();
        float textH = label.getTextSize() * 1.4f;
        float chartTop = textH, chartBottom = h - textH;
        long max = 60; // 最低でも1分スケール
        for (long s : seconds) max = Math.max(max, s);
        float slot = w / n;
        float bw = slot * 0.55f;
        float radius = bw / 4f;
        for (int i = 0; i < n; i++) {
            float cx = slot * (i + 0.5f);
            float bh = (chartBottom - chartTop) * seconds[i] / (float) max;
            if (seconds[i] > 0) {
                bh = Math.max(bh, radius * 2);
                rect.set(cx - bw / 2, chartBottom - bh, cx + bw / 2, chartBottom);
                canvas.drawRoundRect(rect, radius, radius, bar);
                canvas.drawText((seconds[i] / 60) + "m", cx, chartBottom - bh - 6, label);
            } else {
                rect.set(cx - bw / 2, chartBottom - 4, cx + bw / 2, chartBottom);
                canvas.drawRoundRect(rect, 2, 2, empty);
            }
            if (i < labels.length) canvas.drawText(labels[i], cx, h - 4, label);
        }
    }
}
