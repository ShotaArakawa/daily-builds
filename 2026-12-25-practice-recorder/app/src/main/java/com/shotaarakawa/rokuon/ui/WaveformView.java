package com.shotaarakawa.rokuon.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** テイクの波形と再生位置。タップ・なぞるとその位置へ移動する。 */
final class WaveformView extends View {
    interface SeekListener { void onSeek(float fraction); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float[] peaks = new float[0];
    private float progress;
    private SeekListener seek;

    WaveformView(Context c) { super(c); }

    void setPeaks(float[] p) { peaks = p == null ? new float[0] : p; invalidate(); }
    void setProgress(float f) { progress = Math.max(0, Math.min(1, f)); invalidate(); }
    void setSeekListener(SeekListener l) { seek = l; }

    /** 表示幅に合わせた列数(1 列 = 3px) */
    int columns() { return Math.max(1, getWidth() / Ui.dp(getContext(), 3)); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), mid = h / 2;
        paint.setColor(Ui.CARD);
        c.drawRoundRect(0, 0, w, h, Ui.dp(getContext(), 10), Ui.dp(getContext(), 10), paint);
        int n = peaks.length;
        if (n > 0) {
            float col = w / n, bar = Math.max(1, col * 0.7f);
            for (int i = 0; i < n; i++) {
                float x = i * col;
                float a = Math.max(Ui.dp(getContext(), 1), peaks[i] * (h * 0.44f));
                paint.setColor(x / w <= progress ? Ui.ACCENT : Ui.MUTED);
                c.drawRect(x, mid - a, x + bar, mid + a, paint);
            }
        }
        paint.setColor(Ui.TEXT);
        float px = progress * w;
        c.drawRect(px - 1, 0, px + 1, h, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (seek == null || getWidth() == 0) return false;
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE || a == MotionEvent.ACTION_UP) {
            float f = Math.max(0, Math.min(1, e.getX() / getWidth()));
            setProgress(f);
            if (a == MotionEvent.ACTION_UP) { seek.onSeek(f); performClick(); }
            return true;
        }
        return super.onTouchEvent(e);
    }

    @Override public boolean performClick() { return super.performClick(); }
}
