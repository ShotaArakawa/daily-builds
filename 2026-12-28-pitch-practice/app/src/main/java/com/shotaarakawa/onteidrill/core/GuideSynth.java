package com.shotaarakawa.onteidrill.core;

/**
 * お手本の音を 16bit PCM で作る(端末に音源を持たず、計算だけで鳴らす)。
 * 柔らかいオルガン風: 基音+2倍音 0.35+3倍音 0.12、頭 15ms で立ち上げ、終わり 60ms で消す(プチッと鳴らない)。
 * 歌い始め 1 拍前に短い合図音(高めのピッ)を 2 回入れる。
 */
public final class GuideSynth {
    public static final double ATTACK_S = 0.015;
    public static final double RELEASE_S = 0.06;
    public static final double LEVEL = 0.45;
    public static final double CUE_HZ = 1760;
    public static final double CUE_S = 0.04;

    private GuideSynth() {}

    public static short[] render(Timeline tl, int sampleRate) {
        int total = (int) Math.ceil(tl.totalMs / 1000.0 * sampleRate);
        float[] mix = new float[total];
        for (Timeline.Slot s : tl.slots()) {
            if (!s.sounding) continue;
            tone(mix, sampleRate, Notes.midiToHz(s.midi), s.startMs, s.endMs);
        }
        // 歌い始めの合図: 1 拍前と半拍前に「ピッ ピッ」(CALL_RESPONSE のみ。一緒に歌うときはお手本が合図になる)
        if (tl.mode == Timeline.Mode.CALL_RESPONSE) {
            double beat = Timeline.beatMs(tl.bpm);
            cue(mix, sampleRate, tl.singStartMs - beat * 0.5);
            cue(mix, sampleRate, tl.singStartMs - beat * 0.25);
        }
        short[] out = new short[total];
        for (int i = 0; i < total; i++) {
            float v = Math.max(-1f, Math.min(1f, mix[i]));
            out[i] = (short) Math.round(v * 32767);
        }
        return out;
    }

    /** 1 音だけ(音名をタップしたときの確認用)。 */
    public static short[] renderNote(int midi, long ms, int sampleRate) {
        float[] mix = new float[(int) Math.ceil(ms / 1000.0 * sampleRate)];
        tone(mix, sampleRate, Notes.midiToHz(midi), 0, ms);
        short[] out = new short[mix.length];
        for (int i = 0; i < mix.length; i++) out[i] = (short) Math.round(Math.max(-1f, Math.min(1f, mix[i])) * 32767);
        return out;
    }

    static void tone(float[] mix, int sr, double hz, long startMs, long endMs) {
        int a = (int) Math.round(startMs / 1000.0 * sr);
        int b = Math.min(mix.length, (int) Math.round(endMs / 1000.0 * sr));
        int len = b - a;
        if (len <= 0) return;
        int att = Math.max(1, (int) (ATTACK_S * sr));
        int rel = Math.max(1, Math.min(len / 2, (int) (RELEASE_S * sr)));
        double w = 2 * Math.PI * hz / sr;
        double norm = LEVEL / (1 + 0.35 + 0.12);
        for (int i = 0; i < len; i++) {
            double env = 1;
            if (i < att) env = (double) i / att;
            if (i >= len - rel) env = Math.min(env, (double) (len - 1 - i) / rel);
            double p = w * i;
            double v = Math.sin(p) + 0.35 * Math.sin(2 * p) + 0.12 * Math.sin(3 * p);
            mix[a + i] += (float) (v * env * norm);
        }
    }

    static void cue(float[] mix, int sr, double atMs) {
        int a = (int) Math.round(atMs / 1000.0 * sr);
        int len = (int) (CUE_S * sr);
        if (a < 0) return;
        for (int i = 0; i < len && a + i < mix.length; i++) {
            double env = Math.exp(-6.0 * i / len);
            mix[a + i] += (float) (0.25 * env * Math.sin(2 * Math.PI * CUE_HZ * i / sr));
        }
    }
}
