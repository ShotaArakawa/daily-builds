package com.shotaarakawa.merchregi.core;

/** 物販を出したイベント(ライブ・即売会など)。 */
public final class EventInfo {
    public final long id;
    public final String name;
    /** "2026-12-13" 形式 */
    public final String date;

    public EventInfo(long id, String name, String date) {
        this.id = id;
        this.name = name == null || name.trim().isEmpty() ? "イベント" : name.trim();
        this.date = date == null ? "" : date;
    }

    public String label() { return date.isEmpty() ? name : date + " " + name; }
}
