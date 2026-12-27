package com.shotaarakawa.onteidrill.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import com.shotaarakawa.onteidrill.core.Notes;
import com.shotaarakawa.onteidrill.core.Scorer;
import com.shotaarakawa.onteidrill.core.Timeline;

import java.util.ArrayList;
import java.util.List;

/**
 * ピアノロール風の練習画面: 横が時間、縦が音の高さ(1 段 = 半音)。
 * 目標の音を帯で、歌った音程を線で描く。帯に線が重なっていれば合っている。
 * 線は目標から ±許容セント以内なら緑、外れていれば桃色。オクターブ違いを許すときは目標の高さに折りたたんで描く。
 */
public final class PitchRollView extends View {
    /** 画面に出す時間の幅 */
    static final long WINDOW_MS = 6000;
    /** 再生位置は左から 25% の所 */
    static final float PLAYHEAD_AT = 0.25f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final List<long[]> times = new ArrayList<>();
    private final List<Double> pitches = new ArrayList<>();

    private Timeline timeline;
    private double tolerance = 30;
    private boolean octaveFree;
    private long now;
    /** 採点区間の音ごとの点数(結果表示)。null なら採点前 */
    private int[] scores;
    /** 結果表示: 歌った区間全体を 1 画面に収める */
    private boolean fitSung;
    /** 音程モニター: 表示の中心の高さ */
    private double monitorCenter = 60;

    public PitchRollView(Context c) {
        super(c);
    }

    public void setTimeline(Timeline tl, Scorer.Strictness st, boolean octaveFree) {
        this.timeline = tl;
        this.tolerance = st.cents;
        this.octaveFree = octaveFree;
        clear();
    }

    public void clear() {
        times.clear();
        pitches.clear();
        scores = null;
        fitSung = false;
        now = 0;
        invalidate();
    }

    public void setNow(long ms) {
        now = ms;
        invalidate();
    }

    public void addPoint(long ms, double midi) {
        times.add(new long[]{ms});
        pitches.add(midi);
        if (timeline == null && !Double.isNaN(midi)) monitorCenter += (midi - monitorCenter) * 0.08;
        // 音程モニターは 1 分ぶんだけ持つ
        if (timeline == null && times.size() > 3000) {
            times.subList(0, 1000).clear();
            pitches.subList(0, 1000).clear();
        }
    }

    public void showResult(int[] noteScores) {
        scores = noteScores;
        fitSung = true;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float d = getResources().getDisplayMetrics().density;
        c.drawColor(Ui.BG);
        float labelW = 44 * d;

        // 縦の範囲
        double lo, hi;
        if (timeline != null) {
            lo = timeline.lowestMidi() - 3;
            hi = timeline.highestMidi() + 3;
            if (hi - lo < 12) {
                double mid = (lo + hi) / 2;
                lo = mid - 6;
                hi = mid + 6;
            }
        } else {
            lo = Math.round(monitorCenter) - 7;
            hi = Math.round(monitorCenter) + 7;
        }
        int rows = (int) Math.round(hi - lo) + 1;
        float rowH = h / rows;

        // 横の範囲
        long t0, t1;
        if (fitSung && timeline != null) {
            t0 = timeline.singStartMs - 300;
            t1 = timeline.totalMs - Timeline.TAIL_MS + 300;
        } else {
            t0 = now - (long) (WINDOW_MS * PLAYHEAD_AT);
            t1 = t0 + WINDOW_MS;
        }
        float plotW = w - labelW;

        // 段(黒鍵の段は少し暗く)と音名
        paint.setTextSize(11 * d);
        for (int i = 0; i < rows; i++) {
            int midi = (int) Math.round(hi) - i;
            float top = i * rowH;
            int pc = Math.floorMod(midi, 12);
            boolean black = pc == 1 || pc == 3 || pc == 6 || pc == 8 || pc == 10;
            paint.setColor(black ? 0xFF101218 : 0xFF161A22);
            c.drawRect(labelW, top, w, top + rowH, paint);
            if (pc == 0) {
                paint.setColor(Ui.LINE);
                c.drawRect(labelW, top + rowH - 1, w, top + rowH, paint);
            }
            String label = null;
            if (timeline != null) {
                int off = midi - timeline.root;
                for (int k = 0; k < timeline.exercise.size(); k++) {
                    if (timeline.exercise.step(k) == off) { label = Notes.movableDo(off); break; }
                }
            } else if (pc == 0 || pc == 9) {
                label = Notes.karaoke(midi);
            }
            if (label != null && rowH >= 9 * d) {
                paint.setColor(Ui.MUTED);
                c.drawText(label, 4 * d, top + rowH / 2 + 4 * d, paint);
            }
        }

        // 目標の帯
        if (timeline != null) {
            int scoredIdx = 0;
            for (Timeline.Slot s : timeline.slots()) {
                if (s.endMs < t0 || s.startMs > t1) {
                    if (s.scored) scoredIdx++;
                    continue;
                }
                float x0 = x(s.startMs, t0, t1, labelW, plotW) + 1.5f * d;
                float x1 = x(s.endMs, t0, t1, labelW, plotW) - 1.5f * d;
                float top = (float) ((hi - s.midi) * rowH) + rowH * 0.1f;
                rect.set(x0, top, x1, top + rowH * 0.8f);
                int color;
                if (!s.scored) color = 0xFF2C3240;
                else if (scores != null && scoredIdx < scores.length) color = scoreColor(scores[scoredIdx]) & 0x66FFFFFF;
                else color = 0x555CE1C6;
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(color);
                c.drawRoundRect(rect, 4 * d, 4 * d, paint);
                if (s.scored) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(1.5f * d);
                    paint.setColor(scores != null && scoredIdx < scores.length ? scoreColor(scores[scoredIdx]) : Ui.ACCENT);
                    c.drawRoundRect(rect, 4 * d, 4 * d, paint);
                    paint.setStyle(Paint.Style.FILL);
                    if (scores != null && scoredIdx < scores.length && rect.width() > 26 * d) {
                        paint.setColor(Ui.TEXT);
                        paint.setTextSize(11 * d);
                        c.drawText(String.valueOf(scores[scoredIdx]), rect.left + 4 * d, rect.top - 3 * d, paint);
                    }
                    scoredIdx++;
                }
            }
            // 「お手本」「どうぞ」の目印
            paint.setColor(Ui.MUTED);
            paint.setTextSize(12 * d);
            Timeline.Slot first = timeline.slots().get(0);
            if (!first.scored && first.startMs >= t0 && first.startMs <= t1) {
                c.drawText(timeline.mode == Timeline.Mode.CALL_RESPONSE ? "お手本" : "最初の音", x(first.startMs, t0, t1, labelW, plotW), 14 * d, paint);
            }
            if (timeline.singStartMs >= t0 && timeline.singStartMs <= t1) {
                paint.setColor(Ui.ACCENT);
                c.drawText("あなたの番", x(timeline.singStartMs, t0, t1, labelW, plotW), 14 * d, paint);
            }
        }

        // 歌った線
        paint.setStrokeWidth(3.5f * d);
        paint.setStrokeCap(Paint.Cap.ROUND);
        float px = Float.NaN, py = Float.NaN;
        for (int i = 0; i < times.size(); i++) {
            long t = times.get(i)[0];
            double m = pitches.get(i);
            if (t < t0 - 200 || t > t1 || Double.isNaN(m)) {
                px = Float.NaN;
                continue;
            }
            Timeline.Slot target = timeline == null ? null : timeline.at(t);
            double shown = m;
            int color = Ui.TEXT;
            if (target != null) {
                if (octaveFree) shown = target.midi + Scorer.cents(m, target.midi, true) / 100.0;
                if (target.scored) color = Math.abs(Scorer.cents(m, target.midi, octaveFree)) <= tolerance ? Ui.OK : 0xFFFF7AA8;
            }
            float xx = x(t, t0, t1, labelW, plotW);
            float yy = (float) ((hi - shown) * rowH + rowH / 2);
            if (!Float.isNaN(px) && Math.abs(yy - py) < rowH * 4) {
                paint.setColor(color);
                c.drawLine(px, py, xx, yy, paint);
            }
            px = xx;
            py = yy;
        }

        // 再生位置
        if (!fitSung) {
            float xx = x(now, t0, t1, labelW, plotW);
            paint.setColor(0x88F4F5F7);
            paint.setStrokeWidth(1.5f * d);
            c.drawLine(xx, 0, xx, h, paint);
        }
    }

    private static float x(long t, long t0, long t1, float left, float width) {
        return left + (float) (t - t0) / (t1 - t0) * width;
    }

    static int scoreColor(int score) {
        if (score >= 75) return Ui.OK;
        if (score >= 50) return Ui.AMBER;
        return Ui.DANGER;
    }
}
