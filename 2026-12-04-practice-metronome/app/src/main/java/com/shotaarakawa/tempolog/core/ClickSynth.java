package com.shotaarakawa.tempolog.core;

/**
 * クリック音(短いサイン波バースト)を 16bit PCM で生成する。音源ファイル不要で APK が軽い。
 */
public final class ClickSynth {

    public enum Sound { BEEP, WOOD }

    private ClickSynth() {}

    public static short[] render(MetronomeClock.TickType type, Sound sound, int sampleRate) {
        double freq;
        double gain;
        switch (type) {
            case ACCENT: freq = sound == Sound.WOOD ? 1800 : 1600; gain = 0.90; break;
            case BEAT:   freq = sound == Sound.WOOD ? 1200 : 1000; gain = 0.65; break;
            default:     freq = sound == Sound.WOOD ? 900 : 800;   gain = 0.35; break;
        }
        double lengthSec = sound == Sound.WOOD ? 0.020 : 0.035;
        double decay = sound == Sound.WOOD ? 220.0 : 120.0; // 1/秒
        int n = (int) Math.round(lengthSec * sampleRate);
        int attack = Math.max(1, sampleRate / 1000); // 1ms フェードイン(プチノイズ防止)
        int release = Math.max(1, sampleRate / 500); // 末尾 2ms でゼロへ
        short[] out = new short[n];
        for (int i = 0; i < n; i++) {
            double t = (double) i / sampleRate;
            double env = Math.exp(-decay * t);
            if (i < attack) env *= (double) i / attack;
            int fromEnd = n - 1 - i;
            if (fromEnd < release) env *= (double) fromEnd / release;
            double s = Math.sin(2 * Math.PI * freq * t);
            if (sound == Sound.WOOD) {
                // 倍音を少し足して木っぽいアタックに
                s = 0.7 * s + 0.3 * Math.sin(2 * Math.PI * freq * 2.7 * t);
            }
            out[i] = (short) Math.round(s * env * gain * Short.MAX_VALUE);
        }
        return out;
    }
}
