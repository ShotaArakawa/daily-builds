package com.shotaarakawa.onteidrill.core;

/** テスト用: 「歌った声」を合成して、アプリと同じ手順(2048 窓・1024 ずらし・ならし・採点)で点数を出す。 */
final class Sim {
    static final int SR = 44100;
    static final int FRAME = 2048;
    static final int HOP = 1024;

    interface Voice {
        /** 時刻 ms に歌っている音(小数 MIDI)。NaN は無音 */
        double midiAt(long ms);
    }

    /** 採点区間をそのまま(+centsOff)歌う声。shiftSemis でオクターブ違いなど */
    static Voice following(Timeline tl, double centsOff, int shiftSemis) {
        return ms -> {
            for (Timeline.Slot s : tl.scoredSlots()) {
                if (ms >= s.startMs && ms < s.endMs) return s.midi + shiftSemis + centsOff / 100.0;
            }
            return Double.NaN;
        };
    }

    static float[] render(Voice v, long totalMs, double amp) {
        int n = (int) (totalMs / 1000.0 * SR);
        float[] out = new float[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            long ms = (long) (i * 1000.0 / SR);
            double m = v.midiAt(ms);
            if (Double.isNaN(m)) {
                phase = 0;
                continue;
            }
            double hz = Notes.midiToHz(m);
            phase += 2 * Math.PI * hz / SR;
            // 声っぽく倍音を少し
            out[i] = (float) (amp * (Math.sin(phase) + 0.4 * Math.sin(2 * phase) + 0.2 * Math.sin(3 * phase)) / 1.6);
        }
        return out;
    }

    static Scorer score(Timeline tl, Voice v, Scorer.Strictness st, boolean octaveFree) {
        float[] pcm = render(v, tl.totalMs, 0.3);
        Scorer sc = new Scorer(tl, st, octaveFree);
        PitchDetector det = new PitchDetector(SR, FRAME);
        PitchSmoother sm = new PitchSmoother();
        float[] frame = new float[FRAME];
        for (int end = FRAME; end <= pcm.length; end += HOP) {
            System.arraycopy(pcm, end - FRAME, frame, 0, FRAME);
            PitchResult r = det.detect(frame);
            double m = sm.push(r.voiced ? r.midi() : Double.NaN);
            // フレームの中心の時刻
            long t = Math.round((end - FRAME / 2.0) * 1000.0 / SR);
            sc.add(t, m);
        }
        return sc;
    }
}
