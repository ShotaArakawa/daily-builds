package com.shotaarakawa.osaechord.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import com.shotaarakawa.osaechord.core.Chord;
import com.shotaarakawa.osaechord.core.DiagramLayout;
import com.shotaarakawa.osaechord.core.Tuning;
import com.shotaarakawa.osaechord.core.Voicing;

import java.util.List;

/** コードダイアグラム 1 枚。図形の計算は core の DiagramLayout、ここは描くだけ。 */
public final class ChordDiagramView extends View {
    private Voicing voicing;
    private Tuning tuning;
    private Chord chord;
    private DiagramLayout.Label label = DiagramLayout.Label.FINGER;
    private boolean lefty;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public ChordDiagramView(Context c) {
        super(c);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    public void set(Voicing v, Tuning t, Chord c, DiagramLayout.Label l, boolean lefty) {
        this.voicing = v;
        this.tuning = t;
        this.chord = c;
        this.label = l;
        this.lefty = lefty;
        setContentDescription(c == null ? v.code() : c.name() + " " + v.code());
        invalidate();
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w, Math.round(w * 1.15f));
    }

    private int color(DiagramLayout.Role r) {
        switch (r) {
            case NUT: return Ui.TEXT;
            case DOT: return Ui.ACCENT;
            case ROOT: return Ui.ROOT;
            case DOT_TEXT: return Ui.ON_ACCENT;
            case MUTED: return Ui.DANGER;
            case LABEL: return Ui.MUTED;
            default: return Ui.MUTED;
        }
    }

    @Override protected void onDraw(Canvas c) {
        if (voicing == null) return;
        float w = getWidth(), h = getHeight();
        List<DiagramLayout.Prim> prims = DiagramLayout.build(voicing, tuning, chord, label, w, h);
        for (DiagramLayout.Prim p : prims) {
            float x1 = lefty ? w - p.x1 : p.x1, x2 = lefty ? w - p.x2 : p.x2;
            paint.setColor(color(p.role));
            switch (p.kind) {
                case LINE:
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(p.size);
                    c.drawLine(x1, p.y1, x2, p.y2, paint);
                    break;
                case DOT:
                    paint.setStyle(Paint.Style.FILL);
                    c.drawCircle(x1, p.y1, p.size, paint);
                    break;
                case BAR:
                    paint.setStyle(Paint.Style.FILL);
                    rect.set(Math.min(x1, x2), p.y1, Math.max(x1, x2), p.y2);
                    c.drawRoundRect(rect, p.size, p.size, paint);
                    break;
                case OPEN:
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(Math.max(1.5f, p.size * 0.28f));
                    c.drawCircle(x1, p.y1, p.size, paint);
                    break;
                case MUTE:
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(p.size);
                    c.drawLine(x1, p.y1, x2, p.y2, paint);
                    c.drawLine(x1, p.y2, x2, p.y1, paint);
                    break;
                case TEXT:
                    paint.setStyle(Paint.Style.FILL);
                    paint.setTextSize(p.size);
                    paint.setFakeBoldText(p.role == DiagramLayout.Role.DOT_TEXT);
                    c.drawText(p.text, x1, p.y1 + p.size * 0.36f, paint);
                    break;
            }
        }
    }
}
