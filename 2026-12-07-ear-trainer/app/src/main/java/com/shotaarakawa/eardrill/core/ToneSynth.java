package com.shotaarakawa.eardrill.core;

/**
 * 出題音をコードで合成する(音源ファイル不要)。ピアノ風の減衰音:
 * 倍音6本、高い倍音ほど速く減衰、5ms アタック、末尾 40ms で 0 までリリース。
 * 出力は 16bit PCM モノラル。ピークを 0.8 に正規化するので和音でも音割れしない。
 */
public final class ToneSynth {
    public static final double MELODIC_NOTE_SEC = 0.85;
    public static final double ARPEGGIO_NOTE_SEC = 0.42;
    public static final double BLOCK_SEC = 1.6;
    static final double ATTACK_SEC = 0.005;
    static final double RELEASE_SEC = 0.04;
    static final double TAIL_SILENCE_SEC = 0.03;
    static final double PEAK = 0.8;

    private ToneSynth() {}

    public static double frequency(int midi) {
        return 440.0 * Math.pow(2.0, (midi - 69) / 12.0);
    }

    public static short[] render(Question q, int sampleRate) {
        return render(q.notes, q.style, sampleRate);
    }

    public static short[] render(int[] notes, Style style, int sampleRate) {
        double[] buf;
        switch (style) {
            case HARMONIC:
                buf = new double[samples(BLOCK_SEC + TAIL_SILENCE_SEC, sampleRate)];
                for (int n : notes) addNote(buf, 0, samples(BLOCK_SEC, sampleRate), n, sampleRate);
                break;
            case ARPEGGIO_THEN_BLOCK: {
                int step = samples(ARPEGGIO_NOTE_SEC, sampleRate);
                int arp = step * notes.length;
                buf = new double[arp + samples(BLOCK_SEC + TAIL_SILENCE_SEC, sampleRate)];
                for (int i = 0; i < notes.length; i++) addNote(buf, i * step, step, notes[i], sampleRate);
                for (int n : notes) addNote(buf, arp, samples(BLOCK_SEC, sampleRate), n, sampleRate);
                break;
            }
            default: { // ASCENDING / DESCENDING / MELODIC_RANDOM: notes の順に1音ずつ
                int step = samples(MELODIC_NOTE_SEC, sampleRate);
                buf = new double[step * notes.length + samples(TAIL_SILENCE_SEC, sampleRate)];
                for (int i = 0; i < notes.length; i++) addNote(buf, i * step, step, notes[i], sampleRate);
            }
        }
        return toPcm(buf);
    }

    static int samples(double sec, int sampleRate) {
        return (int) Math.round(sec * sampleRate);
    }

    private static void addNote(double[] buf, int start, int length, int midi, int sampleRate) {
        double f0 = frequency(midi);
        int attack = Math.max(1, samples(ATTACK_SEC, sampleRate));
        int release = Math.max(1, samples(RELEASE_SEC, sampleRate));
        double nyquist = sampleRate / 2.0;
        for (int h = 1; h <= 6; h++) {
            double f = f0 * h;
            if (f >= nyquist * 0.9) break;
            double amp = 1.0 / Math.pow(h, 1.4);
            double decay = 2.2 + 1.3 * h; // 高い倍音ほど速く消える
            double w = 2 * Math.PI * f / sampleRate;
            for (int i = 0; i < length && start + i < buf.length; i++) {
                double env = Math.exp(-decay * i / (double) sampleRate);
                if (i < attack) env *= (double) i / attack;
                int fromEnd = length - 1 - i;
                if (fromEnd < release) env *= (double) fromEnd / release;
                buf[start + i] += amp * env * Math.sin(w * i);
            }
        }
    }

    private static short[] toPcm(double[] buf) {
        double peak = 0;
        for (double v : buf) peak = Math.max(peak, Math.abs(v));
        double gain = peak > 0 ? PEAK / peak : 0;
        short[] out = new short[buf.length];
        for (int i = 0; i < buf.length; i++) out[i] = (short) Math.round(buf[i] * gain * 32767);
        return out;
    }
}
