package com.shotaarakawa.rokuon.core;

/** 録音前のカウント(クリック音)。1 拍目だけ高い音。端末内で合成する。 */
public final class CountIn {
    private CountIn() {}

    public static final int MIN_BPM = 40, MAX_BPM = 240;

    public static int clampBpm(int bpm) { return Math.max(MIN_BPM, Math.min(MAX_BPM, bpm)); }

    public static long beatMs(int bpm) { return Math.round(60000.0 / clampBpm(bpm)); }

    /** beats 拍分のクリック(最後の拍の終わり=録音開始の瞬間) */
    public static short[] clicks(int bpm, int beats, int sampleRate) {
        long beatSamples = Math.round(sampleRate * 60.0 / clampBpm(bpm));
        short[] out = new short[(int) (beatSamples * beats)];
        int clickLen = sampleRate * 30 / 1000;
        for (int b = 0; b < beats; b++) {
            double freq = b == 0 ? 1760 : 1320;
            int off = (int) (beatSamples * b);
            for (int i = 0; i < clickLen && off + i < out.length; i++) {
                double env = Math.exp(-i / (sampleRate * 0.006));
                out[off + i] = (short) (Math.sin(2 * Math.PI * freq * i / sampleRate) * env * 0.6 * 32767);
            }
        }
        return out;
    }
}
