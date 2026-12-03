package com.shotaarakawa.tempolog.core;

/** 1回の練習記録。 */
public final class PracticeSession {
    public final long id;
    public final long startEpochMs;
    public final int durationSec;
    public final int bpm;
    /** 練習項目(曲名・教本の課題など)。空文字可。 */
    public final String item;

    public PracticeSession(long id, long startEpochMs, int durationSec, int bpm, String item) {
        this.id = id;
        this.startEpochMs = startEpochMs;
        this.durationSec = Math.max(0, durationSec);
        this.bpm = bpm;
        this.item = item == null ? "" : item.trim();
    }
}
