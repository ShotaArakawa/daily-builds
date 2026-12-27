package com.shotaarakawa.onteidrill.core;

import java.util.ArrayList;
import java.util.List;

/**
 * 歌った音程(フレームごとの小数 MIDI 番号、無声は NaN)を、時間割の採点区間と照らし合わせて点数にする。
 *
 * - 各音の頭(最大 150ms・長さの 25%)と終わり(最大 80ms)は「入り・切り替え」なので数えない
 * - 目標から ±tolerance セント以内のフレームの割合 = その音の点数
 * - オクターブ違いを許すと、男性が女性の高さのお手本を 1 オクターブ下で歌っても正解になる
 * - ずれの傾向(全体に低め/高め、高い音で届かない)を出すため、近い(±300 セント)フレームのずれも集める
 */
public final class Scorer {
    public enum Strictness {
        EASY("やさしい", 50), NORMAL("ふつう", 30), STRICT("きびしい", 15);
        public final String label;
        public final double cents;
        Strictness(String label, double cents) { this.label = label; this.cents = cents; }
    }

    public static final long HEAD_GRACE_MS = 150;
    public static final long TAIL_GRACE_MS = 80;
    /** これより大きいずれは「別の音を歌った/検出ミス」として傾向の計算から外す */
    public static final double NEAR_CENTS = 300;

    /** 1 つの音の結果 */
    public static final class NoteResult {
        public final Timeline.Slot slot;
        int frames;
        int voiced;
        int hits;
        int near;
        double nearSum;

        NoteResult(Timeline.Slot slot) { this.slot = slot; }

        /** 0〜100 */
        public int score() { return frames == 0 ? 0 : (int) Math.round(100.0 * hits / frames); }
        public int frames() { return frames; }
        public double voicedRatio() { return frames == 0 ? 0 : (double) voiced / frames; }
        public boolean hasNear() { return near > 0; }
        /** 近いフレームの平均のずれ(セント、+ が高い)。近いフレームが無ければ NaN */
        public double meanCents() { return near == 0 ? Double.NaN : nearSum / near; }
    }

    private final Timeline timeline;
    private final double tolerance;
    private final boolean octaveFree;
    private final List<NoteResult> notes = new ArrayList<>();

    public Scorer(Timeline timeline, Strictness strictness, boolean octaveFree) {
        this.timeline = timeline;
        this.tolerance = strictness.cents;
        this.octaveFree = octaveFree;
        for (Timeline.Slot s : timeline.scoredSlots()) notes.add(new NoteResult(s));
    }

    /** 目標とのずれ(セント)。オクターブ違いを許すときは ±600 に折りたたむ。 */
    public static double cents(double sungMidi, int targetMidi, boolean octaveFree) {
        double c = (sungMidi - targetMidi) * 100.0;
        if (octaveFree) c -= 1200.0 * Math.round(c / 1200.0);
        return c;
    }

    /** tMs は練習開始からの時刻(遅れ補正済み)。midi は NaN で無声。 */
    public void add(long tMs, double midi) {
        for (NoteResult n : notes) {
            Timeline.Slot s = n.slot;
            long dur = s.durationMs();
            long head = Math.min(HEAD_GRACE_MS, dur / 4);
            long tail = Math.min(TAIL_GRACE_MS, dur / 8);
            if (tMs < s.startMs + head || tMs >= s.endMs - tail) continue;
            n.frames++;
            if (Double.isNaN(midi)) return;
            n.voiced++;
            double c = cents(midi, s.midi, octaveFree);
            if (Math.abs(c) <= tolerance) n.hits++;
            if (Math.abs(c) <= NEAR_CENTS) {
                n.near++;
                n.nearSum += c;
            }
            return;
        }
    }

    public List<NoteResult> notes() { return notes; }

    /** 全体の点数(音の長さで重み付け)。 */
    public int total() {
        double sum = 0, w = 0;
        for (NoteResult n : notes) {
            double d = n.slot.durationMs();
            sum += n.score() * d;
            w += d;
        }
        return w == 0 ? 0 : (int) Math.round(sum / w);
    }

    /** 全体の平均のずれ(近いフレームのみ)。 */
    public double meanCents() {
        double s = 0;
        int k = 0;
        for (NoteResult n : notes) {
            s += n.nearSum;
            k += n.near;
        }
        return k == 0 ? Double.NaN : s / k;
    }

    /** 声が出ていたフレームの割合(マイクが遠い・小さいの判定用)。 */
    public double voicedRatio() {
        int f = 0, v = 0;
        for (NoteResult n : notes) {
            f += n.frames;
            v += n.voiced;
        }
        return f == 0 ? 0 : (double) v / f;
    }

    /** いちばん点数の低い音(同点なら先の音)。採点区間が無ければ null。 */
    public NoteResult weakest() {
        NoteResult w = null;
        for (NoteResult n : notes) if (w == null || n.score() < w.score()) w = n;
        return w;
    }

    /**
     * 高い音ほど低くなる(ぶら下がる)傾向: 練習の上半分の音の平均ずれ − 下半分の平均ずれ(セント)。
     * 音の高さが 1 種類しかない・データ不足なら NaN。
     */
    public double highNoteDrift() {
        int lo = timeline.lowestMidi(), hi = timeline.highestMidi();
        if (hi - lo < 3) return Double.NaN;
        double mid = (lo + hi) / 2.0;
        double us = 0, ls = 0;
        int uk = 0, lk = 0;
        for (NoteResult n : notes) {
            if (n.near == 0) continue;
            if (n.slot.midi > mid) { us += n.nearSum; uk += n.near; }
            else if (n.slot.midi < mid) { ls += n.nearSum; lk += n.near; }
        }
        if (uk == 0 || lk == 0) return Double.NaN;
        return us / uk - ls / lk;
    }

    /** 結果画面のひとこと(最大 3 行)。 */
    public List<String> advice() {
        List<String> out = new ArrayList<>();
        if (voicedRatio() < 0.3) {
            out.add("声があまり拾えていません。スマホを口から 30cm くらいに近づけて、はっきり声を出してみてください");
            return out;
        }
        double m = meanCents();
        if (!Double.isNaN(m)) {
            if (m <= -10) out.add("全体に少し低め(平均 " + Format.cents(m) + ")。音の頭で少し上を狙うつもりで");
            else if (m >= 10) out.add("全体に少し高め(平均 " + Format.cents(m) + ")。力まずに、置きにいくつもりで");
            else out.add("高すぎ・低すぎの偏りはほとんどありません(平均 " + Format.cents(m) + ")");
        }
        double d = highNoteDrift();
        if (!Double.isNaN(d) && d <= -15) out.add("高い音ほど低くなりがち(" + Format.cents(d) + ")。高い音の前に息をしっかり吸って");
        NoteResult w = weakest();
        if (w != null && notes.size() > 1 && w.score() < 70) {
            out.add(w.slot.index + 1 + "音目の「" + Notes.movableDo(timeline.exercise.step(w.slot.index)) + "」(" + Notes.karaoke(w.slot.midi) + ")が "
                    + w.score() + " 点。ここだけゆっくり確認すると伸びます");
        }
        return out;
    }

    public static String grade(int score) {
        if (score >= 90) return "ぴったり!";
        if (score >= 75) return "いい感じ";
        if (score >= 50) return "あと少し";
        return "ゆっくり確認しよう";
    }
}
