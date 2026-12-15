package com.shotaarakawa.stagesheet.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.View;

import com.shotaarakawa.stagesheet.core.Display;
import com.shotaarakawa.stagesheet.core.SheetLayout;
import com.shotaarakawa.stagesheet.core.Song;

import java.util.Collections;
import java.util.List;

/** 譜面を描く View。コードは歌詞のその文字の真上に、画面幅で折り返して並べる(並べ方は core/SheetLayout)。 */
final class SheetView extends View {
    private Song song = new Song();
    private Display display;
    private List<SheetLayout.Row> rows = Collections.emptyList();
    private int laidOutWidth = -1;
    private float textBottom;

    private final Paint lyric = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chord = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint section = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint comment = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint meta = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private final SheetLayout.Measurer measurer = new SheetLayout.Measurer() {
        @Override public float chord(String s) { return chord.measureText(s); }
        @Override public float lyric(String s) { return lyric.measureText(s); }
    };

    SheetView(Context c) {
        super(c);
        lyric.setColor(Ui.TEXT);
        chord.setColor(Ui.ACCENT);
        chord.setTypeface(Typeface.DEFAULT_BOLD);
        section.setColor(Ui.SECTION);
        section.setTypeface(Typeface.DEFAULT_BOLD);
        comment.setColor(Ui.MUTED);
        comment.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.ITALIC));
        title.setColor(Ui.TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        meta.setColor(Ui.MUTED);
        setFontSp(26);
    }

    void setSong(Song s, Display d) {
        song = s;
        display = d;
        laidOutWidth = -1;
        requestLayout();
        invalidate();
    }

    void setFontSp(int sp) {
        float px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, getResources().getDisplayMetrics());
        lyric.setTextSize(px);
        chord.setTextSize(px * 0.82f);
        section.setTextSize(px * 0.8f);
        comment.setTextSize(px * 0.75f);
        title.setTextSize(px * 1.05f);
        meta.setTextSize(px * 0.6f);
        laidOutWidth = -1;
        requestLayout();
        invalidate();
    }

    /** 最後の行の下端(px)。自動スクロールはここが画面に入るまで */
    float textBottom() { return textBottom; }

    private float left() { return Ui.dp(getContext(), 14); }

    /** タイトルの下の小さな行(アーティスト / キー・カポ・テンポ・長さ)。幅に入らなければ2行に分ける */
    private java.util.List<String> metaLines() {
        java.util.List<String> out = new java.util.ArrayList<>();
        String sum = display == null ? "" : display.summary();
        String both = song.artist.isEmpty() ? sum : (sum.isEmpty() ? song.artist : song.artist + "  /  " + sum);
        if (both.isEmpty()) return out;
        if (getWidth() <= 0 || meta.measureText(both) <= getWidth() - left() * 2) {
            out.add(both);
        } else {
            if (!song.artist.isEmpty()) out.add(song.artist);
            if (!sum.isEmpty()) out.add(sum);
        }
        return out;
    }

    private float headerHeight() {
        return title.getTextSize() * 1.4f + metaLines().size() * meta.getTextSize() * 1.6f + lyric.getTextSize() * 0.6f;
    }

    private float rowHeight(SheetLayout.Row r) {
        float lp = lyric.getTextSize();
        switch (r.kind) {
            case BLANK: return lp * 0.7f;
            case SECTION: return section.getTextSize() * 1.9f;
            case COMMENT: return comment.getTextSize() * 1.5f;
            default:
                float h = 0;
                if (r.hasChords()) h += chord.getTextSize() * 1.2f;
                if (r.hasLyrics() || !r.hasChords()) h += lp * 1.35f;
                else h += lp * 0.3f;
                return h;
        }
    }

    private void relayout(int width) {
        float max = width - left() - Ui.dp(getContext(), 10);
        rows = SheetLayout.layout(song, display, measurer, Math.max(40, max), chord.getTextSize() * 0.35f);
        laidOutWidth = width;
        float y = headerHeight();
        for (SheetLayout.Row r : rows) y += rowHeight(r);
        textBottom = y;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        if (w != laidOutWidth) relayout(w);
        // 最後の行を画面の上の方まで送れるよう、下に画面の4割の余白
        int extra = Math.round(getResources().getDisplayMetrics().heightPixels * 0.4f);
        setMeasuredDimension(w, Math.round(textBottom) + extra);
    }

    @Override protected void onDraw(Canvas c) {
        if (laidOutWidth != getWidth()) relayout(getWidth());
        float x0 = left();
        float y = title.getTextSize() * 1.15f;
        c.drawText(song.title.isEmpty() ? "(無題)" : song.title, x0, y, title);
        for (String line : metaLines()) {
            y += meta.getTextSize() * 1.6f;
            c.drawText(line, x0, y - meta.getTextSize() * 0.1f, meta);
        }

        y = headerHeight();
        fill.setColor(Ui.LINE);
        for (SheetLayout.Row r : rows) {
            float h = rowHeight(r);
            if (r.chorus) c.drawRect(Ui.dp(getContext(), 4), y, Ui.dp(getContext(), 7), y + h, fill);
            switch (r.kind) {
                case BLANK:
                    break;
                case SECTION: {
                    String t = r.lyrics.isEmpty() ? "" : r.lyrics.get(0).text;
                    float tw = section.measureText(t);
                    float pad = section.getTextSize() * 0.35f;
                    float top = y + section.getTextSize() * 0.35f;
                    rect.set(x0 - pad, top, x0 + tw + pad, top + section.getTextSize() * 1.35f);
                    fill.setColor(0x335CC8FF);
                    c.drawRoundRect(rect, pad, pad, fill);
                    fill.setColor(Ui.LINE);
                    c.drawText(t, x0, top + section.getTextSize() * 1.05f, section);
                    break;
                }
                case COMMENT:
                    for (SheetLayout.Run run : r.lyrics) c.drawText(run.text, x0 + run.x, y + comment.getTextSize() * 1.1f, comment);
                    break;
                default: {
                    float cy = y + chord.getTextSize();
                    for (SheetLayout.Run run : r.chords) c.drawText(run.text, x0 + run.x, cy, chord);
                    float ly = y + (r.hasChords() ? chord.getTextSize() * 1.2f : 0) + lyric.getTextSize();
                    for (SheetLayout.Run run : r.lyrics) c.drawText(run.text, x0 + run.x, ly, lyric);
                }
            }
            y += h;
        }
    }
}
