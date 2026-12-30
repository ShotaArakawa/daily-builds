package com.shotaarakawa.tatan.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.shotaarakawa.tatan.core.Ladder;
import com.shotaarakawa.tatan.core.Scorer;

/** 設定(端末内の prefs.xml)。 */
public final class Prefs {
    private final SharedPreferences p;

    public Prefs(Context c) {
        p = c.getSharedPreferences("prefs", Context.MODE_PRIVATE);
    }

    public String rhythmId() { return p.getString("rhythm", "q"); }
    public void setRhythmId(String id) { p.edit().putString("rhythm", id).apply(); }

    /** リズムごとの前回の BPM */
    public int bpm(String rhythmId) { return Ladder.clamp(p.getInt("bpm_" + rhythmId, 80)); }
    public void setBpm(String rhythmId, int v) { p.edit().putInt("bpm_" + rhythmId, Ladder.clamp(v)).apply(); }

    /** "drill" / "gap" */
    public String mode() { return p.getString("mode", "drill"); }
    public void setMode(String m) { p.edit().putString("mode", m).apply(); }

    public boolean guideFirst() { return p.getBoolean("guide", true); }
    public void setGuideFirst(boolean v) { p.edit().putBoolean("guide", v).apply(); }

    public int loops() { return p.getInt("loops", 4); }
    public void setLoops(int v) { p.edit().putInt("loops", v).apply(); }

    public int gapOn() { return p.getInt("gapOn", 2); }
    public int gapOff() { return p.getInt("gapOff", 2); }
    public void setGap(int on, int off) { p.edit().putInt("gapOn", on).putInt("gapOff", off).apply(); }

    public boolean autoLadder() { return p.getBoolean("ladder", false); }
    public void setAutoLadder(boolean v) { p.edit().putBoolean("ladder", v).apply(); }

    public Scorer.Strictness strictness() {
        try {
            return Scorer.Strictness.valueOf(p.getString("strict", "NORMAL"));
        } catch (IllegalArgumentException e) {
            return Scorer.Strictness.NORMAL;
        }
    }

    public void setStrictness(Scorer.Strictness s) { p.edit().putString("strict", s.name()).apply(); }

    /** タイミング調整(ms)。未調整のうちは calibrated() = false で、既定の 40ms を使う */
    public boolean calibrated() { return p.contains("latency"); }
    public int latencyMs() { return p.getInt("latency", 40); }
    public void setLatencyMs(int v) { p.edit().putInt("latency", v).apply(); }

    public String customRhythm() { return p.getString("custom", "x- -x -x x-"); }
    public void setCustomRhythm(String s) { p.edit().putString("custom", s).apply(); }

    public boolean isPro() { return p.getBoolean("pro", false); }
    public void setPro(boolean v) { p.edit().putBoolean("pro", v).apply(); }
}
