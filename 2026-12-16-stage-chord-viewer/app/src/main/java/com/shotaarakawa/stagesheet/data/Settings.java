package com.shotaarakawa.stagesheet.data;

import android.content.Context;
import android.content.SharedPreferences;

/** いま使っているセトリ・音量ボタンでめくるか・Pro フラグ。 */
public final class Settings {
    public static final String FILE = "settings";
    private final SharedPreferences p;

    public Settings(Context c) { p = c.getSharedPreferences(FILE, Context.MODE_PRIVATE); }

    public long currentSetlistId() { return p.getLong("setlist", 0); }
    public void setCurrentSetlistId(long id) { p.edit().putLong("setlist", id).apply(); }

    /** 一覧で「セトリ」と「全曲」のどちらを見ているか */
    public boolean showAllSongs() { return p.getBoolean("all", false); }
    public void setShowAllSongs(boolean v) { p.edit().putBoolean("all", v).apply(); }

    public boolean volumeKeysTurnPages() { return p.getBoolean("volume_keys", false); }
    public void setVolumeKeysTurnPages(boolean v) { p.edit().putBoolean("volume_keys", v).apply(); }

    /** 画面タップでめくる(上半分=戻る/下半分=次へ) */
    public boolean tapToTurn() { return p.getBoolean("tap_turn", true); }
    public void setTapToTurn(boolean v) { p.edit().putBoolean("tap_turn", v).apply(); }

    public boolean seeded() { return p.getBoolean("seeded", false); }
    public void setSeeded() { p.edit().putBoolean("seeded", true).apply(); }

    public boolean isPro() { return p.getBoolean("pro", false); }
    public void setPro(boolean v) { p.edit().putBoolean("pro", v).apply(); }
}
