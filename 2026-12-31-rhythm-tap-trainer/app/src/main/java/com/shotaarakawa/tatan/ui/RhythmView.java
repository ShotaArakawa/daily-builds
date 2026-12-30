package com.shotaarakawa.tatan.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import com.shotaarakawa.tatan.core.Format;
import com.shotaarakawa.tatan.core.Rhythm;
import com.shotaarakawa.tatan.core.Scorer;

import java.util.Arrays;

/**
 * リズムの譜面(1 小節 1 段)。拍の線・分割の目盛り・叩く音の丸を描き、
 * 練習中は再生位置のカーソルとタップの印、結果では音ごとの平均のずれ(+遅い / −早い)を描く。
 */
public final class RhythmView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Rhythm rhythm;
    /** 0〜1(-1 = 表示しない) */
    private double playhead = -1;
    /** タップの位置(パターン全体を 0〜1)と判定(0 ぴったり / 1 おしい / 2 ずれ / -1 余分) */
    private double[] tapPos = new double[0];
    private int[] tapJudge = new int[0];
    private int tapCount;
    /** 結果: 音ごとの平均のずれ ms(null = 練習中) */
    private double[] perNoteMs;
    private Scorer.Strictness strictness = Scorer.Strictness.NORMAL;
    private double beatMs = 500;
    private boolean dim;

    public RhythmView(Context c) {
        super(c);
    }

    public void setRhythm(Rhythm r, double beatMs) {
        rhythm = r;
        this.beatMs = beatMs;
        perNoteMs = null;
        clearTaps();
    }

    public void clearTaps() {
        tapCount = 0;
        invalidate();
    }

    public void addTap(double pos, int judge) {
        if (tapCount == tapPos.length) {
            tapPos = Arrays.copyOf(tapPos, Math.max(16, tapCount * 2));
            tapJudge = Arrays.copyOf(tapJudge, tapPos.length);
        }
        tapPos[tapCount] = pos;
        tapJudge[tapCount++] = judge;
        invalidate();
    }

    public void setPlayhead(double pos) {
        playhead = pos;
        invalidate();
    }

    /** クリックなしの小節の間は少し暗く */
    public void setDim(boolean d) {
        if (dim != d) {
            dim = d;
            invalidate();
        }
    }

    public void setResult(double[] perNoteMs, Scorer.Strictness s) {
        this.perNoteMs = perNoteMs == null ? null : perNoteMs.clone();
        strictness = s;
        playhead = -1;
        invalidate();
    }

    static int judgeColor(int j) {
        switch (j) {
            case 0: return Ui.OK;
            case 1: return Ui.AMBER;
            case 2: return Ui.DANGER;
            default: return Ui.MUTED;
        }
    }

    static int scoreColor(int score) {
        if (score >= Scorer.PASS) return Ui.OK;
        if (score >= 60) return Ui.AMBER;
        return Ui.DANGER;
    }

    @Override protected void onDraw(Canvas c) {
        if (rhythm == null) return;
        float d = getResources().getDisplayMetrics().density;
        float w = getWidth(), h = getHeight();
        int rows = rhythm.bars;
        float rowH = h / rows;
        float left = 14 * d, right = w - 14 * d;
        float span = right - left;
        int bpb = rhythm.beatsPerBar;
        paint.setAlpha(255);
        for (int r = 0; r < rows; r++) {
            float top = r * rowH;
            float cy = top + rowH * 0.55f;
            // 分割の目盛り
            for (int k = 0; k < bpb; k++) {
                int div = Math.max(1, rhythm.divisions[r * bpb + k]);
                for (int j = 0; j < div; j++) {
                    float x = left + span * (k + (float) j / div) / bpb;
                    paint.setColor(j == 0 ? Ui.MUTED : Ui.LINE);
                    paint.setStrokeWidth(j == 0 ? 2 * d : 1 * d);
                    float len = j == 0 ? rowH * 0.32f : rowH * 0.16f;
                    c.drawLine(x, cy - len, x, cy + len * 0.35f, paint); // 下側は短く(結果の数字と重ならない)
                }
            }
            paint.setColor(Ui.LINE);
            paint.setStrokeWidth(2 * d);
            c.drawLine(left, cy, right, cy, paint);
            c.drawLine(right, cy - rowH * 0.32f, right, cy + rowH * 0.32f, paint);
            // 拍の番号
            paint.setColor(Ui.MUTED);
            paint.setTextSize(11 * d);
            paint.setTextAlign(Paint.Align.LEFT);
            for (int k = 0; k < bpb; k++) {
                float x = left + span * k / bpb;
                c.drawText(Integer.toString(k + 1), x + 3 * d, top + 13 * d, paint);
            }
        }
        // 叩く音
        float rad = Math.min(11 * d, rowH * 0.14f);
        paint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < rhythm.onsets.length; i++) {
            double b = rhythm.onsets[i];
            int r = Math.min(rows - 1, (int) Math.floor(b / bpb));
            float cy = r * rowH + rowH * 0.55f;
            float x = left + (float) (span * (b - r * bpb) / bpb);
            int col = Ui.TEXT;
            if (perNoteMs != null) col = judgeColor(Scorer.judge(perNoteMs[i], strictness));
            paint.setColor(col);
            paint.setAlpha(dim ? 110 : 255);
            c.drawCircle(x, cy, rad, paint);
            paint.setAlpha(255);
            if (perNoteMs != null) {
                // 平均のずれを、拍の幅に合わせた矢印で(右 = 遅い)
                double ms = perNoteMs[i];
                paint.setTextSize(10 * d);
                if (Double.isNaN(ms)) {
                    paint.setColor(Ui.MUTED);
                    c.drawText("ミス", x, cy + rad + 14 * d, paint);
                } else {
                    float dx = (float) (span / bpb * (ms / beatMs));
                    paint.setStrokeWidth(3 * d);
                    c.drawLine(x, cy - rad - 6 * d, x + dx, cy - rad - 6 * d, paint);
                    c.drawText(Format.ms(ms).replace("ms", ""), x, cy + rad + 14 * d, paint);
                }
            }
        }
        // タップの印
        for (int t = 0; t < tapCount; t++) {
            double b = tapPos[t] * rhythm.lengthBeats();
            int r = Math.max(0, Math.min(rows - 1, (int) Math.floor(b / bpb)));
            float cy = r * rowH + rowH * 0.55f;
            float x = left + (float) (span * (b - r * bpb) / bpb);
            paint.setColor(tapJudge[t] < 0 ? Ui.MUTED : judgeColor(tapJudge[t]));
            paint.setStrokeWidth(3 * d);
            c.drawLine(x, cy - rowH * 0.36f, x, cy - rad - 2 * d, paint);
        }
        // カーソル
        if (playhead >= 0) {
            double b = playhead * rhythm.lengthBeats();
            int r = Math.max(0, Math.min(rows - 1, (int) Math.floor(b / bpb)));
            float x = left + (float) (span * (b - r * bpb) / bpb);
            paint.setColor(Ui.ACCENT);
            paint.setStrokeWidth(2 * d);
            c.drawLine(x, r * rowH + 4 * d, x, (r + 1) * rowH - 4 * d, paint);
        }
    }
}
