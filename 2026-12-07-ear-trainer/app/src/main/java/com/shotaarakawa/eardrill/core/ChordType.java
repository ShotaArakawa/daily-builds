package com.shotaarakawa.eardrill.core;

/** コードの種類(基本形で鳴らす)。 */
public enum ChordType implements Item {
    MAJOR("maj", "メジャー", "Major", 0, 4, 7),
    MINOR("m", "マイナー", "Minor", 0, 3, 7),
    DIM("dim", "ディミニッシュ", "dim", 0, 3, 6),
    AUG("aug", "オーギュメント", "aug", 0, 4, 8),
    SUS4("sus4", "サスフォー", "sus4", 0, 5, 7),
    MAJ7("M7", "メジャー7th", "maj7", 0, 4, 7, 11),
    DOM7("7", "セブンス", "7", 0, 4, 7, 10),
    MIN7("m7", "マイナー7th", "m7", 0, 3, 7, 10),
    MIN7B5("m7b5", "ハーフディミニッシュ", "m7(b5)", 0, 3, 6, 10),
    DIM7("dim7", "ディミニッシュ7th", "dim7", 0, 3, 6, 9);

    private final String code;
    private final String ja;
    private final String en;
    private final int[] offsets;

    ChordType(String code, String ja, String en, int... offsets) {
        this.code = code;
        this.ja = ja;
        this.en = en;
        this.offsets = offsets;
    }

    @Override public String key() { return "C:" + code; }
    @Override public int[] offsets() { return offsets.clone(); }
    @Override public String label(boolean japanese) { return japanese ? ja : en; }
}
