package com.shotaarakawa.rokuon.core;

/** 波形表示用に、列ごとの最大振幅(0..1)へ間引く。 */
public final class Waveform {
    private Waveform() {}

    public static float[] peaks(short[] pcm, int columns) {
        float[] out = new float[Math.max(0, columns)];
        if (pcm.length == 0 || columns <= 0) return out;
        for (int c = 0; c < columns; c++) {
            int from = (int) ((long) pcm.length * c / columns);
            int to = Math.max(from + 1, (int) ((long) pcm.length * (c + 1) / columns));
            out[c] = (float) Level.peak(pcm, from, Math.min(to, pcm.length));
        }
        return out;
    }

    /** 小さい音でも形が見えるように、最大値で正規化(無音はそのまま 0) */
    public static float[] normalized(float[] peaks) {
        float m = 0;
        for (float p : peaks) m = Math.max(m, p);
        float[] out = peaks.clone();
        if (m < 1e-4f) return out;
        for (int i = 0; i < out.length; i++) out[i] /= m;
        return out;
    }
}
