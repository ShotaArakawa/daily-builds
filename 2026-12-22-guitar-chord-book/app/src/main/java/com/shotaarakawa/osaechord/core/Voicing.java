package com.shotaarakawa.osaechord.core;

import java.util.Arrays;

/** 1 つの押さえ方。frets[i] は弦 i のフレット(0=開放、-1=鳴らさない)。 */
public final class Voicing {
    public final int[] frets;
    /** 指番号(1=人差し指 … 4=小指、0=押さえない) */
    public final int[] fingers;
    /** セーハ(人差し指で複数弦を押さえる)のフレット。なければ 0 */
    public final int barreFret;
    public final int barreFrom;
    public final int barreTo;
    /** 小さいほど押さえやすい */
    public final double score;

    public Voicing(int[] frets, int[] fingers, int barreFret, int barreFrom, int barreTo, double score) {
        this.frets = frets;
        this.fingers = fingers;
        this.barreFret = barreFret;
        this.barreFrom = barreFrom;
        this.barreTo = barreTo;
        this.score = score;
    }

    public boolean hasBarre() { return barreFret > 0; }

    public int minFretted() {
        int m = Integer.MAX_VALUE;
        for (int f : frets) if (f > 0) m = Math.min(m, f);
        return m == Integer.MAX_VALUE ? 0 : m;
    }

    public int maxFret() {
        int m = 0;
        for (int f : frets) m = Math.max(m, f);
        return m;
    }

    /** 図の一番上に来るフレット。5 フレット以内に収まるならナット(1)から描く */
    public int baseFret() { return maxFret() <= 4 ? 1 : minFretted(); }

    /** 実際に鳴る MIDI ノート(低い順) */
    public int[] midi(Tuning t) {
        int n = 0;
        for (int f : frets) if (f >= 0) n++;
        int[] m = new int[n];
        int k = 0;
        for (int i = 0; i < frets.length; i++) if (frets[i] >= 0) m[k++] = t.open[i] + frets[i];
        Arrays.sort(m);
        return m;
    }

    /** "x32010"。10 フレット以上を含むときは "x-10-12-…" とハイフン区切り */
    public String code() {
        boolean wide = maxFret() >= 10;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < frets.length; i++) {
            if (wide && i > 0) b.append('-');
            b.append(frets[i] < 0 ? "x" : String.valueOf(frets[i]));
        }
        return b.toString();
    }

    /** code() の逆。読めなければ null */
    public static int[] parseCode(String code, int strings) {
        if (code == null) return null;
        String c = code.trim().toLowerCase();
        String[] parts;
        if (c.indexOf('-') >= 0 || c.indexOf(' ') >= 0) parts = c.split("[-\\s]+");
        else parts = c.split("");
        if (parts.length != strings) return null;
        int[] f = new int[strings];
        for (int i = 0; i < strings; i++) {
            if (parts[i].equals("x")) f[i] = -1;
            else {
                try { f[i] = Integer.parseInt(parts[i]); } catch (NumberFormatException e) { return null; }
                if (f[i] < 0 || f[i] > 24) return null;
            }
        }
        return f;
    }

    /** 押さえやすさを 3 段階で(画面のラベル用) */
    public String difficultyLabel() {
        switch (difficultyLevel()) {
            case 1: return "かんたん";
            case 2: return "ふつう";
            default: return "むずかしい";
        }
    }

    /** 1=かんたん 2=ふつう 3=むずかしい。セーハがある形は初心者には「かんたん」ではないので最低でも 2 */
    public int difficultyLevel() {
        int lv = score < 5.0 ? 1 : score < 8.5 ? 2 : 3;
        return hasBarre() ? Math.max(2, lv) : lv;
    }

    @Override public String toString() { return code(); }
}
