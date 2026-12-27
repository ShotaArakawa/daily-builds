package com.shotaarakawa.onteidrill.core;

/**
 * 音名と周波数の変換。MIDI ノート番号(A4=69=440Hz)を内部表現にする。
 *
 * カラオケ表記(日本の音域サイトで一般的な書き方)は「A で段が切り替わる」:
 * lowlowA(A0) … lowA(A1) … mid1A(A2) … mid2A(A3) … mid2C(C4=中央ド) … mid2G#(G#4) → hiA(A4=440Hz) → hiC(C5) …
 */
public final class Notes {
    public static final double A4_HZ = 440.0;
    public static final int A4_MIDI = 69;

    private static final String[] SHARP_FROM_C = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
    private static final String[] KARAOKE_PREFIX = {"lowlow", "low", "mid1", "mid2", "hi", "hihi", "hihihi"};

    private Notes() {}

    /** 周波数 → 小数の MIDI 番号(69.0 = A4)。0 以下は NaN。 */
    public static double hzToMidi(double hz) {
        if (!(hz > 0)) return Double.NaN;
        return A4_MIDI + 12.0 * Math.log(hz / A4_HZ) / Math.log(2.0);
    }

    public static double midiToHz(double midi) {
        return A4_HZ * Math.pow(2.0, (midi - A4_MIDI) / 12.0);
    }

    /** 最も近い半音からのずれ(セント、-50〜+50)。 */
    public static double centsOff(double midi) {
        return (midi - Math.round(midi)) * 100.0;
    }

    /** 国際式(C4 = 中央ド)。 */
    public static String scientific(int midi) {
        int pc = Math.floorMod(midi, 12);
        int octave = Math.floorDiv(midi, 12) - 1;
        return SHARP_FROM_C[pc] + octave;
    }

    /** カラオケ表記(hiC, mid2G など)。表記の範囲外(A0 未満・hihihiG# 超)は国際式で返す。 */
    public static String karaoke(int midi) {
        int fromA0 = midi - 21;
        int tier = Math.floorDiv(fromA0, 12);
        if (tier < 0 || tier >= KARAOKE_PREFIX.length) return scientific(midi);
        return KARAOKE_PREFIX[tier] + SHARP_FROM_C[Math.floorMod(midi, 12)];
    }

    /** 画面用: 「hiC (C5)」。 */
    public static String label(int midi) {
        return karaoke(midi) + " (" + scientific(midi) + ")";
    }

    private static final String[] DOREMI = {"ド", "ド#", "レ", "レ#", "ミ", "ファ", "ファ#", "ソ", "ソ#", "ラ", "ラ#", "シ"};

    /** 固定ド(C=ド)の音名。 */
    public static String doremi(int midi) {
        return DOREMI[Math.floorMod(midi, 12)];
    }

    /** 移動ド: 主音(root)をドとして数えた音名。オクターブ上は「高いド」のように付ける。 */
    public static String movableDo(int offsetFromRoot) {
        String n = DOREMI[Math.floorMod(offsetFromRoot, 12)];
        int oct = Math.floorDiv(offsetFromRoot, 12);
        if (oct > 0) return "高い" + n;
        if (oct < 0) return "低い" + n;
        return n;
    }

    /** 2 音の幅を「2オクターブ+3」の形の部品で返す: [オクターブ, 余りの半音]。 */
    public static int[] span(int low, int high) {
        int d = Math.max(0, high - low);
        return new int[]{d / 12, d % 12};
    }

    /**
     * カラオケ表記・国際式のどちらでも読み取る(音域サイトの「mid1G〜hiC」を貼れるように)。
     * 大文字小文字・全角を許容。読めなければ -1。
     */
    public static int parse(String text) {
        if (text == null) return -1;
        String s = toHalfWidth(text).trim().toLowerCase().replace("♯", "#").replace(" ", "");
        if (s.isEmpty()) return -1;
        // "hihi" が "hi" より先に一致するよう、最も長い接頭辞を採る
        String bestPrefix = null;
        int bestTier = -1;
        for (int tier = 0; tier < KARAOKE_PREFIX.length; tier++) {
            String p = KARAOKE_PREFIX[tier];
            if (s.startsWith(p) && (bestPrefix == null || p.length() > bestPrefix.length())) {
                bestPrefix = p;
                bestTier = tier;
            }
        }
        if (bestPrefix != null) {
            int pc = pitchClass(s.substring(bestPrefix.length()));
            if (pc < 0) return -1;
            // 段の中の位置は A からの距離
            int fromA = Math.floorMod(pc - 9, 12);
            return 21 + bestTier * 12 + fromA;
        }
        // 国際式: 音名 + オクターブ(例 C4, F#3, Bb2)
        int i = 1;
        if (s.length() > 1 && (s.charAt(1) == '#' || s.charAt(1) == 'b')) i = 2;
        if (s.length() <= i) return -1;
        int pc = pitchClass(s.substring(0, i));
        if (pc < 0) return -1;
        try {
            int octave = Integer.parseInt(s.substring(i));
            if (octave < 0 || octave > 9) return -1;
            return (octave + 1) * 12 + pc;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** "c" "c#" "db" → 0..11、それ以外 -1。 */
    private static int pitchClass(String s) {
        if (s.isEmpty() || s.length() > 2) return -1;
        int base;
        switch (s.charAt(0)) {
            case 'c': base = 0; break;
            case 'd': base = 2; break;
            case 'e': base = 4; break;
            case 'f': base = 5; break;
            case 'g': base = 7; break;
            case 'a': base = 9; break;
            case 'b': base = 11; break;
            default: return -1;
        }
        if (s.length() == 2) {
            if (s.charAt(1) == '#') base += 1;
            else if (s.charAt(1) == 'b') base -= 1;
            else return -1;
        }
        return Math.floorMod(base, 12);
    }

    private static String toHalfWidth(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            if (c >= '！' && c <= '～') b.append((char) (c - 0xFEE0));
            else if (c == '　') b.append(' ');
            else b.append(c);
        }
        return b.toString();
    }
}
