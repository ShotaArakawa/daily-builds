package com.shotaarakawa.mimicopi.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import com.shotaarakawa.mimicopi.core.Bookmark;
import com.shotaarakawa.mimicopi.core.Loop;

import java.util.ArrayList;
import java.util.List;

/**
 * 波形+再生位置+ループ区間+ブックマークの表示。タップ/ドラッグでその位置へ移動。
 * ズーム中はループ区間(前後に少し余白)だけを横いっぱいに表示する。
 */
final class WaveformView extends View {
    interface OnSeek { void onSeek(long ms, boolean finished); }

    private final Paint played = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint unplayed = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint loopFill = new Paint();
    private final Paint loopEdge = new Paint();
    private final Paint head = new Paint();
    private final Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float[] peaks;
    private long duration;
    private long position;
    private Loop loop = Loop.NONE;
    private List<Bookmark> bookmarks = new ArrayList<>();
    private boolean zoom;
    private String message = "波形を読み込み中…";
    private OnSeek onSeek;

    WaveformView(Context c) {
        super(c);
        played.setColor(Ui.ACCENT);
        unplayed.setColor(Ui.MUTED);
        unplayed.setAlpha(150);
        loopFill.setColor(Ui.LOOP);
        loopFill.setAlpha(46);
        loopEdge.setColor(Ui.LOOP);
        loopEdge.setStrokeWidth(Ui.dp(c, 2));
        head.setColor(Ui.TEXT);
        head.setStrokeWidth(Ui.dp(c, 2));
        mark.setColor(Ui.LOOP);
        markText.setColor(Ui.LOOP);
        markText.setTextSize(Ui.dp(c, 11));
        hint.setColor(Ui.MUTED);
        hint.setTextSize(Ui.dp(c, 13));
        hint.setTextAlign(Paint.Align.CENTER);
        setBackground(Ui.rounded(c, Ui.CARD, 10));
        setContentDescription("波形。タップでその位置へ移動");
    }

    void setOnSeek(OnSeek l) { onSeek = l; }

    void setPeaks(float[] p) { peaks = p; message = null; invalidate(); }

    void setMessage(String m) { message = m; invalidate(); }

    void setDuration(long d) { duration = d; invalidate(); }

    void setPosition(long p) {
        if (p != position) { position = p; invalidate(); }
    }

    void setLoop(Loop l) { loop = l; invalidate(); }

    void setBookmarks(List<Bookmark> b) { bookmarks = new ArrayList<>(b); invalidate(); }

    void setZoom(boolean z) { zoom = z; invalidate(); }

    boolean canZoom() { return loop.isComplete(); }

    /** 表示している範囲 [start, end] (ms) */
    private long viewStart() {
        if (!zoom || !loop.isComplete()) return 0;
        long margin = Math.max(500, loop.length() / 8);
        return Math.max(0, loop.a - margin);
    }

    private long viewEnd() {
        if (!zoom || !loop.isComplete()) return duration;
        long margin = Math.max(500, loop.length() / 8);
        return Math.min(duration, loop.b + margin);
    }

    private float xOf(long ms) {
        long s = viewStart(), e = viewEnd();
        if (e <= s) return 0;
        return getPaddingLeft() + (float) (ms - s) / (e - s) * contentWidth();
    }

    private long msOf(float x) {
        long s = viewStart(), e = viewEnd();
        float f = (x - getPaddingLeft()) / Math.max(1f, contentWidth());
        f = Math.max(0f, Math.min(1f, f));
        return s + Math.round((double) f * (e - s));
    }

    private float contentWidth() { return getWidth() - getPaddingLeft() - getPaddingRight(); }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        int w = getWidth(), h = getHeight();
        float top = Ui.dp(getContext(), 14); // 上はブックマークの名前用
        float mid = top + (h - top) / 2f;
        float half = (h - top) / 2f - Ui.dp(getContext(), 4);

        if (duration <= 0) {
            if (message != null) c.drawText(message, w / 2f, h / 2f, hint);
            return;
        }

        // ループ区間
        if (loop.isComplete()) {
            float ax = xOf(loop.a), bx = xOf(loop.b);
            if (loop.enabled) c.drawRect(ax, 0, bx, h, loopFill);
            c.drawLine(ax, 0, ax, h, loopEdge);
            c.drawLine(bx, 0, bx, h, loopEdge);
        } else if (loop.hasA()) {
            float ax = xOf(loop.a);
            c.drawLine(ax, 0, ax, h, loopEdge);
        }

        // 波形(1px ごとに縦線)
        if (peaks != null && peaks.length > 0) {
            float headX = xOf(position);
            long s = viewStart(), e = viewEnd();
            float step = Math.max(1f, Ui.dp(getContext(), 2));
            float barW = Math.max(1f, step - 1f);
            for (float x = getPaddingLeft(); x < w - getPaddingRight(); x += step) {
                long ms = msOf(x);
                int i = (int) Math.min(peaks.length - 1, (long) ((double) ms / Math.max(1, duration) * peaks.length));
                // ズーム時は1本に複数ビンが入らないので、そのビンの値をそのまま使う
                float v = peaks[Math.max(0, i)];
                float bh = Math.max(1f, v * half);
                c.drawRect(x, mid - bh, x + barW, mid + bh, x <= headX ? played : unplayed);
                if (e <= s) break;
            }
        } else if (message != null) {
            c.drawText(message, w / 2f, mid, hint);
        }

        // ブックマーク(上端に三角+名前)
        float tri = Ui.dp(getContext(), 5);
        float labelEnd = -1;
        for (Bookmark b : bookmarks) {
            if (b.start < viewStart() || b.start > viewEnd()) continue;
            float x = xOf(b.start);
            c.drawRect(x - 1, 0, x + 1, top, mark);
            // 名前が前の名前と重なるときは線だけ
            if (x + tri > labelEnd) {
                c.drawText(b.name, x + tri, top - Ui.dp(getContext(), 3), markText);
                labelEnd = x + tri + markText.measureText(b.name) + tri;
            }
        }

        // 再生位置
        float hx = xOf(position);
        c.drawLine(hx, 0, hx, h, head);
    }

    @Override public boolean onTouchEvent(MotionEvent ev) {
        if (duration <= 0) return false;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
                // スクロールの中にあるので、なぞっている間は親にスクロールさせない
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                position = msOf(ev.getX());
                invalidate();
                if (onSeek != null) onSeek.onSeek(position, false);
                return true;
            case MotionEvent.ACTION_UP:
                position = msOf(ev.getX());
                if (onSeek != null) onSeek.onSeek(position, true);
                performClick();
                return true;
            case MotionEvent.ACTION_CANCEL:
                return true;
            default:
                return super.onTouchEvent(ev);
        }
    }

    @Override public boolean performClick() { return super.performClick(); }
}
