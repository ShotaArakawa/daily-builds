package com.shotaarakawa.onteidrill.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 収録している練習メニュー。上 3 つが無料、残りは Pro。 */
public final class Exercises {
    private Exercises() {}

    private static final List<Exercise> ALL;

    static {
        List<Exercise> l = new ArrayList<>();
        l.add(Exercise.even("long", "ロングトーン", "1つの音をまっすぐ4拍のばす。音程の揺れ・ぶら下がりの確認に",
                new int[]{0}, 4, 4, true));
        l.add(Exercise.even("five", "5音スケール", "ドレミファソファミレド。いちばん基本の音階練習",
                new int[]{0, 2, 4, 5, 7, 5, 4, 2, 0}, 1, 2, true));
        l.add(Exercise.even("arp", "ドミソ(分散和音)", "ドミソミド。音の幅(3度・5度)をつかむ",
                new int[]{0, 4, 7, 4, 0}, 1, 2, true));
        l.add(Exercise.even("thirds", "3度ずつ", "ドミ・レファ・ミソ・ファレ・ド。音の跳び方に慣れる",
                new int[]{0, 4, 2, 5, 4, 7, 5, 2, 0}, 1, 2, false));
        l.add(Exercise.even("octave", "オクターブ跳躍", "ド→高いド→ド。高音への切り替え(地声・裏声)の練習",
                new int[]{0, 12, 0}, 2, 2, false));
        l.add(Exercise.even("scale", "1オクターブ音階", "ドレミファソラシド→ド。音域を広く使う",
                new int[]{0, 2, 4, 5, 7, 9, 11, 12, 11, 9, 7, 5, 4, 2, 0}, 1, 2, false));
        l.add(Exercise.even("minor", "短調の5音", "ラシドレミレドシラ。暗い曲の音程(短3度)に慣れる",
                new int[]{0, 2, 3, 5, 7, 5, 3, 2, 0}, 1, 2, false));
        l.add(Exercise.even("chroma", "半音階", "ド〜ソを半音ずつ上がって下りる。いちばん細かい音程の練習",
                new int[]{0, 1, 2, 3, 4, 5, 6, 7, 6, 5, 4, 3, 2, 1, 0}, 1, 2, false));
        ALL = Collections.unmodifiableList(l);
    }

    public static List<Exercise> all() { return ALL; }

    public static Exercise byId(String id) {
        for (Exercise e : ALL) if (e.id.equals(id)) return e;
        return null;
    }
}
