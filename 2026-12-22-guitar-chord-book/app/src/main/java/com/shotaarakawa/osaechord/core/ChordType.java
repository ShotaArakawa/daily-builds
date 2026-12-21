package com.shotaarakawa.osaechord.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * コードの種類(メジャー・m7 など)。構成音はルートからの半音数。
 * optional は省いてもよい音(4和音以上の 5 度など)。aliases は正規化後の表記(Chord.normalizeSuffix を参照)。
 */
public final class ChordType {
    public final String id;
    /** 表示用のサフィックス("m7(b5)" など) */
    public final String symbol;
    /** 日本語の読み・説明(画面の補足用) */
    public final String reading;
    public final int[] tones;
    public final int[] optional;
    final String[] aliases;
    /** 種類ボタンに並べる順(0 から)。-1 は並べない */
    public final int chipOrder;

    private ChordType(String id, String symbol, String reading, int[] tones, int[] optional, int chipOrder, String... aliases) {
        this.id = id;
        this.symbol = symbol;
        this.reading = reading;
        this.tones = tones;
        this.optional = optional;
        this.chipOrder = chipOrder;
        this.aliases = aliases;
    }

    private static int[] t(int... v) { return v; }

    public static final ChordType MAJOR = new ChordType("maj", "", "メジャー", t(0, 4, 7), t(), 0, "", "M", "maj");
    public static final ChordType MINOR = new ChordType("min", "m", "マイナー", t(0, 3, 7), t(), 1, "m", "-", "min");
    public static final ChordType SEVENTH = new ChordType("7", "7", "セブンス", t(0, 4, 7, 10), t(7), 2, "7", "dom7");
    public static final ChordType MAJ7 = new ChordType("M7", "M7", "メジャーセブンス", t(0, 4, 7, 11), t(7), 3, "M7");
    public static final ChordType MIN7 = new ChordType("m7", "m7", "マイナーセブンス", t(0, 3, 7, 10), t(7), 4, "m7", "-7");
    public static final ChordType SUS4 = new ChordType("sus4", "sus4", "サスフォー", t(0, 5, 7), t(), 5, "sus4", "sus");
    public static final ChordType ADD9 = new ChordType("add9", "add9", "アドナインス", t(0, 2, 4, 7), t(7), 6, "add9", "add2", "2");
    public static final ChordType DIM = new ChordType("dim", "dim", "ディミニッシュ", t(0, 3, 6), t(), 7, "dim", "o");
    public static final ChordType M7B5 = new ChordType("m7b5", "m7(b5)", "マイナーセブンス・フラットファイブ", t(0, 3, 6, 10), t(), 8, "m7b5", "m7-5", "ø", "ø7", "-7b5");
    public static final ChordType AUG = new ChordType("aug", "aug", "オーギュメント", t(0, 4, 8), t(), 9, "aug", "+", "#5");
    public static final ChordType SIX = new ChordType("6", "6", "シックス", t(0, 4, 7, 9), t(7), 10, "6");
    public static final ChordType MIN6 = new ChordType("m6", "m6", "マイナーシックス", t(0, 3, 7, 9), t(7), 11, "m6", "-6");
    public static final ChordType SUS2 = new ChordType("sus2", "sus2", "サスツー", t(0, 2, 7), t(), 12, "sus2");
    public static final ChordType SEVEN_SUS4 = new ChordType("7sus4", "7sus4", "セブンス・サスフォー", t(0, 5, 7, 10), t(7), 13, "7sus4", "7sus");
    public static final ChordType DIM7 = new ChordType("dim7", "dim7", "ディミニッシュセブンス", t(0, 3, 6, 9), t(), 14, "dim7", "o7");
    public static final ChordType MMAJ7 = new ChordType("mM7", "mM7", "マイナー・メジャーセブンス", t(0, 3, 7, 11), t(7), 15, "mM7", "-M7");
    public static final ChordType MADD9 = new ChordType("madd9", "madd9", "マイナー・アドナインス", t(0, 2, 3, 7), t(7), 16, "madd9", "madd2", "-add9");
    public static final ChordType NINE = new ChordType("9", "9", "ナインス", t(0, 2, 4, 7, 10), t(7), 17, "9", "7add9");
    public static final ChordType MAJ9 = new ChordType("M9", "M9", "メジャーナインス", t(0, 2, 4, 7, 11), t(7), 18, "M9");
    public static final ChordType MIN9 = new ChordType("m9", "m9", "マイナーナインス", t(0, 2, 3, 7, 10), t(7), 19, "m9", "-9");
    public static final ChordType SIX_NINE = new ChordType("69", "6(9)", "シックス・ナインス", t(0, 2, 4, 7, 9), t(7), 20, "69", "6add9");
    public static final ChordType AUG7 = new ChordType("aug7", "7(#5)", "セブンス・シャープファイブ", t(0, 4, 8, 10), t(), 21, "7#5", "aug7", "+7");
    public static final ChordType SEVEN_B9 = new ChordType("7b9", "7(b9)", "セブンス・フラットナインス", t(0, 1, 4, 7, 10), t(7), 22, "7b9");
    public static final ChordType POWER = new ChordType("5", "5", "パワーコード", t(0, 7), t(), 23, "5");

    public static final List<ChordType> ALL;
    static {
        List<ChordType> l = new ArrayList<>();
        Collections.addAll(l, MAJOR, MINOR, SEVENTH, MAJ7, MIN7, SUS4, ADD9, DIM, M7B5, AUG, SIX, MIN6, SUS2,
                SEVEN_SUS4, DIM7, MMAJ7, MADD9, NINE, MAJ9, MIN9, SIX_NINE, AUG7, SEVEN_B9, POWER);
        ALL = Collections.unmodifiableList(l);
    }

    /** 正規化済みサフィックスから種類を探す。見つからなければ null。 */
    public static ChordType bySuffix(String normalized) {
        for (ChordType ct : ALL) for (String a : ct.aliases) if (a.equals(normalized)) return ct;
        return null;
    }

    public static ChordType byId(String id) {
        for (ChordType ct : ALL) if (ct.id.equals(id)) return ct;
        return null;
    }

    /** 省けない音 */
    public int[] required() {
        int n = 0;
        for (int x : tones) if (!isOptional(x)) n++;
        int[] r = new int[n];
        int i = 0;
        for (int x : tones) if (!isOptional(x)) r[i++] = x;
        return r;
    }

    public boolean isOptional(int interval) {
        for (int o : optional) if (o == interval) return true;
        return false;
    }

    public boolean isMinorFamily() {
        for (int x : tones) if (x == 3) return true;
        return false;
    }
}
