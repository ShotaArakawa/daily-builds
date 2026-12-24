package com.shotaarakawa.rokuon.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import com.shotaarakawa.rokuon.core.Level;

/** 横長のレベルメーター(緑→黄→赤、ピーク保持の線、右端に CLIP ランプ)。 */
final class LevelMeterView extends View {
    private final Level.Meter meter = new Level.Meter();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    LevelMeterView(Context c) { super(c); }

    void push(double peakDb, boolean clipped, long dtMs) {
        meter.update(peakDb, clipped, dtMs);
        invalidate();
    }

    void reset() { meter.reset(); invalidate(); }

    double holdDb() { return meter.holdDb(); }
    boolean clipLit() { return meter.clipLit(); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float lamp = h * 1.6f, gap = Ui.dp(getContext(), 8);
        float bw = w - lamp - gap;
        float rad = Ui.dp(getContext(), 6);
        paint.setColor(Ui.CARD);
        r.set(0, 0, bw, h);
        c.drawRoundRect(r, rad, rad, paint);
        float pos = Level.position(meter.shownDb()) * bw;
        // -18dB まで緑、-6dB まで黄、それ以上は赤
        float g = Level.position(-18) * bw, y = Level.position(-6) * bw;
        c.save();
        c.clipRect(0, 0, pos, h);
        paint.setColor(Ui.OK);
        r.set(0, 0, Math.min(pos, g), h);
        c.drawRoundRect(r, rad, rad, paint);
        if (pos > g) { paint.setColor(Ui.ACCENT); c.drawRect(g, 0, Math.min(pos, y), h, paint); }
        if (pos > y) { paint.setColor(Ui.REC); c.drawRect(y, 0, pos, h, paint); }
        c.restore();
        float hx = Level.position(meter.holdDb()) * bw;
        if (hx > 2) { paint.setColor(Ui.TEXT); c.drawRect(hx - 2, 0, hx, h, paint); }
        // 目盛り(-40 / -20 / -6 / 0)
        paint.setColor(Ui.BG);
        for (double db : new double[]{-40, -20, -6}) { float x = Level.position(db) * bw; c.drawRect(x, 0, x + 1, h, paint); }
        paint.setColor(meter.clipLit() ? Ui.REC : Ui.LINE);
        r.set(w - lamp, 0, w, h);
        c.drawRoundRect(r, rad, rad, paint);
        paint.setColor(meter.clipLit() ? Ui.TEXT : Ui.MUTED);
        paint.setTextSize(h * 0.42f);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText("CLIP", w - lamp / 2, h * 0.65f, paint);
    }
}
