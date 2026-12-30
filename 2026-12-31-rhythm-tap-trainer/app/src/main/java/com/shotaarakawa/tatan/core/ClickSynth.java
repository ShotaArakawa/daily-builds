package com.shotaarakawa.tatan.core;

/** クリック音をコードで作る(音源ファイル不要)。 */
public final class ClickSynth {
    private ClickSynth() {}

    /** kind(Timeline.ACCENT など)ごとの短い音。立ち上がりはゼロから(プチッとしない) */
    public static float[] render(int kind, int sampleRate) {
        double freq, dur, gain, decay;
        switch (kind) {
            case Timeline.ACCENT: freq = 1760; dur = 0.035; gain = 0.9; decay = 120; break;
            case Timeline.COUNT: freq = 880; dur = 0.035; gain = 0.7; decay = 120; break;
            case Timeline.GUIDE: freq = 520; dur = 0.060; gain = 0.9; decay = 70; break;
            default: freq = 1320; dur = 0.030; gain = 0.6; decay = 140;
        }
        int n = (int) Math.round(dur * sampleRate);
        float[] out = new float[n];
        int attack = Math.max(1, sampleRate / 2000); // 0.5ms
        for (int i = 0; i < n; i++) {
            double t = (double) i / sampleRate;
            double env = Math.exp(-t * decay) * Math.min(1.0, (double) i / attack);
            double v = Math.sin(2 * Math.PI * freq * t);
            if (kind == Timeline.GUIDE) v = 0.7 * v + 0.3 * Math.sin(2 * Math.PI * freq * 2.76 * t); // 木魚っぽく
            double tail = Math.min(1.0, (double) (n - 1 - i) / attack);
            out[i] = (float) (gain * env * v * tail);
        }
        return out;
    }
}
