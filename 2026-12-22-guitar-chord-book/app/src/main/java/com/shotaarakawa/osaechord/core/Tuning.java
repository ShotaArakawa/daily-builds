package com.shotaarakawa.osaechord.core;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 楽器と調弦。open[0] は図の左端(ギターなら 6 弦=いちばん低い弦)。 */
public final class Tuning {
    public final String id;
    public final String label;
    public final int[] open;
    /** いちばん低い音をルート(分数コードならベース音)にする必要があるか。ウクレレ(Low-G ではない)は不要 */
    public final boolean bassMatters;
    /** 鳴らさない弦を使ってよいか(ウクレレは全弦鳴らすのが基本) */
    public final boolean allowMutes;
    /** Pro 版だけで使える調弦か */
    public final boolean pro;

    public Tuning(String id, String label, int[] open, boolean bassMatters, boolean allowMutes, boolean pro) {
        this.id = id;
        this.label = label;
        this.open = open;
        this.bassMatters = bassMatters;
        this.allowMutes = allowMutes;
        this.pro = pro;
    }

    public int strings() { return open.length; }

    /** 弦の呼び名(ギターは 6 弦〜1 弦、ウクレレは 4 弦〜1 弦) */
    public String stringName(int index) { return (open.length - index) + "弦"; }

    public static final Tuning GUITAR = new Tuning("guitar", "ギター", new int[] {40, 45, 50, 55, 59, 64}, true, true, false);
    public static final Tuning UKULELE = new Tuning("ukulele", "ウクレレ", new int[] {67, 60, 64, 69}, false, false, false);
    public static final Tuning DROP_D = new Tuning("dropd", "ギター(ドロップD)", new int[] {38, 45, 50, 55, 59, 64}, true, true, true);
    public static final Tuning OPEN_G = new Tuning("openg", "ギター(オープンG)", new int[] {38, 43, 50, 55, 59, 62}, true, true, true);

    public static final List<Tuning> ALL = Collections.unmodifiableList(Arrays.asList(GUITAR, UKULELE, DROP_D, OPEN_G));

    public static Tuning byId(String id) {
        for (Tuning t : ALL) if (t.id.equals(id)) return t;
        return GUITAR;
    }

    public String openNames() {
        StringBuilder b = new StringBuilder();
        for (int m : open) b.append(Note.name(m, false));
        return b.toString();
    }
}
