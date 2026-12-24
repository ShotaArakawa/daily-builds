package com.shotaarakawa.rokuon.data;

import android.content.Context;
import android.content.SharedPreferences;

/** 設定(端末内のみ)。 */
public final class Prefs {
    private final SharedPreferences p;

    public Prefs(Context c) { p = c.getSharedPreferences("prefs", Context.MODE_PRIVATE); }

    public boolean isPro() { return p.getBoolean("pro", false); }
    public void setPro(boolean v) { p.edit().putBoolean("pro", v).apply(); }

    /** 録音の頭と終わりの無音を自動で切る */
    public boolean autoTrim() { return p.getBoolean("auto_trim", true); }
    public void setAutoTrim(boolean v) { p.edit().putBoolean("auto_trim", v).apply(); }

    /** 録音前のカウント拍数(0 = なし) */
    public int countInBeats() { return p.getInt("count_beats", 0); }
    public void setCountInBeats(int v) { p.edit().putInt("count_beats", v).apply(); }

    public int countInBpm() { return p.getInt("count_bpm", 100); }
    public void setCountInBpm(int v) { p.edit().putInt("count_bpm", v).apply(); }

    /** いま練習している曲名(新しいテイクに付く) */
    public String song() { return p.getString("song", ""); }
    public void setSong(String v) { p.edit().putString("song", v == null ? "" : v.trim()).apply(); }
}
