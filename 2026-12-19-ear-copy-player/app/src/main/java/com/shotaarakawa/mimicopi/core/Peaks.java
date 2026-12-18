package com.shotaarakawa.mimicopi.core;

import java.util.Arrays;

/**
 * 波形表示用のピーク列を作る。デコードした PCM を流し込み、最後に表示幅ぶんのビンにまとめる。
 * 10ms ごとの最大振幅を貯めるので、10 分の曲でも 6 万個(240KB)程度で済む。
 */
public final class Peaks {
    private final int framesPerBlock;
    private float[] blocks = new float[4096];
    private int count;
    private int framesInBlock;
    private float blockMax;

    /** sampleRate は 1ch あたりのサンプルレート(44100 など)。 */
    public Peaks(int sampleRate) {
        this.framesPerBlock = Math.max(1, sampleRate / 100);
    }

    /**
     * インターリーブされた 16bit PCM(channels ch)を追加。各フレームは全チャンネルの最大絶対値。
     */
    public void addPcm16(short[] pcm, int length, int channels) {
        int ch = Math.max(1, channels);
        for (int i = 0; i + ch <= length; i += ch) {
            int m = 0;
            for (int c = 0; c < ch; c++) {
                int v = Math.abs((int) pcm[i + c]);
                if (v > m) m = v;
            }
            addFrame(m / 32768f);
        }
    }

    /** 1 フレーム(0..1 の絶対値)を追加。 */
    public void addFrame(float absValue) {
        if (absValue > blockMax) blockMax = absValue;
        if (++framesInBlock >= framesPerBlock) flushBlock();
    }

    private void flushBlock() {
        if (count == blocks.length) blocks = Arrays.copyOf(blocks, blocks.length * 2);
        blocks[count++] = Math.min(1f, blockMax);
        blockMax = 0;
        framesInBlock = 0;
    }

    /** 貯まった 10ms ブロックの数。 */
    public int blockCount() { return count + (framesInBlock > 0 ? 1 : 0); }

    /**
     * bins 個にまとめ、0..1 に正規化(最大を 1)。小さい音も見えるよう平方根で持ち上げる。
     * データがなければ全部 0。
     */
    public float[] toBins(int bins) {
        if (framesInBlock > 0) flushBlock();
        float[] out = new float[Math.max(1, bins)];
        if (count == 0) return out;
        for (int i = 0; i < out.length; i++) {
            int from = (int) ((long) i * count / out.length);
            int to = (int) ((long) (i + 1) * count / out.length);
            if (to <= from) to = Math.min(count, from + 1);
            float m = 0;
            for (int j = from; j < to; j++) if (blocks[j] > m) m = blocks[j];
            out[i] = m;
        }
        float max = 0;
        for (float v : out) if (v > max) max = v;
        if (max <= 0) return out;
        for (int i = 0; i < out.length; i++) out[i] = (float) Math.sqrt(out[i] / max);
        return out;
    }

    // ---- キャッシュ用: 0..255 のバイト列 ----

    public static byte[] quantize(float[] bins) {
        byte[] b = new byte[bins.length];
        for (int i = 0; i < bins.length; i++) {
            int v = Math.round(Math.max(0f, Math.min(1f, bins[i])) * 255f);
            b[i] = (byte) v;
        }
        return b;
    }

    public static float[] dequantize(byte[] b) {
        float[] f = new float[b.length];
        for (int i = 0; i < b.length; i++) f[i] = (b[i] & 0xFF) / 255f;
        return f;
    }
}
