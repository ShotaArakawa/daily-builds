package com.shotaarakawa.osaechord.core;

import java.util.ArrayList;
import java.util.List;

/**
 * コードダイアグラム(縦に弦・横にフレット)の図形を計算する。Android の View とプレビュー画像の両方がこれを描く。
 * 座標はピクセル、原点は左上。
 */
public final class DiagramLayout {
    private DiagramLayout() {}

    public enum Kind { LINE, DOT, BAR, TEXT, MUTE, OPEN }

    public enum Label { FINGER, DEGREE, NOTE, NONE }

    /** 色の役割(描く側が実際の色に置き換える) */
    public enum Role { GRID, NUT, DOT, ROOT, DOT_TEXT, MUTED, LABEL }

    public static final class Prim {
        public final Kind kind;
        public final Role role;
        public final float x1, y1, x2, y2, size;
        public final String text;

        Prim(Kind kind, Role role, float x1, float y1, float x2, float y2, float size, String text) {
            this.kind = kind;
            this.role = role;
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
            this.size = size;
            this.text = text;
        }
    }

    public static int visibleFrets(Voicing v) {
        int base = v.baseFret();
        return Math.max(4, Math.min(5, v.maxFret() - base + 1));
    }

    public static List<Prim> build(Voicing v, Tuning t, Chord chord, Label label, float w, float h) {
        List<Prim> p = new ArrayList<>();
        int n = t.strings();
        int base = v.baseFret();
        int frets = visibleFrets(v);
        float top = h * 0.16f, bottom = h * 0.88f, left = w * 0.2f, right = w * 0.9f;
        float sx = (right - left) / (n - 1);
        float fy = (bottom - top) / frets;
        float dotR = Math.min(sx, fy) * 0.38f;
        float line = Math.max(1f, w / 120f);

        // フレット線(一番上はナットなら太く)
        for (int i = 0; i <= frets; i++) {
            float y = top + i * fy;
            boolean nut = i == 0 && base == 1;
            p.add(new Prim(Kind.LINE, nut ? Role.NUT : Role.GRID, left, y, right, y, nut ? line * 4 : line, null));
        }
        for (int s = 0; s < n; s++) {
            float x = left + s * sx;
            p.add(new Prim(Kind.LINE, Role.GRID, x, top, x, bottom, line * (1.0f + (n - 1 - s) * 0.12f), null));
        }
        if (base > 1) {
            p.add(new Prim(Kind.TEXT, Role.LABEL, left - sx * 0.65f, top + fy * 0.5f, 0, 0, fy * 0.42f, base + "fr"));
        }
        // 上の × と ○
        float my = top - fy * 0.45f;
        float mr = Math.min(sx, fy) * 0.22f;
        for (int s = 0; s < n; s++) {
            float x = left + s * sx;
            if (v.frets[s] < 0) p.add(new Prim(Kind.MUTE, Role.MUTED, x - mr, my - mr, x + mr, my + mr, line * 1.6f, null));
            else if (v.frets[s] == 0) p.add(new Prim(Kind.OPEN, Role.GRID, x, my, 0, 0, mr, null));
        }
        // セーハ
        if (v.hasBarre()) {
            float y = top + (v.barreFret - base + 0.5f) * fy;
            p.add(new Prim(Kind.BAR, Role.DOT, left + v.barreFrom * sx - dotR, y - dotR * 0.8f,
                    left + v.barreTo * sx + dotR, y + dotR * 0.8f, dotR * 0.8f, null));
        }
        // 押さえる位置
        for (int s = 0; s < n; s++) {
            int f = v.frets[s];
            if (f <= 0) continue;
            float x = left + s * sx;
            float y = top + (f - base + 0.5f) * fy;
            int pc = Note.pc(t.open[s] + f);
            boolean root = chord != null && pc == chord.root;
            boolean underBarre = v.hasBarre() && f == v.barreFret && s >= v.barreFrom && s <= v.barreTo;
            if (!underBarre || s == v.barreFrom || label != Label.FINGER) {
                p.add(new Prim(Kind.DOT, root ? Role.ROOT : Role.DOT, x, y, 0, 0, dotR, null));
            }
            String txt = text(label, v, s, chord, pc);
            if (txt != null && (!underBarre || s == v.barreFrom || label != Label.FINGER)) {
                p.add(new Prim(Kind.TEXT, Role.DOT_TEXT, x, y, 0, 0, dotR * (txt.length() > 1 ? 1.0f : 1.25f), txt));
            }
        }
        // 開放弦の度数・音名は下に小さく
        if (label == Label.DEGREE || label == Label.NOTE) {
            for (int s = 0; s < n; s++) {
                if (v.frets[s] != 0) continue;
                int pc = Note.pc(t.open[s]);
                String txt = label == Label.NOTE ? Note.name(pc, chord != null && chord.flats) : chord == null ? null : Degree.label(chord, pc);
                if (txt != null) p.add(new Prim(Kind.TEXT, Role.LABEL, left + s * sx, bottom + fy * 0.42f, 0, 0, fy * 0.34f, txt));
            }
        }
        return p;
    }

    private static String text(Label label, Voicing v, int s, Chord chord, int pc) {
        switch (label) {
            case FINGER: return v.fingers[s] > 0 ? String.valueOf(v.fingers[s]) : null;
            case DEGREE: return chord == null ? null : Degree.label(chord, pc);
            case NOTE: return Note.name(pc, chord != null && chord.flats);
            default: return null;
        }
    }
}
