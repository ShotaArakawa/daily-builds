package com.shotaarakawa.voxrange.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import com.shotaarakawa.voxrange.core.Notes;
import com.shotaarakawa.voxrange.core.RangeRecord;

import java.util.ArrayList;
import java.util.List;

/** 測定ごとの音域を縦棒で並べる(直近 30 回)。最高音が伸びていく様子を見るためのグラフ。 */
public class HistoryChartView extends View {
    private static final int MAX_BARS = 30;
    private final List<RangeRecord> records = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public HistoryChartView(Context context) {
        super(context);
    }

    public HistoryChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    /** records は古い順。 */
    public void setRecords(List<RangeRecord> all) {
        records.clear();
        records.addAll(all.subList(Math.max(0, all.size() - MAX_BARS), all.size()));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        if (records.isEmpty()) return;
        float d = getResources().getDisplayMetrics().density;
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (RangeRecord r : records) {
            lo = Math.min(lo, r.low);
            hi = Math.max(hi, r.high);
        }
        // 上下に 2 半音の余白、C ごとに目盛り線
        lo -= 2;
        hi += 2;
        float left = getPaddingLeft() + 44 * d, right = getWidth() - getPaddingRight();
        float top = getPaddingTop(), bottom = getHeight() - getPaddingBottom();
        float perSemi = (bottom - top) / (hi - lo);
        paint.setTextSize(11 * d);
        for (int m = lo; m <= hi; m++) {
            if (Math.floorMod(m, 12) != 0) continue;
            float y = bottom - (m - lo) * perSemi;
            paint.setColor(0x33FFFFFF);
            c.drawRect(left, y - 0.5f * d, right, y + 0.5f * d, paint);
            paint.setColor(0xFF93A0B8);
            c.drawText(Notes.karaoke(m), getPaddingLeft(), y + 4 * d, paint);
        }
        float slot = (right - left) / MAX_BARS;
        float barW = Math.max(3 * d, slot * 0.6f);
        for (int i = 0; i < records.size(); i++) {
            RangeRecord r = records.get(i);
            float cx = left + slot * (i + 0.5f);
            float yTop = bottom - (r.high - lo + 0.5f) * perSemi;
            float yBot = bottom - (r.low - lo - 0.5f) * perSemi;
            paint.setColor(i == records.size() - 1 ? 0xFFFFB347 : 0xFF6FD3C0);
            c.drawRoundRect(cx - barW / 2, yTop, cx + barW / 2, yBot, barW / 2, barW / 2, paint);
        }
    }
}
