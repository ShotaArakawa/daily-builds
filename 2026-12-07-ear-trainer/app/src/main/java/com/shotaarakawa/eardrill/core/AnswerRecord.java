package com.shotaarakawa.eardrill.core;

/** 保存済みの1解答。epochDay は端末タイムゾーンでの日付(LocalDate.toEpochDay)。 */
public final class AnswerRecord {
    public final long epochDay;
    public final String courseId;
    public final String itemKey;
    public final boolean correct;

    public AnswerRecord(long epochDay, String courseId, String itemKey, boolean correct) {
        this.epochDay = epochDay;
        this.courseId = courseId;
        this.itemKey = itemKey;
        this.correct = correct;
    }
}
