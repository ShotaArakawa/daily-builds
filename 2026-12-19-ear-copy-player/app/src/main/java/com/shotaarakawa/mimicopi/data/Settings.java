package com.shotaarakawa.mimicopi.data;

import android.content.Context;
import android.content.SharedPreferences;

/** アプリ全体の設定(戻す秒数・ループ間の休み・Pro フラグ)。 */
public final class Settings {
    public static final String FILE = "settings";
    private final SharedPreferences p;

    public Settings(Context c) { p = c.getSharedPreferences(FILE, Context.MODE_PRIVATE); }

    /** 「◀ n秒」ボタンで戻す秒数(2/3/5/10) */
    public int backSeconds() { return p.getInt("back_sec", 5); }
    public void setBackSeconds(int v) { p.edit().putInt("back_sec", v).apply(); }

    /** 速度を落としているときは戻す量も縮める */
    public boolean scaleBackWithSpeed() { return p.getBoolean("back_scale", false); }
    public void setScaleBackWithSpeed(boolean v) { p.edit().putBoolean("back_scale", v).apply(); }

    /** ループで頭に戻るとき、少し休んでから再生(楽器を構え直す時間) */
    public int loopGapMs() { return p.getInt("loop_gap", 0); }
    public void setLoopGapMs(int v) { p.edit().putInt("loop_gap", v).apply(); }

    // 「だんだん速く」の設定(% と周回数)
    public int trainerStartPct() { return p.getInt("tr_start", 70); }
    public int trainerTargetPct() { return p.getInt("tr_target", 100); }
    public int trainerStepPct() { return p.getInt("tr_step", 5); }
    public int trainerLoops() { return p.getInt("tr_loops", 2); }
    public void setTrainer(int startPct, int targetPct, int stepPct, int loops) {
        p.edit().putInt("tr_start", startPct).putInt("tr_target", targetPct)
                .putInt("tr_step", stepPct).putInt("tr_loops", loops).apply();
    }

    public boolean isPro() { return p.getBoolean("pro", false); }
    public void setPro(boolean v) { p.edit().putBoolean("pro", v).apply(); }
}
