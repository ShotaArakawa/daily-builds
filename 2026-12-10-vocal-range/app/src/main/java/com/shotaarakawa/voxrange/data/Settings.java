package com.shotaarakawa.voxrange.data;

import android.content.Context;
import android.content.SharedPreferences;

/** 直近の自分の音域・キー計算で最後に入れた曲の音域・Pro 購入済みフラグ。 */
public final class Settings {
    public static final int NONE = -1;
    private final SharedPreferences prefs;

    public Settings(Context context) {
        prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public int myLow() { return prefs.getInt("my_low", NONE); }
    public int myHigh() { return prefs.getInt("my_high", NONE); }
    public boolean hasMyRange() { return myLow() != NONE && myHigh() != NONE; }

    public void setMyRange(int low, int high) {
        prefs.edit().putInt("my_low", low).putInt("my_high", high).apply();
    }

    public String songLowText() { return prefs.getString("song_low", ""); }
    public String songHighText() { return prefs.getString("song_high", ""); }

    public void setSongText(String low, String high) {
        prefs.edit().putString("song_low", low).putString("song_high", high).apply();
    }

    public boolean isPro() { return prefs.getBoolean("pro", false); }
    public void setPro(boolean pro) { prefs.edit().putBoolean("pro", pro).apply(); }
}
