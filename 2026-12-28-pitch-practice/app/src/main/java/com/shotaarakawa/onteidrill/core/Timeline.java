package com.shotaarakawa.onteidrill.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 1 回の練習の時間割(ミリ秒、練習開始 = 0)。
 *
 * CALL_RESPONSE(お手本 → あなた・既定): お手本のフレーズを鳴らし、1 拍あけて同じフレーズを**音なしで**歌う。
 *   スピーカーの音をマイクが拾って採点が甘くなることがない(イヤホン不要)。
 * TOGETHER(一緒に・イヤホン推奨): 最初の音を 1 拍だけ聴いて、1 拍あけてお手本と一緒に歌う。
 */
public final class Timeline {
    public enum Mode { CALL_RESPONSE, TOGETHER }

    /** 1 つの音の区間 */
    public static final class Slot {
        public final int index;      // 練習メニューの何番目の音か
        public final int midi;
        public final long startMs;
        public final long endMs;
        /** 採点する区間か(false はお手本・最初の音の確認) */
        public final boolean scored;
        /** お手本の音を鳴らすか */
        public final boolean sounding;

        Slot(int index, int midi, long startMs, long endMs, boolean scored, boolean sounding) {
            this.index = index;
            this.midi = midi;
            this.startMs = startMs;
            this.endMs = endMs;
            this.scored = scored;
            this.sounding = sounding;
        }

        public long durationMs() { return endMs - startMs; }
    }

    public static final long LEAD_IN_MS = 600;
    public static final long TAIL_MS = 600;

    public final Exercise exercise;
    public final int root;
    public final int bpm;
    public final Mode mode;
    private final List<Slot> slots;
    /** 歌い始める時刻(「どうぞ」の合図) */
    public final long singStartMs;
    public final long totalMs;

    private Timeline(Exercise exercise, int root, int bpm, Mode mode, List<Slot> slots, long singStartMs, long totalMs) {
        this.exercise = exercise;
        this.root = root;
        this.bpm = bpm;
        this.mode = mode;
        this.slots = Collections.unmodifiableList(slots);
        this.singStartMs = singStartMs;
        this.totalMs = totalMs;
    }

    public static double beatMs(int bpm) { return 60000.0 / bpm; }

    public static Timeline build(Exercise ex, int root, int bpm, Mode mode) {
        if (bpm < 30 || bpm > 240) throw new IllegalArgumentException("bpm");
        double beat = beatMs(bpm);
        List<Slot> out = new ArrayList<>();
        double t = LEAD_IN_MS;
        if (mode == Mode.CALL_RESPONSE) {
            t = phrase(ex, root, beat, t, false, true, out);
        } else {
            long s = Math.round(t);
            t += beat;
            out.add(new Slot(0, root + ex.step(0), s, Math.round(t), false, true));
        }
        t += beat; // 1 拍あけて歌い始め
        long singStart = Math.round(t);
        t = phrase(ex, root, beat, t, true, mode == Mode.TOGETHER, out);
        return new Timeline(ex, root, bpm, mode, out, singStart, Math.round(t) + TAIL_MS);
    }

    private static double phrase(Exercise ex, int root, double beat, double t, boolean scored, boolean sounding, List<Slot> out) {
        for (int i = 0; i < ex.size(); i++) {
            long s = Math.round(t);
            t += ex.beats(i) * beat;
            out.add(new Slot(i, root + ex.step(i), s, Math.round(t), scored, sounding));
        }
        return t;
    }

    public List<Slot> slots() { return slots; }

    public List<Slot> scoredSlots() {
        List<Slot> r = new ArrayList<>();
        for (Slot s : slots) if (s.scored) r.add(s);
        return r;
    }

    /** その時刻に鳴っている/歌うべき区間。なければ null。 */
    public Slot at(long ms) {
        for (Slot s : slots) if (ms >= s.startMs && ms < s.endMs) return s;
        return null;
    }

    public int lowestMidi() { return root + exercise.lowest(); }
    public int highestMidi() { return root + exercise.highest(); }
}
