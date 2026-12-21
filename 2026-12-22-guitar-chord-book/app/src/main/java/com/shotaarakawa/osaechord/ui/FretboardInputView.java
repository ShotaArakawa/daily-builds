package com.shotaarakawa.osaechord.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import com.shotaarakawa.osaechord.core.Note;
import com.shotaarakawa.osaechord.core.Tuning;

import java.util.Arrays;

/**
 * 逆引き用の指板。縦に弦、横にフレット 0〜12。押さえたいマスをタップ、もう一度で開放に戻す。
 * 一番上の段(開放/×)をタップすると「鳴らす ⇔ 鳴らさない」を切り替える。
 */
public final class FretboardInputView extends View {
    public interface Listener { void onChanged(int[] frets); }

    public static final int FRETS = 12;
    private Tuning tuning = Tuning.GUITAR;
    private int[] frets = new int[6];
    private boolean lefty;
    private Listener listener;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final int[] INLAY = {3, 5, 7, 9, 12};

    public FretboardInputView(Context c) {
        super(c);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    public void setTuning(Tuning t) {
        tuning = t;
        frets = new int[t.strings()];
        notifyChanged();
    }

    public void setLefty(boolean v) { lefty = v; invalidate(); }

    public void setListener(Listener l) { listener = l; }

    public int[] frets() { return frets.clone(); }

    public void setFrets(int[] f) {
        if (f.length != frets.length) return;
        frets = f.clone();
        notifyChanged();
    }

    public void clear() {
        Arrays.fill(frets, 0);
        notifyChanged();
    }

    private void notifyChanged() {
        invalidate();
        if (listener != null) listener.onChanged(frets());
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w, Math.round(w * 1.55f));
    }

    private float left() { return getWidth() * 0.14f; }
    private float right() { return getWidth() * 0.94f; }
    private float rowH() { return getHeight() / (FRETS + 1.6f); }
    private float topRow() { return rowH() * 1.1f; }

    private float stringX(int s) {
        int n = tuning.strings();
        int idx = lefty ? n - 1 - s : s;
        return left() + idx * (right() - left()) / (n - 1);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_UP) return true;
        int n = tuning.strings();
        float dx = (right() - left()) / (n - 1);
        int best = -1;
        float bestD = Float.MAX_VALUE;
        for (int s = 0; s < n; s++) {
            float d = Math.abs(e.getX() - stringX(s));
            if (d < bestD) { bestD = d; best = s; }
        }
        if (best < 0 || bestD > dx * 0.7f) return true;
        float y = e.getY();
        if (y < topRow()) {
            frets[best] = frets[best] < 0 ? 0 : -1;
        } else {
            int f = 1 + (int) ((y - topRow()) / rowH());
            if (f < 1 || f > FRETS) return true;
            frets[best] = frets[best] == f ? 0 : f;
        }
        performClick();
        notifyChanged();
        return true;
    }

    @Override public boolean performClick() { return super.performClick(); }

    @Override protected void onDraw(Canvas c) {
        int n = tuning.strings();
        float rh = rowH(), top = topRow(), l = left(), r = right();
        float bottom = top + FRETS * rh;
        // ポジションマーク
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Ui.CARD);
        for (int f : INLAY) {
            float y = top + (f - 0.5f) * rh;
            c.drawCircle((l + r) / 2, y, rh * 0.18f, paint);
        }
        paint.setColor(Ui.MUTED);
        paint.setTextSize(rh * 0.36f);
        for (int f = 1; f <= FRETS; f++) c.drawText(String.valueOf(f), l * 0.45f, top + (f - 0.5f) * rh + rh * 0.13f, paint);
        // フレット線
        paint.setStyle(Paint.Style.STROKE);
        for (int f = 0; f <= FRETS; f++) {
            paint.setColor(f == 0 ? Ui.TEXT : Ui.LINE);
            paint.setStrokeWidth(f == 0 ? rh * 0.12f : rh * 0.04f);
            c.drawLine(l, top + f * rh, r, top + f * rh, paint);
        }
        for (int s = 0; s < n; s++) {
            paint.setColor(Ui.MUTED);
            paint.setStrokeWidth(rh * (0.03f + 0.012f * (n - 1 - s)));
            c.drawLine(stringX(s), top, stringX(s), bottom, paint);
        }
        // 開放/× と押さえた位置
        float dot = Math.min(rh, (r - l) / (n - 1)) * 0.36f;
        for (int s = 0; s < n; s++) {
            float x = stringX(s);
            int f = frets[s];
            if (f < 0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(Ui.DANGER);
                paint.setStrokeWidth(rh * 0.07f);
                float m = dot * 0.6f, y = top - rh * 0.55f;
                c.drawLine(x - m, y - m, x + m, y + m, paint);
                c.drawLine(x - m, y + m, x + m, y - m, paint);
            } else if (f == 0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(Ui.TEXT);
                paint.setStrokeWidth(rh * 0.06f);
                c.drawCircle(x, top - rh * 0.55f, dot * 0.6f, paint);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Ui.ACCENT);
                float y = top + (f - 0.5f) * rh;
                c.drawCircle(x, y, dot, paint);
                paint.setColor(Ui.ON_ACCENT);
                paint.setTextSize(dot * 0.95f);
                paint.setFakeBoldText(true);
                c.drawText(Note.name(tuning.open[s] + f, false), x, y + dot * 0.33f, paint);
                paint.setFakeBoldText(false);
            }
        }
    }
}
