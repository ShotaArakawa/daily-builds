package com.shotaarakawa.merchregi.data;

import android.content.Context;
import android.content.SharedPreferences;

/** いま物販中のイベントと Pro フラグ。 */
public final class Settings {
    public static final String FILE = "settings";
    private final SharedPreferences p;

    public Settings(Context c) { p = c.getSharedPreferences(FILE, Context.MODE_PRIVATE); }

    public long currentEventId() { return p.getLong("event", 0); }
    public void setCurrentEventId(long id) { p.edit().putLong("event", id).apply(); }

    public boolean isPro() { return p.getBoolean("pro", false); }
    public void setPro(boolean v) { p.edit().putBoolean("pro", v).apply(); }

    /** 残りわずかとみなす個数 */
    public int lowStockThreshold() { return p.getInt("low", 3); }
}
