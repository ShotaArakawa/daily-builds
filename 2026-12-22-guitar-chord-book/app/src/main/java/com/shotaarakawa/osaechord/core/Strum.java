package com.shotaarakawa.osaechord.core;

import java.util.Random;

/**
 * 試聴用のストローク音を合成する(Karplus-Strong の弦モデル)。音源ファイルを持たないので APK が小さく、
 * どんな押さえ方・調弦でも鳴らせる。出力は 16bit モノラル PCM。
 */
public final class Strum {
    private Strum() {}

    public static double freq(int midi) { return 440.0 * Math.pow(2, (midi - 69) / 12.0); }

    /**
     * @param notes 鳴らす MIDI ノート(低い順に鳴らす=ダウンストローク。up=true なら高い順)
     * @param gapMs 弦ごとのずれ(ストロークの速さ)。0 で同時
     * @param seconds 全体の長さ
     */
    public static short[] render(int[] notes, int sampleRate, int gapMs, double seconds, boolean up) {
        int len = (int) Math.round(seconds * sampleRate);
        float[] mix = new float[len];
        Random rnd = new Random(7);
        int gap = gapMs * sampleRate / 1000;
        for (int k = 0; k < notes.length; k++) {
            int note = up ? notes[notes.length - 1 - k] : notes[k];
            pluck(mix, k * gap, freq(note), sampleRate, rnd);
        }
        // 正規化(弦の本数で音量が変わりすぎないように)+ゆるいソフトクリップ
        float peak = 1e-6f;
        for (float v : mix) peak = Math.max(peak, Math.abs(v));
        float g = 0.8f / peak;
        short[] out = new short[len];
        int fade = Math.min(len, sampleRate / 50);
        for (int i = 0; i < len; i++) {
            double v = Math.tanh(mix[i] * g * 1.1) / Math.tanh(1.1);
            if (i >= len - fade) v *= (len - 1 - i) / (double) fade;
            out[i] = (short) Math.round(v * 32000);
        }
        return out;
    }

    /** 1 本の弦をはじいて mix の start 以降に足す */
    static void pluck(float[] mix, int start, double f, int sr, Random rnd) {
        int period = Math.max(2, (int) Math.round(sr / f));
        float[] buf = new float[period];
        // ノイズをはじく位置っぽく軽くローパス(明るすぎない音に)
        float prev = 0;
        for (int i = 0; i < period; i++) {
            float x = (float) (rnd.nextDouble() * 2 - 1);
            prev = 0.6f * x + 0.4f * prev;
            buf[i] = prev;
        }
        // 減衰: 低い弦ほど長く鳴る
        float decay = (float) (0.996 + 0.0035 * Math.min(1.0, 110.0 / f));
        int idx = 0;
        for (int i = start; i < mix.length; i++) {
            int next = (idx + 1) % period;
            float y = decay * 0.5f * (buf[idx] + buf[next]);
            mix[i] += buf[idx];
            buf[idx] = y;
            idx = next;
        }
    }
}
