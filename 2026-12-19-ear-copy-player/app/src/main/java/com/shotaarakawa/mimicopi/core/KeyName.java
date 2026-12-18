package com.shotaarakawa.mimicopi.core;

/**
 * 原曲のキーを入れておくと、キー変更後のキー名を出す(例: 原曲 E♭ で -1 → D)。
 * 「Am」「F#m」「B♭」「Ebm」などを読める。
 */
public final class KeyName {
    private KeyName() {}

    private static final String[] SHARP = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
    private static final String[] FLAT = {"C", "D♭", "D", "E♭", "E", "F", "G♭", "G", "A♭", "A", "B♭", "B"};

    /** ルート音の番号(C=0)。読めなければ -1。 */
    public static int rootIndex(String key) {
        if (key == null) return -1;
        String s = key.trim();
        if (s.isEmpty()) return -1;
        int base;
        switch (Character.toUpperCase(s.charAt(0))) {
            case 'C': base = 0; break;
            case 'D': base = 2; break;
            case 'E': base = 4; break;
            case 'F': base = 5; break;
            case 'G': base = 7; break;
            case 'A': base = 9; break;
            case 'B': base = 11; break;
            default: return -1;
        }
        int i = 1;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '#' || c == '♯' || c == '＃') base++;
            else if (c == 'b' || c == '♭') base--;
            else break;
            i++;
        }
        String rest = s.substring(i).trim();
        if (!(rest.isEmpty() || rest.equals("m") || rest.equalsIgnoreCase("min") || rest.equals("minor") || rest.equalsIgnoreCase("maj") || rest.equals("major"))) return -1;
        return ((base % 12) + 12) % 12;
    }

    public static boolean isMinor(String key) {
        if (key == null) return false;
        String s = key.trim();
        return s.endsWith("m") || s.toLowerCase(java.util.Locale.ROOT).endsWith("min") || s.endsWith("minor");
    }

    /** 原曲キーを n 半音ずらしたキー名。原曲キーが読めなければ null。 */
    public static String shifted(String originalKey, int semitones) {
        int root = rootIndex(originalKey);
        if (root < 0) return null;
        boolean minor = isMinor(originalKey);
        int idx = ((root + semitones) % 12 + 12) % 12;
        // 慣用的な表記を選ぶ(F#/E♭/B♭/A♭/D♭ は ♭、短調は F#m/C#m/G#m を ♯)
        String name;
        if (minor) {
            name = (idx == 1 || idx == 6 || idx == 8) ? SHARP[idx] : FLAT[idx];
            if (idx == 3) name = "E♭";
            if (idx == 10) name = "B♭";
            return name + "m";
        }
        name = (idx == 6) ? "F#" : FLAT[idx];
        return name;
    }
}
