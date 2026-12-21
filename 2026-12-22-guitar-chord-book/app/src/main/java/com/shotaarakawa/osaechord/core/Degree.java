package com.shotaarakawa.osaechord.core;

/** 構成音の度数表記(R, 3, m3, 5, 7 …)。図の丸の中に指番号の代わりに出せる。 */
public final class Degree {
    private Degree() {}

    /** chord のルートから見た pc の度数。分数コードのベース(構成音外)は "B" */
    public static String label(Chord chord, int pc) {
        int iv = Note.pc(pc - chord.root);
        boolean inChord = false;
        for (int x : chord.type.tones) if (Note.pc(x) == iv) inChord = true;
        if (!inChord) return chord.bass == Note.pc(pc) ? "B" : "?";
        switch (iv) {
            case 0: return "R";
            case 1: return "b9";
            case 2: return "9";
            case 3: return "m3";
            case 4: return "3";
            case 5: return "4";
            case 6: return "b5";
            case 7: return "5";
            case 8: return "#5";
            case 9: return chord.type == ChordType.DIM7 ? "bb7" : "6";
            case 10: return "b7";
            default: return "7";
        }
    }
}
