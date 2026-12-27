package com.shotaarakawa.onteidrill.core;

/**
 * 単音の歌声のピッチ検出(YIN 法: de Cheveigné & Kawahara 2002)。
 *
 * 1フレーム(例: 44.1kHz で 2048 サンプル)を受け取り、基本周波数と確からしさを返す。
 * 声の範囲(既定 60〜1400Hz = 男性の低音 B1 付近〜女性の高音 F6 付近)の外は探さない。
 * 無音・息・子音などで周期性が弱いときは「無声」を返す。
 */
public final class PitchDetector {
    public static final double DEFAULT_MIN_HZ = 60.0;
    public static final double DEFAULT_MAX_HZ = 1400.0;

    private final int sampleRate;
    private final int frameSize;
    private final int minTau;
    private final int maxTau;
    private final double[] diff;
    /** 累積平均正規化差分がこれ未満の最初の谷を周期とみなす。小さいほど厳しい。 */
    private double threshold = 0.15;
    /** これ未満の RMS は無音扱い(-40dBFS 付近)。 */
    private double silenceRms = 0.01;

    public PitchDetector(int sampleRate, int frameSize) {
        this(sampleRate, frameSize, DEFAULT_MIN_HZ, DEFAULT_MAX_HZ);
    }

    public PitchDetector(int sampleRate, int frameSize, double minHz, double maxHz) {
        if (sampleRate <= 0 || frameSize < 64) throw new IllegalArgumentException("bad sampleRate/frameSize");
        this.sampleRate = sampleRate;
        this.frameSize = frameSize;
        int half = frameSize / 2;
        this.minTau = Math.max(2, (int) Math.floor(sampleRate / maxHz));
        this.maxTau = (int) Math.ceil(sampleRate / minHz);
        // 最低周波数の周期が解析窓(フレームの半分)に入らないと低い声を取りこぼす
        if (maxTau > half - 1 || maxTau <= minTau + 2) throw new IllegalArgumentException("frame too short for minHz");
        this.diff = new double[maxTau + 2];
    }

    public int sampleRate() { return sampleRate; }
    public int frameSize() { return frameSize; }

    public void setThreshold(double t) { threshold = t; }
    public void setSilenceRms(double r) { silenceRms = r; }

    /** frame の先頭 frameSize サンプル(-1〜1)を解析する。 */
    public PitchResult detect(float[] frame) {
        if (frame.length < frameSize) throw new IllegalArgumentException("frame shorter than frameSize");
        double sumSq = 0;
        for (int i = 0; i < frameSize; i++) sumSq += frame[i] * frame[i];
        double rms = Math.sqrt(sumSq / frameSize);
        if (rms < silenceRms) return PitchResult.unvoiced(rms);

        int window = frameSize / 2;
        // 1) 差分関数 d(tau)
        for (int tau = 1; tau <= maxTau + 1; tau++) {
            double s = 0;
            for (int j = 0; j < window; j++) {
                double d = frame[j] - frame[j + tau];
                s += d * d;
            }
            diff[tau] = s;
        }
        // 2) 累積平均で正規化 d'(tau)
        diff[0] = 1;
        double running = 0;
        for (int tau = 1; tau <= maxTau + 1; tau++) {
            running += diff[tau];
            diff[tau] = running > 0 ? diff[tau] * tau / running : 1;
        }
        // 3) しきい値未満の最初の谷
        int tauEst = -1;
        for (int tau = minTau; tau <= maxTau; tau++) {
            if (diff[tau] < threshold) {
                while (tau + 1 <= maxTau && diff[tau + 1] < diff[tau]) tau++;
                tauEst = tau;
                break;
            }
        }
        if (tauEst < 0) return PitchResult.unvoiced(rms);

        // 4) 放物線補間でサブサンプル精度に
        double better = tauEst;
        if (tauEst > 1 && tauEst < maxTau + 1) {
            double a = diff[tauEst - 1], b = diff[tauEst], c = diff[tauEst + 1];
            double denom = a - 2 * b + c;
            if (denom != 0) {
                double shift = 0.5 * (a - c) / denom;
                if (Math.abs(shift) < 1) better = tauEst + shift;
            }
        }
        double hz = sampleRate / better;
        double clarity = Math.max(0, Math.min(1, 1 - diff[tauEst]));
        return PitchResult.voiced(hz, clarity, rms);
    }
}
