package com.shotaarakawa.rokuon.core;

/**
 * 録音の頭と終わりの無音(スマホを置く・録音ボタンを押す音までの間)を自動で切る。
 * 短い窓ごとの RMS がしきい値を超えた最初と最後の位置を探し、前後に少し余白を残す。
 */
public final class Trim {
    private Trim() {}

    public static final double DEFAULT_THRESHOLD_DB = -45;
    public static final int WINDOW_MS = 20;
    public static final int PAD_MS = 300;
    /** 切ったあとの最短の長さ(これより短くなるなら切らない) */
    public static final int MIN_KEEP_MS = 500;

    public static final class Range {
        public final int start, end;
        Range(int start, int end) { this.start = start; this.end = end; }
        public int length() { return end - start; }
    }

    /** 音がある範囲。全部無音なら null */
    public static Range find(short[] pcm, int sampleRate, double thresholdDb, int padMs) {
        int win = Math.max(1, sampleRate * WINDOW_MS / 1000);
        double thr = Math.pow(10, thresholdDb / 20);
        int first = -1, last = -1;
        for (int i = 0; i < pcm.length; i += win) {
            int to = Math.min(pcm.length, i + win);
            if (Level.rms(pcm, i, to) >= thr) {
                if (first < 0) first = i;
                last = to;
            }
        }
        if (first < 0) return null;
        int pad = sampleRate * padMs / 1000;
        return new Range(Math.max(0, first - pad), Math.min(pcm.length, last + pad));
    }

    /** 実際に切るかどうか(切る量が少ない・残りが短すぎるなら元のまま) */
    public static Range decide(short[] pcm, int sampleRate) {
        Range r = find(pcm, sampleRate, DEFAULT_THRESHOLD_DB, PAD_MS);
        if (r == null) return null;
        int minKeep = sampleRate * MIN_KEEP_MS / 1000;
        int removed = pcm.length - r.length();
        if (r.length() < minKeep || removed < sampleRate / 10) return null;
        return r;
    }
}
