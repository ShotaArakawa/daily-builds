package com.shotaarakawa.voxrange.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * 鍵盤の帯(C2〜C7)の上に、自分の音域と「いま出ている音」を重ねて描く。
 * 共有カードでも同じ描き方を使う(drawKeyboard)。
 */
public class RangeBarView extends View {
    public static final int FIRST = 36; // C2
    public static final int LAST = 96;  // C7

    private int low = -1, high = -1;
    private double live = Double.NaN;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public RangeBarView(Context context) {
        super(context);
    }

    public RangeBarView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setRange(int low, int high) {
        this.low = low;
        this.high = high;
        invalidate();
    }

    public void setLive(double midi) {
        this.live = midi;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        rect.set(getPaddingLeft(), getPaddingTop(), getWidth() - getPaddingRight(), getHeight() - getPaddingBottom());
        drawKeyboard(canvas, paint, rect, low, high, live, getResources().getDisplayMetrics().density);
    }

    static boolean isBlack(int midi) {
        int pc = Math.floorMod(midi, 12);
        return pc == 1 || pc == 3 || pc == 6 || pc == 8 || pc == 10;
    }

    /** 1 半音 = 等幅の縦長セル。白鍵/黒鍵は濃淡で、C には目盛り。 */
    static void drawKeyboard(Canvas c, Paint p, RectF r, int low, int high, double live, float density) {
        int keys = LAST - FIRST + 1;
        float w = r.width() / keys;
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < keys; i++) {
            int midi = FIRST + i;
            boolean inRange = low >= 0 && midi >= low && midi <= high;
            int color;
            if (inRange) color = isBlack(midi) ? 0xFF3FA796 : 0xFF6FD3C0;
            else color = isBlack(midi) ? 0xFF1A2333 : 0xFF2B3850;
            p.setColor(color);
            float x = r.left + i * w;
            c.drawRect(x + 0.5f, r.top, x + w - 0.5f, r.bottom, p);
            if (Math.floorMod(midi, 12) == 0) {
                p.setColor(0xFF93A0B8);
                c.drawRect(x, r.bottom - 3 * density, x + 1.5f * density, r.bottom, p);
            }
        }
        if (!Double.isNaN(live) && live >= FIRST - 0.5 && live <= LAST + 0.5) {
            float x = r.left + (float) ((live - FIRST + 0.5) * w);
            p.setColor(0xFFFFB347);
            c.drawRect(x - 1.5f * density, r.top - 4 * density, x + 1.5f * density, r.bottom + 4 * density, p);
        }
    }
}
