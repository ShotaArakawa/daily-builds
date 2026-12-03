package com.shotaarakawa.tempolog.data;

import android.content.Context;
import android.content.SharedPreferences;

/** 前回の設定を覚えておく(開いてすぐ同じテンポで練習を再開できるように)。 */
public final class Settings {
    private final SharedPreferences p;

    public Settings(Context ctx) {
        p = ctx.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public int bpm() { return p.getInt("bpm", 100); }
    public int beatsPerBar() { return p.getInt("beats", 4); }
    public int subdivision() { return p.getInt("sub", 1); }
    public boolean accent() { return p.getBoolean("accent", true); }
    public int sound() { return p.getInt("sound", 0); }
    public int volume() { return p.getInt("volume", 80); }
    public boolean clickOff() { return p.getBoolean("click_off", false); }
    public String lastItem() { return p.getString("item", ""); }
    /** 広告非表示を購入済みか(Play Billing 導入後は購入情報で上書きする)。 */
    public boolean isPro() { return p.getBoolean("pro", false); }

    public void save(int bpm, int beats, int sub, boolean accent, int sound, int volume,
                     boolean clickOff, String item) {
        p.edit().putInt("bpm", bpm).putInt("beats", beats).putInt("sub", sub)
                .putBoolean("accent", accent).putInt("sound", sound).putInt("volume", volume)
                .putBoolean("click_off", clickOff).putString("item", item).apply();
    }

    public void setPro(boolean pro) { p.edit().putBoolean("pro", pro).apply(); }
}
