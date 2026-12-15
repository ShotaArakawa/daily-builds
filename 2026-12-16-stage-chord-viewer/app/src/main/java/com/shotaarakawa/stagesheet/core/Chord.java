package com.shotaarakawa.stagesheet.core;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** コード名の判定・移調・キーの扱い(Android 非依存)。 */
public final class Chord {
    private Chord() {}

    private static final String[] SHARP = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};
    private static final String[] FLAT = {"C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B"};

    /** ルート + 変化記号 + 種類(ASCII のみ。「Aメロ」「Chorus」はコードにしない) + 分数コードのベース */
    private static final Pattern CHORD = Pattern.compile(
            "^([A-G])([#b]?)((?:maj|min|dim|aug|sus|add|omit|no|alt|m|M|[0-9]|[+\\-#b()°øΔ,.^])*)(?:/([A-G])([#b]?))?$");

    /** 全角や ♯♭ をそろえる(「Ｃ♯ｍ７」→「C#m7」)。 */
    public static String normalize(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '！' && c <= '～') c = (char) (c - '！' + '!');
            else if (c == '♯') c = '#';
            else if (c == '♭') c = 'b';
            else if (c == '　') c = ' ';
            b.append(c);
        }
        return b.toString().trim();
    }

    public static boolean isChord(String token) {
        return CHORD.matcher(normalize(token)).matches();
    }

    /** コード行に出てきても良い記号(移調しない) */
    public static boolean isChordLineSymbol(String token) {
        String t = normalize(token);
        return t.equals("|") || t.equals("||") || t.equals("/") || t.equals("-") || t.equals("%")
                || t.equalsIgnoreCase("N.C.") || t.equalsIgnoreCase("NC") || t.equals("x2") || t.equals("×2")
                || t.equals("(") || t.equals(")") || t.equals(":|") || t.equals("|:");
    }

    /** 音名(C, C#, Db…)→ 0〜11。読めなければ -1 */
    public static int semitone(String note) {
        String n = normalize(note);
        if (n.isEmpty()) return -1;
        int base;
        switch (n.charAt(0)) {
            case 'C': base = 0; break;
            case 'D': base = 2; break;
            case 'E': base = 4; break;
            case 'F': base = 5; break;
            case 'G': base = 7; break;
            case 'A': base = 9; break;
            case 'B': base = 11; break;
            default: return -1;
        }
        for (int i = 1; i < n.length(); i++) {
            char c = n.charAt(i);
            if (c == '#') base++;
            else if (c == 'b') base--;
            else break;
        }
        return ((base % 12) + 12) % 12;
    }

    public static String noteName(int semitone, boolean flat) {
        int s = ((semitone % 12) + 12) % 12;
        return flat ? FLAT[s] : SHARP[s];
    }

    /** コードを semis 半音ずらす。コードとして読めないものはそのまま返す。 */
    public static String transpose(String chord, int semis, boolean preferFlat) {
        String n = normalize(chord);
        Matcher m = CHORD.matcher(n);
        if (!m.matches()) return chord;
        if (semis % 12 == 0) return n;
        StringBuilder b = new StringBuilder();
        b.append(noteName(semitone(m.group(1) + m.group(2)) + semis, preferFlat));
        b.append(m.group(3));
        if (m.group(4) != null) {
            b.append('/').append(noteName(semitone(m.group(4) + m.group(5)) + semis, preferFlat));
        }
        return b.toString();
    }

    /** キー(「G」「Em」「Bb」)が短調か */
    public static boolean isMinorKey(String key) {
        Matcher m = CHORD.matcher(normalize(key));
        if (!m.matches()) return false;
        String q = m.group(3);
        return q.startsWith("m") && !q.startsWith("maj");
    }

    /** キーの根音(0〜11)。読めなければ -1 */
    public static int keyRoot(String key) {
        Matcher m = CHORD.matcher(normalize(key));
        if (!m.matches()) return -1;
        return semitone(m.group(1) + m.group(2));
    }

    /** そのキーで ♭ 表記が自然か(F, B♭, E♭, A♭, D♭ / Dm, Gm, Cm, Fm, B♭m, E♭m) */
    public static boolean prefersFlat(int root, boolean minor) {
        if (root < 0) return false;
        if (minor) return root == 2 || root == 7 || root == 0 || root == 5 || root == 10 || root == 3;
        return root == 5 || root == 10 || root == 3 || root == 8 || root == 1;
    }

    /** キー表記を移調する(「G」+2 →「A」、「Em」+1 →「Fm」) */
    public static String transposeKey(String key, int semis) {
        int root = keyRoot(key);
        if (root < 0) return key == null ? "" : key;
        boolean minor = isMinorKey(key);
        int r = ((root + semis) % 12 + 12) % 12;
        return noteName(r, prefersFlat(r, minor)) + (minor ? "m" : "");
    }
}
