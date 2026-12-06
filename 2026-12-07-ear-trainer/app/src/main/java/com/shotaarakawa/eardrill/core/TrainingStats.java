package com.shotaarakawa.eardrill.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 解答記録から 連続日数・今日の解答数・項目別の正答率 を出す。
 * 「1日の目標」= 1セット(10問)。目標を達成した日だけ連続日数に数える。
 * 今日まだ達成していなくても、昨日まで続いていれば連続は途切れない扱い。
 */
public final class TrainingStats {
    public static final int DAILY_GOAL = DrillSession.DEFAULT_LENGTH;

    private final TreeMap<Long, Integer> perDay = new TreeMap<>();
    private final TreeMap<Long, Integer> correctPerDay = new TreeMap<>();
    private final Map<String, int[]> perItem = new HashMap<>();
    /** コース別(同じ M3 でも上行と同時では難しさが違うので分けて持つ)。キー: courseId + "|" + itemKey */
    private final Map<String, int[]> perCourseItem = new HashMap<>();

    public TrainingStats(List<AnswerRecord> records) {
        for (AnswerRecord r : records) {
            perDay.merge(r.epochDay, 1, Integer::sum);
            if (r.correct) correctPerDay.merge(r.epochDay, 1, Integer::sum);
            int[] s = perItem.computeIfAbsent(r.itemKey, k -> new int[2]);
            s[0]++;
            if (r.correct) s[1]++;
            int[] cs = perCourseItem.computeIfAbsent(r.courseId + "|" + r.itemKey, k -> new int[2]);
            cs[0]++;
            if (r.correct) cs[1]++;
        }
    }

    public int answeredOn(long day) {
        return perDay.getOrDefault(day, 0);
    }

    public boolean goalMet(long day) {
        return answeredOn(day) >= DAILY_GOAL;
    }

    public int streak(long today) {
        long d = goalMet(today) ? today : today - 1;
        int n = 0;
        while (goalMet(d)) {
            n++;
            d--;
        }
        return n;
    }

    public int bestStreak() {
        int best = 0, run = 0;
        long prev = Long.MIN_VALUE;
        for (Map.Entry<Long, Integer> e : perDay.entrySet()) {
            if (e.getValue() < DAILY_GOAL) {
                run = 0;
                prev = Long.MIN_VALUE;
                continue;
            }
            run = (prev != Long.MIN_VALUE && e.getKey() == prev + 1) ? run + 1 : 1;
            prev = e.getKey();
            best = Math.max(best, run);
        }
        return best;
    }

    /** 直近 days 日間(今日を含む)の正答率。解答がなければ -1。 */
    public double accuracyInLastDays(long today, int days) {
        int total = 0, ok = 0;
        for (long d = today - days + 1; d <= today; d++) {
            total += perDay.getOrDefault(d, 0);
            ok += correctPerDay.getOrDefault(d, 0);
        }
        return total == 0 ? -1 : (double) ok / total;
    }

    public int totalAnswers() {
        int t = 0;
        for (int v : perDay.values()) t += v;
        return t;
    }

    public ItemScore score(String itemKey) {
        int[] s = perItem.get(itemKey);
        return s == null ? new ItemScore(0, 0) : new ItemScore(s[0], s[1]);
    }

    /** コース内での項目別スコア。 */
    public ItemScore score(Course course, Item item) {
        int[] s = perCourseItem.get(course.id + "|" + item.key());
        return s == null ? new ItemScore(0, 0) : new ItemScore(s[0], s[1]);
    }

    /** QuestionGenerator に渡すコース内の項目別スコア(キーは itemKey)。 */
    public Map<String, ItemScore> scores(Course course) {
        Map<String, ItemScore> m = new HashMap<>();
        for (Item it : course.items()) {
            ItemScore s = score(course, it);
            if (s.attempts > 0) m.put(it.key(), s);
        }
        return m;
    }

    /** コース全体の正答率。解答がなければ -1。 */
    public double accuracy(Course course) {
        int a = 0, c = 0;
        for (Item it : course.items()) {
            ItemScore s = score(course, it);
            a += s.attempts;
            c += s.correct;
        }
        return a == 0 ? -1 : (double) c / a;
    }

    /** コース内で最も苦手な項目(解答3回以上のうち正答率最低)。なければ null。 */
    public Item weakest(Course course) {
        Item worst = null;
        double worstAcc = 2;
        for (Item it : course.items()) {
            ItemScore s = score(course, it);
            if (s.attempts < 3) continue;
            if (s.accuracy() < worstAcc) {
                worstAcc = s.accuracy();
                worst = it;
            }
        }
        return worst;
    }
}
