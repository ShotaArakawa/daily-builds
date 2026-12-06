package com.shotaarakawa.eardrill.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 1セット(既定10問・約5分)の進行。1問につき解答は1回。 */
public final class DrillSession {
    public static final int DEFAULT_LENGTH = 10;

    /** 1問の結果。 */
    public static final class Result {
        public final Question question;
        public final Item chosen;

        Result(Question question, Item chosen) {
            this.question = question;
            this.chosen = chosen;
        }

        public boolean correct() { return question.answer == chosen; }
    }

    private final QuestionGenerator generator;
    private final int length;
    private final List<Result> results = new ArrayList<>();
    private Question current;

    public DrillSession(QuestionGenerator generator, int length) {
        if (length < 1) throw new IllegalArgumentException("length");
        this.generator = generator;
        this.length = length;
        this.current = generator.next();
    }

    public Question current() { return current; }

    /** 何問目か(1始まり)。 */
    public int number() { return Math.min(results.size() + 1, length); }

    public int length() { return length; }

    /** 現在の問題に答える。正解なら true。答えたあと next() で次へ。 */
    public boolean answer(Item chosen) {
        if (isAnswered()) throw new IllegalStateException("already answered");
        Result r = new Result(current, chosen);
        results.add(r);
        return r.correct();
    }

    public boolean isAnswered() {
        return !results.isEmpty() && results.get(results.size() - 1).question == current;
    }

    /** 次の問題へ。最後の問題に答え終わっていれば false。 */
    public boolean next() {
        if (!isAnswered()) throw new IllegalStateException("not answered");
        if (results.size() >= length) return false;
        current = generator.next();
        return true;
    }

    public boolean isFinished() { return results.size() >= length; }

    public int correctCount() {
        int c = 0;
        for (Result r : results) if (r.correct()) c++;
        return c;
    }

    public List<Result> results() { return Collections.unmodifiableList(results); }

    /** 間違えた項目(重複なし、出題順)。 */
    public List<Item> missedItems() {
        List<Item> out = new ArrayList<>();
        for (Result r : results) if (!r.correct() && !out.contains(r.question.answer)) out.add(r.question.answer);
        return out;
    }
}
