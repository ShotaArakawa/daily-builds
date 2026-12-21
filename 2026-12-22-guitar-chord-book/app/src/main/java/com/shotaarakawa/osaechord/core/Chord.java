package com.shotaarakawa.osaechord.core;

import java.util.ArrayList;
import java.util.List;

/** ルート+種類+(分数コードの)ベース音。表記ゆれ("Cmaj7" "C△7" "CM7")を吸収して読む。 */
public final class Chord {
    public final int root;
    public final ChordType type;
    /** 分数コードのベース音。なければ -1 */
    public final int bass;
    /** 表示でフラット表記を使うか(入力が "Bb" ならフラット) */
    public final boolean flats;

    public Chord(int root, ChordType type, int bass, boolean flats) {
        this.root = Note.pc(root);
        this.type = type;
        this.bass = bass < 0 ? -1 : Note.pc(bass);
        this.flats = flats;
    }

    public Chord(int root, ChordType type) { this(root, type, -1, defaultFlats(root)); }

    /** よく使う調の書き方に合わせる: Bb/Eb/Ab/Db はフラット、F#/C#/G# はシャープ。D# と A# は少ないので Eb/Bb に。 */
    public static boolean defaultFlats(int pc) {
        switch (Note.pc(pc)) {
            case 1: case 3: case 8: case 10: return true; // Db Eb Ab Bb
            default: return false;                       // F# は F# のまま(C# は Db 表記)
        }
    }

    /** 実際に鳴らすベース音(分数コードでなければルート) */
    public int bassPc() { return bass >= 0 ? bass : root; }

    public boolean isSlash() { return bass >= 0 && bass != root; }

    /** 構成音のピッチクラス(ルート基準の和音構成音+分数のベース) */
    public int toneMask() {
        int m = 0;
        for (int x : type.tones) m |= 1 << Note.pc(root + x);
        if (bass >= 0) m |= 1 << bass;
        return m;
    }

    public int requiredMask() {
        int m = 0;
        for (int x : type.required()) m |= 1 << Note.pc(root + x);
        if (bass >= 0) m |= 1 << bass;
        return m;
    }

    public int optionalMask() {
        int m = 0;
        for (int x : type.optional) m |= 1 << Note.pc(root + x);
        return m & ~requiredMask();
    }

    public Chord transpose(int semitones) {
        int r = Note.pc(root + semitones);
        return new Chord(r, type, bass < 0 ? -1 : Note.pc(bass + semitones), defaultFlats(r));
    }

    public Chord withFlats(boolean f) { return new Chord(root, type, bass, f); }

    public String name() {
        String s = Note.name(root, flats) + type.symbol;
        if (isSlash()) s += "/" + Note.name(bass, flats);
        return s;
    }

    @Override public String toString() { return name(); }

    @Override public boolean equals(Object o) {
        if (!(o instanceof Chord)) return false;
        Chord c = (Chord) o;
        return c.root == root && c.type == type && c.bass == bass;
    }

    @Override public int hashCode() { return root * 1000 + type.chipOrder * 13 + bass; }

    // ---- 読み取り ----

    /** 全角英数・記号を半角に */
    static String normalizeWidth(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '！' && c <= '～') c = (char) (c - 0xFEE0);
            else if (c == '　') c = ' ';
            else if (c == '＃') c = '#';
            b.append(c);
        }
        return b.toString();
    }

    /** サフィックスの表記ゆれをそろえる: maj→M、△/Δ→M、♭→b、-5→b5、括弧と空白を取る など */
    static String normalizeSuffix(String s) {
        String t = s.replace("♭", "b").replace("♯", "#").replace("△", "M").replace("Δ", "M")
                .replace("°", "o").replace("Ø", "ø")
                .replace("(", "").replace(")", "").replace(" ", "").replace(",", "");
        t = t.replace("Maj", "M").replace("maj", "M").replace("MAJ", "M").replace("min", "m").replace("Min", "m");
        t = t.replace("-5", "b5").replace("+5", "#5");
        if (t.equals("m7b5") || t.equals("mb5")) return t.equals("mb5") ? "dim" : "m7b5";
        if (t.equals("7+")) return "7#5";
        if (t.equals("mM")) return "mM7";
        return t;
    }

    /** "C" "Am7" "F#m7-5" "Bb△7" "D/F#" "C(add9)" "Ｇ７" などを読む。読めなければ null。 */
    public static Chord parse(String input) {
        if (input == null) return null;
        String s = normalizeWidth(input.trim());
        if (s.isEmpty()) return null;
        s = s.replace(" ", "").replace("6/9", "69").replaceAll("on(?=[A-Ga-g])", "/"); // "C on E" → "C/E"
        int[] r = Note.parsePrefix(s);
        if (r == null) return null;
        boolean flats = s.substring(1, r[1]).indexOf('b') >= 0 || s.substring(1, r[1]).indexOf('♭') >= 0;
        if (r[1] == 1) flats = defaultFlats(r[0]);
        String rest = s.substring(r[1]);
        int bass = -1;
        int slash = rest.lastIndexOf('/');
        if (slash >= 0) {
            String bs = rest.substring(slash + 1);
            bass = Note.parse(bs);
            if (bass < 0) return null;
            rest = rest.substring(0, slash);
        }
        ChordType type = ChordType.bySuffix(normalizeSuffix(rest));
        if (type == null) return null;
        return new Chord(r[0], type, bass, flats);
    }

    /** 曲のコード一覧("A E F#m D | Bm7 E7")を読む。読めなかった語は skipped に入れる。 */
    public static List<Chord> parseList(String text, List<String> skipped) {
        List<Chord> out = new ArrayList<>();
        if (text == null) return out;
        for (String tok : normalizeWidth(text).split("[\\s,、|｜→>\\[\\]]+")) {
            if (tok.isEmpty()) continue;
            Chord c = parse(tok);
            if (c != null) out.add(c);
            else if (skipped != null) skipped.add(tok);
        }
        return out;
    }
}
