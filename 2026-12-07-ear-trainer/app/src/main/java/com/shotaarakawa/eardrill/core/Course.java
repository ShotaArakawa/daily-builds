package com.shotaarakawa.eardrill.core;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * コース一覧。pro=true は「上級コース」(買い切りで解放)。
 * id は保存・統計に使うので変更しない。
 */
public enum Course {
    INTERVAL_INTRO("int_intro", Style.ASCENDING, false,
            Interval.MAJ3, Interval.P4, Interval.P5, Interval.P8),
    INTERVAL_ALL("int_all", Style.MELODIC_RANDOM, false,
            Interval.MIN2, Interval.MAJ2, Interval.MIN3, Interval.MAJ3, Interval.P4, Interval.TRITONE,
            Interval.P5, Interval.MIN6, Interval.MAJ6, Interval.MIN7, Interval.MAJ7, Interval.P8),
    INTERVAL_HARMONIC("int_harm", Style.HARMONIC, true,
            Interval.MIN2, Interval.MAJ2, Interval.MIN3, Interval.MAJ3, Interval.P4, Interval.TRITONE,
            Interval.P5, Interval.MIN6, Interval.MAJ6, Interval.MIN7, Interval.MAJ7, Interval.P8),
    CHORD_MAJ_MIN("chord_mm", Style.ARPEGGIO_THEN_BLOCK, false,
            ChordType.MAJOR, ChordType.MINOR),
    CHORD_TRIADS("chord_tri", Style.HARMONIC, false,
            ChordType.MAJOR, ChordType.MINOR, ChordType.DIM, ChordType.AUG, ChordType.SUS4),
    CHORD_SEVENTHS("chord_7th", Style.HARMONIC, true,
            ChordType.MAJ7, ChordType.DOM7, ChordType.MIN7, ChordType.MIN7B5, ChordType.DIM7);

    public final String id;
    public final Style style;
    public final boolean pro;
    private final List<Item> items;

    Course(String id, Style style, boolean pro, Item... items) {
        this.id = id;
        this.style = style;
        this.pro = pro;
        this.items = Collections.unmodifiableList(Arrays.asList(items));
    }

    public List<Item> items() { return items; }

    public static Course byId(String id) {
        for (Course c : values()) if (c.id.equals(id)) return c;
        return INTERVAL_INTRO;
    }
}
