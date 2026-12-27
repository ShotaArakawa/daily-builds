package com.shotaarakawa.onteidrill.core;

import java.util.Arrays;

/**
 * 1 つの練習メニュー(主音からの半音数の並び+それぞれの長さ[拍])。
 * 主音(root)を変えると同じ形のまま上げ下げできる(ボイトレの「半音ずつ上げていく」練習)。
 */
public final class Exercise {
    public final String id;
    public final String name;
    public final String description;
    /** 主音からの半音数 */
    private final int[] steps;
    /** 各音の長さ(拍) */
    private final double[] beats;
    /** 無料版で使えるか */
    public final boolean free;

    public Exercise(String id, String name, String description, int[] steps, double[] beats, boolean free) {
        if (steps.length == 0 || steps.length != beats.length) throw new IllegalArgumentException("steps/beats");
        for (double b : beats) if (!(b > 0)) throw new IllegalArgumentException("beat must be > 0");
        this.id = id;
        this.name = name;
        this.description = description;
        this.steps = steps.clone();
        this.beats = beats.clone();
        this.free = free;
    }

    /** 全部同じ長さ、最後の音だけ lastBeats 拍。 */
    public static Exercise even(String id, String name, String description, int[] steps, double beat, double lastBeats, boolean free) {
        double[] b = new double[steps.length];
        Arrays.fill(b, beat);
        b[b.length - 1] = lastBeats;
        return new Exercise(id, name, description, steps, b, free);
    }

    public int size() { return steps.length; }
    public int step(int i) { return steps[i]; }
    public double beats(int i) { return beats[i]; }

    public double totalBeats() {
        double s = 0;
        for (double b : beats) s += b;
        return s;
    }

    public int lowest() {
        int m = Integer.MAX_VALUE;
        for (int s : steps) m = Math.min(m, s);
        return m;
    }

    public int highest() {
        int m = Integer.MIN_VALUE;
        for (int s : steps) m = Math.max(m, s);
        return m;
    }

    /** 「ド レ ミ ファ ソ …」(移動ド)。長い並びは途中を省く。 */
    public String doremiPreview() {
        StringBuilder b = new StringBuilder();
        int n = steps.length;
        for (int i = 0; i < n; i++) {
            if (n > 11 && i == 6) {
                b.append(" … ");
                i = n - 3;
            } else if (i > 0) {
                b.append(' ');
            }
            b.append(Notes.movableDo(steps[i]));
        }
        return b.toString();
    }
}
