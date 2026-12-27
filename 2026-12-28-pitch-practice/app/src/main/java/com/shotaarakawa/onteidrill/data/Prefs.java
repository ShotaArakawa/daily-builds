package com.shotaarakawa.onteidrill.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.shotaarakawa.onteidrill.core.Scorer;
import com.shotaarakawa.onteidrill.core.Timeline;
import com.shotaarakawa.onteidrill.core.VoiceRange;

/** 設定(端末内の prefs.xml)。 */
public final class Prefs {
    private final SharedPreferences p;

    public Prefs(Context c) {
        p = c.getSharedPreferences("prefs", Context.MODE_PRIVATE);
    }

    public VoiceRange range() {
        String id = p.getString("range", "male");
        if ("custom".equals(id)) return VoiceRange.custom(p.getInt("low", 45), p.getInt("high", 65));
        return VoiceRange.preset(id);
    }

    public void setPreset(String id) { p.edit().putString("range", id).apply(); }

    public void setCustom(int low, int high) {
        p.edit().putString("range", "custom").putInt("low", low).putInt("high", high).apply();
    }

    public int bpm() { return p.getInt("bpm", 80); }
    public void setBpm(int v) { p.edit().putInt("bpm", v).apply(); }

    public Timeline.Mode mode() {
        return "together".equals(p.getString("mode", "call")) ? Timeline.Mode.TOGETHER : Timeline.Mode.CALL_RESPONSE;
    }

    public void setMode(Timeline.Mode m) { p.edit().putString("mode", m == Timeline.Mode.TOGETHER ? "together" : "call").apply(); }

    public Scorer.Strictness strictness() {
        try {
            return Scorer.Strictness.valueOf(p.getString("strict", "NORMAL"));
        } catch (IllegalArgumentException e) {
            return Scorer.Strictness.NORMAL;
        }
    }

    public void setStrictness(Scorer.Strictness s) { p.edit().putString("strict", s.name()).apply(); }

    public boolean octaveFree() { return p.getBoolean("octfree", true); }
    public void setOctaveFree(boolean v) { p.edit().putBoolean("octfree", v).apply(); }

    /** マイクの遅れ補正(ms)。歌った線が目標より右にずれるときに増やす */
    public int latencyMs() { return p.getInt("latency", 60); }
    public void setLatencyMs(int v) { p.edit().putInt("latency", v).apply(); }

    /** メニューごとの前回の主音(無ければ -1) */
    public int lastRoot(String exerciseId, String rangeId) { return p.getInt("root_" + rangeId + "_" + exerciseId, -1); }
    public void setLastRoot(String exerciseId, String rangeId, int root) { p.edit().putInt("root_" + rangeId + "_" + exerciseId, root).apply(); }

    public String customPattern() { return p.getString("pattern", "ドレミレド"); }
    public void setCustomPattern(String s) { p.edit().putString("pattern", s).apply(); }

    public boolean isPro() { return p.getBoolean("pro", false); }
    public void setPro(boolean v) { p.edit().putBoolean("pro", v).apply(); }
}
