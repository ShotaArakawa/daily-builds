package com.shotaarakawa.tempolog.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/** 拍の位置を丸で表示し、鳴った拍を光らせる(音を出せない場面でも目でテンポが追える)。 */
public final class BeatView extends View {

    private static final long FLASH_MS = 180;

    private final Paint idle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lit = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int beats = 4;
    private int current = -1;
    private boolean accent;
    private long flashAt;
    private final int accentColor, beatColor;

    public BeatView(Context c, AttributeSet a) {
        super(c, a);
        idle.setColor(0xFF3A3656);
        accentColor = c.getColor(com.shotaarakawa.tempolog.R.color.accent);
        beatColor = c.getColor(com.shotaarakawa.tempolog.R.color.beat);
    }

    public void setBeats(int n) {
        beats = Math.max(1, n);
        current = -1;
        invalidate();
    }

    public void flash(int beatInBar, boolean isAccent) {
        current = beatInBar;
        accent = isAccent;
        flashAt = SystemClock.uptimeMillis();
        postInvalidateOnAnimation();
    }

    public void clear() {
        current = -1;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float slot = w / beats;
        float r = Math.min(slot * 0.32f, h * 0.4f);
        long age = SystemClock.uptimeMillis() - flashAt;
        float a = current >= 0 ? Math.max(0f, 1f - (float) age / FLASH_MS) : 0f;
        for (int i = 0; i < beats; i++) {
            float cx = slot * (i + 0.5f), cy = h / 2f;
            canvas.drawCircle(cx, cy, r, idle);
            if (i == current && a > 0f) {
                lit.setColor(accent ? accentColor : beatColor);
                lit.setAlpha((int) (255 * (0.35f + 0.65f * a)));
                canvas.drawCircle(cx, cy, r * (1f + 0.15f * a), lit);
            }
        }
        if (a > 0f) postInvalidateOnAnimation();
    }
}
