package com.shotaarakawa.eardrill.core;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 出題を作る。苦手な項目(誤答率が高い・未解答)ほど出やすく、同じ項目は2問続けない。
 * 音域は MIDI 48(C3)〜76(E5) に収め、最低音はランダムに移調する(絶対音での当て推量を防ぐ)。
 */
public final class QuestionGenerator {
    public static final int LOW_LIMIT = 48;
    public static final int HIGH_LIMIT = 76;

    private final Course course;
    private final Random random;
    private final Map<String, ItemScore> scores;
    private Item previous;

    public QuestionGenerator(Course course, Random random, Map<String, ItemScore> scores) {
        this.course = course;
        this.random = random;
        this.scores = scores == null ? Collections.<String, ItemScore>emptyMap() : scores;
    }

    /** 苦手度から出題の重みを決める: 1 + 3×苦手度(1.0〜4.0)。 */
    public double weightOf(Item item) {
        ItemScore s = scores.get(item.key());
        double weakness = s == null ? 0.5 : s.weakness();
        return 1.0 + 3.0 * weakness;
    }

    public Question next() {
        Item item = pickItem();
        previous = item;
        Style style = course.style;
        if (style == Style.MELODIC_RANDOM) {
            style = random.nextBoolean() ? Style.ASCENDING : Style.DESCENDING;
        }
        int span = item.span();
        int low = LOW_LIMIT + random.nextInt(HIGH_LIMIT - span - LOW_LIMIT + 1);
        int[] off = item.offsets();
        int[] notes = new int[off.length];
        for (int i = 0; i < off.length; i++) notes[i] = low + off[i];
        if (style == Style.DESCENDING) {
            for (int i = 0; i < notes.length / 2; i++) {
                int t = notes[i];
                notes[i] = notes[notes.length - 1 - i];
                notes[notes.length - 1 - i] = t;
            }
        }
        return new Question(item, style, notes);
    }

    private Item pickItem() {
        List<Item> items = course.items();
        double total = 0;
        for (Item it : items) if (allowed(it, items)) total += weightOf(it);
        double r = random.nextDouble() * total;
        Item last = null;
        for (Item it : items) {
            if (!allowed(it, items)) continue;
            last = it;
            r -= weightOf(it);
            if (r < 0) return it;
        }
        return last; // 浮動小数の端数対策
    }

    private boolean allowed(Item it, List<Item> items) {
        return items.size() < 2 || it != previous;
    }
}
