package com.shotaarakawa.eardrill.core;

/** 1オクターブ以内のインターバル(音程)。 */
public enum Interval implements Item {
    MIN2(1, "m2", "短2度"),
    MAJ2(2, "M2", "長2度"),
    MIN3(3, "m3", "短3度"),
    MAJ3(4, "M3", "長3度"),
    P4(5, "P4", "完全4度"),
    TRITONE(6, "TT", "増4度/減5度"),
    P5(7, "P5", "完全5度"),
    MIN6(8, "m6", "短6度"),
    MAJ6(9, "M6", "長6度"),
    MIN7(10, "m7", "短7度"),
    MAJ7(11, "M7", "長7度"),
    P8(12, "P8", "オクターブ");

    public final int semitones;
    private final String code;
    private final String ja;

    Interval(int semitones, String code, String ja) {
        this.semitones = semitones;
        this.code = code;
        this.ja = ja;
    }

    @Override public String key() { return "I:" + code; }
    @Override public int[] offsets() { return new int[] {0, semitones}; }
    @Override public String label(boolean japanese) { return japanese ? ja : code; }
}
