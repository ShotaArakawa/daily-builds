package com.shotaarakawa.eardrill.core;

/** 項目ごとの累計(解答数・正解数)。 */
public final class ItemScore {
    public final int attempts;
    public final int correct;

    public ItemScore(int attempts, int correct) {
        this.attempts = attempts;
        this.correct = correct;
    }

    /** 0〜1。未解答なら -1。 */
    public double accuracy() {
        return attempts == 0 ? -1 : (double) correct / attempts;
    }

    /** 苦手度(ラプラス補正した誤答率)。未解答は 0.5。 */
    public double weakness() {
        return (attempts - correct + 1.0) / (attempts + 2.0);
    }
}
