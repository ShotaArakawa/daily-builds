package com.shotaarakawa.tatan.core;

/**
 * 練習するリズム 1 つ。音の位置は「パターンの頭からの拍数」で持つ(BPM に依存しない)。
 * 記法は {@link RhythmParser} を参照(例: 「xx -x xx -x」= 8 分の表裏)。
 */
public final class Rhythm {
    public final String id;
    public final String name;
    /** 一行の説明・コツ */
    public final String hint;
    /** 元の記法(自分のリズムの保存・表示に使う) */
    public final String notation;
    /** 1 小節の拍数 */
    public final int beatsPerBar;
    /** 小節数 */
    public final int bars;
    /** 音の位置(拍)。昇順 */
    public final double[] onsets;
    /** 各音が拍の頭(表)か。false = 裏・途中 */
    public final boolean[] onBeat;
    /** 各拍の分割数(表示用。例: 8 分なら 2、3 連なら 3)。長さ = beatsPerBar × bars */
    public final int[] divisions;
    /** 難しさ 1〜5 */
    public final int level;
    /** 無料版で使えるか */
    public final boolean free;

    Rhythm(String id, String name, String hint, String notation, int beatsPerBar, int bars,
           double[] onsets, boolean[] onBeat, int[] divisions, int level, boolean free) {
        this.id = id;
        this.name = name;
        this.hint = hint;
        this.notation = notation;
        this.beatsPerBar = beatsPerBar;
        this.bars = bars;
        this.onsets = onsets;
        this.onBeat = onBeat;
        this.divisions = divisions;
        this.level = level;
        this.free = free;
    }

    /** パターン全体の長さ(拍) */
    public double lengthBeats() { return beatsPerBar * bars; }

    public int hits() { return onsets.length; }

    /** 名前などを差し替えた複製(ライブラリ・自分のリズム用) */
    public Rhythm with(String newId, String newName, String newHint, int newLevel, boolean newFree) {
        return new Rhythm(newId, newName, newHint, notation, beatsPerBar, bars, onsets, onBeat, divisions, newLevel, newFree);
    }
}
