package com.shotaarakawa.eardrill.core;

/** 1問分。notes は鳴らす順の MIDI ノート番号(HARMONIC/ブロックは低い順)。 */
public final class Question {
    public final Item answer;
    public final Style style;
    public final int[] notes;

    Question(Item answer, Style style, int[] notes) {
        this.answer = answer;
        this.style = style;
        this.notes = notes;
    }

    public int lowest() {
        int m = Integer.MAX_VALUE;
        for (int n : notes) m = Math.min(m, n);
        return m;
    }

    public int highest() {
        int m = Integer.MIN_VALUE;
        for (int n : notes) m = Math.max(m, n);
        return m;
    }
}
