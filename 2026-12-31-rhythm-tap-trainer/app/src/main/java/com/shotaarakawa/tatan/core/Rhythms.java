package com.shotaarakawa.tatan.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 収録リズム。上 6 つが無料版。 */
public final class Rhythms {
    private Rhythms() {}

    private static final List<Rhythm> ALL;

    static {
        List<Rhythm> l = new ArrayList<>();
        // 無料
        add(l, "q", "4分音符", "まずはクリックにぴったり重ねる", "x x x x", 1, true);
        add(l, "e", "8分音符", "「イチト ニート」と数えながら", "xx xx xx xx", 1, true);
        add(l, "up", "裏拍(8分の裏)", "表は頭の中で数えて、裏だけ叩く", "-x -x -x -x", 2, true);
        add(l, "qe", "4分と8分", "タン タタ タン タタ", "x xx x xx", 2, true);
        add(l, "rest", "休符入り(2小節)", "休みの間もテンポを数え続ける", "x x - x | x - x x", 2, true);
        add(l, "t", "3連符", "「タタタ」を均等に。走りやすい", "xxx xxx xxx xxx", 3, true);
        // Pro
        add(l, "s", "16分音符", "手首を小さく、粒をそろえる", "xxxx xxxx xxxx xxxx", 3, false);
        add(l, "sup", "16分の裏", "「タ」の 2 つ目と 4 つ目だけ", "-x-x -x-x -x-x -x-x", 4, false);
        add(l, "tk", "タッカ(付点8分+16分)", "スキップのリズム。16 分を詰めすぎない", "x--x x--x x--x x--x", 3, false);
        add(l, "sync", "シンコペーション", "2 拍目の裏を食う。J-POP でよく出る", "x- -x -x x-", 3, false);
        add(l, "sh", "シャッフル(3連の中抜き)", "ハネる 8 分。後ろの音が遅れがち", "x-x x-x x-x x-x", 3, false);
        add(l, "nt", "16分の頭抜き(ンタタタ)", "頭を休んで、残り 3 つをそろえる", "-xxx -xxx -xxx -xxx", 4, false);
        add(l, "eb", "8ビートの表裏", "表 2 つ → 裏 1 つ。ドラムの基本形", "xx -x xx -x", 2, false);
        add(l, "mix", "16分ミックス", "16 分の中で抜けた所を数える", "x-xx x-xx xx-x x-x-", 4, false);
        add(l, "clave", "クラーベ(3-2)", "ラテンの基本。2 小節で 1 周", "x--- --x- ---- x--- | ---- x--- x--- ----", 4, false);
        add(l, "te", "3連と8分の切り替え", "3 連 2 拍 → 8 分 2 拍。境目で崩れない", "xxx xxx xx xx", 5, false);
        ALL = Collections.unmodifiableList(l);
    }

    private static void add(List<Rhythm> l, String id, String name, String hint, String notation, int level, boolean free) {
        l.add(RhythmParser.parse(id, name, hint, notation, level, free));
    }

    public static List<Rhythm> all() { return ALL; }

    public static Rhythm byId(String id) {
        for (Rhythm r : ALL) if (r.id.equals(id)) return r;
        return null;
    }

    /** 「4分音符」(テンポキープ練習・タイミング調整の既定) */
    public static Rhythm quarter() { return ALL.get(0); }
}
