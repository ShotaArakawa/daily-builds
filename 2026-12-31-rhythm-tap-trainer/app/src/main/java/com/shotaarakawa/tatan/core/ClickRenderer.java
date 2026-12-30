package com.shotaarakawa.tatan.core;

import java.util.List;

/**
 * 時間割どおりのクリックを、サンプル単位の位置で書き出す(音声スレッドから呼ぶ。確保なし)。
 * バッファの切れ目をまたぐ音も途切れない。
 */
public final class ClickRenderer {
    private final long[] startFrame;
    private final int[] kind;
    private final float[][] sounds = new float[4][];
    private final long endFrame;
    private int next;
    /** 鳴っている途中の音(最大 4 つ重なる) */
    private final int[] activeIdx = new int[8];
    private int active;
    private float volume = 1f;

    /** leadFrames = 最初のクリックの前に置く無音(再生開始の揺れを吸収) */
    public ClickRenderer(List<Timeline.Click> clicks, double endMs, int sampleRate, long leadFrames, boolean guideSound) {
        startFrame = new long[clicks.size()];
        kind = new int[clicks.size()];
        for (int i = 0; i < clicks.size(); i++) {
            startFrame[i] = leadFrames + Math.round(clicks.get(i).timeMs * sampleRate / 1000.0);
            kind[i] = clicks.get(i).kind;
            if (!guideSound && kind[i] == Timeline.GUIDE) kind[i] = -1;
        }
        for (int k = 0; k < 4; k++) sounds[k] = ClickSynth.render(k, sampleRate);
        endFrame = leadFrames + Math.round(endMs * sampleRate / 1000.0) + sampleRate / 10;
    }

    public void setVolume(float v) { volume = Math.max(0f, Math.min(1f, v)); }

    public long endFrame() { return endFrame; }

    /** out[0..n) に frame 位置 from からの音を書く(モノラル)。終わったら false */
    public boolean render(float[] out, long from, int n) {
        for (int i = 0; i < n; i++) out[i] = 0f;
        long to = from + n;
        while (next < startFrame.length && startFrame[next] < to) {
            if (kind[next] >= 0 && active < activeIdx.length) activeIdx[active++] = next;
            next++;
        }
        int w = 0;
        for (int a = 0; a < active; a++) {
            int ci = activeIdx[a];
            float[] snd = sounds[kind[ci]];
            long s = startFrame[ci];
            int i0 = (int) Math.max(0, s - from);
            boolean done = false;
            for (int i = i0; i < n; i++) {
                long p = from + i - s;
                if (p >= snd.length) { done = true; break; }
                out[i] += snd[(int) p] * volume;
            }
            if (from + n - s >= snd.length) done = true;
            if (!done) activeIdx[w++] = ci;
        }
        active = w;
        for (int i = 0; i < n; i++) out[i] = Math.max(-1f, Math.min(1f, out[i]));
        return from < endFrame;
    }
}
