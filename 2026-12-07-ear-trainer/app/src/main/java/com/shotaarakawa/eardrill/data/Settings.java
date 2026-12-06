package com.shotaarakawa.eardrill.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.shotaarakawa.eardrill.core.Course;

/** 設定(SharedPreferences "settings")。 */
public final class Settings {
    private final SharedPreferences prefs;

    public Settings(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public Course lastCourse() {
        return Course.byId(prefs.getString("last_course", Course.INTERVAL_INTRO.id));
    }

    public void setLastCourse(Course c) {
        prefs.edit().putString("last_course", c.id).apply();
    }

    /** 上級コース+広告非表示の買い切り購入済みか。 */
    public boolean isPro() {
        return prefs.getBoolean("pro", false);
    }

    public void setPro(boolean pro) {
        prefs.edit().putBoolean("pro", pro).apply();
    }
}
