package com.shotaarakawa.osaechord.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.shotaarakawa.osaechord.core.DiagramLayout;
import com.shotaarakawa.osaechord.core.Favorites;
import com.shotaarakawa.osaechord.core.Tuning;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 設定とお気に入り・最近調べたコード(SharedPreferences。通信なし)。 */
public final class Prefs {
    public static final String FILE = "prefs";
    private static final int RECENT_MAX = 12;
    private final SharedPreferences p;

    public Prefs(Context c) { p = c.getSharedPreferences(FILE, Context.MODE_PRIVATE); }

    public Tuning tuning() { return Tuning.byId(p.getString("tuning", Tuning.GUITAR.id)); }
    public void setTuning(Tuning t) { p.edit().putString("tuning", t.id).apply(); }

    public DiagramLayout.Label label() {
        try { return DiagramLayout.Label.valueOf(p.getString("label", "FINGER")); }
        catch (IllegalArgumentException e) { return DiagramLayout.Label.FINGER; }
    }
    public void setLabel(DiagramLayout.Label l) { p.edit().putString("label", l.name()).apply(); }

    /** 左利き表示(図を左右反転) */
    public boolean lefty() { return p.getBoolean("lefty", false); }
    public void setLefty(boolean v) { p.edit().putBoolean("lefty", v).apply(); }

    /** 試聴をアップストロークにするか */
    public boolean upStroke() { return p.getBoolean("up", false); }
    public void setUpStroke(boolean v) { p.edit().putBoolean("up", v).apply(); }

    public Favorites favorites() { return Favorites.decode(p.getString("favorites", "")); }
    public void saveFavorites(Favorites f) { p.edit().putString("favorites", f.encode()).apply(); }

    public List<String> recents() {
        String s = p.getString("recents", "");
        List<String> l = new ArrayList<>();
        if (!s.isEmpty()) l.addAll(Arrays.asList(s.split("\n")));
        return l;
    }

    public void addRecent(String chordName) {
        List<String> l = recents();
        l.remove(chordName);
        l.add(0, chordName);
        while (l.size() > RECENT_MAX) l.remove(l.size() - 1);
        p.edit().putString("recents", String.join("\n", l)).apply();
    }

    /** カポ画面に最後に入れた曲のコード */
    public String capoText() { return p.getString("capo_text", ""); }
    public void setCapoText(String s) { p.edit().putString("capo_text", s).apply(); }

    public boolean isPro() { return p.getBoolean("pro", false); }
    public void setPro(boolean v) { p.edit().putBoolean("pro", v).apply(); }
}
