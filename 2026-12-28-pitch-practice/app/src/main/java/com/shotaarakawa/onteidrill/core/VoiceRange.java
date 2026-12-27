package com.shotaarakawa.onteidrill.core;

/**
 * 練習に使う「楽に出せる音域」。声のタイプのプリセットか、自分で測った最低音〜最高音。
 * 練習の主音(ドの高さ)はこの中に練習の形が収まるように選ぶ。
 */
public final class VoiceRange {
    public final String id;
    public final String label;
    public final int low;
    public final int high;

    public VoiceRange(String id, String label, int low, int high) {
        if (high - low < 5) throw new IllegalArgumentException("range too narrow");
        this.id = id;
        this.label = label;
        this.low = low;
        this.high = high;
    }

    /** 無理なく出しやすい範囲(地声中心。広めの人は「自分で入力」で)。 */
    public static final VoiceRange[] PRESETS = {
            new VoiceRange("male_low", "男性・低め", 40, 60),    // E2〜C4
            new VoiceRange("male", "男性", 45, 65),              // A2〜F4
            new VoiceRange("female", "女性", 53, 72),            // F3〜C5
            new VoiceRange("female_high", "女性・高め", 57, 77), // A3〜F5
    };

    public static VoiceRange preset(String id) {
        for (VoiceRange r : PRESETS) if (r.id.equals(id)) return r;
        return PRESETS[1];
    }

    /** 自分で測った音域(VoxRange などで)。狭すぎ・逆順は直す。 */
    public static VoiceRange custom(int a, int b) {
        int lo = Math.min(a, b), hi = Math.max(a, b);
        if (hi - lo < 5) hi = lo + 5;
        return new VoiceRange("custom", "自分の音域", lo, hi);
    }

    /** この練習を、音域の下から 1/3 くらいの楽な所から始める主音。収まらないときは下端に合わせる。 */
    public int suggestedRoot(Exercise ex) {
        int minRoot = low - ex.lowest();
        int maxRoot = high - ex.highest();
        if (maxRoot < minRoot) return minRoot;
        int room = maxRoot - minRoot;
        return minRoot + Math.round(room / 3f);
    }

    /** 主音を動かせる範囲(この外は声域を外れる)。[最低, 最高] */
    public int[] rootBounds(Exercise ex) {
        int minRoot = low - ex.lowest();
        int maxRoot = Math.max(minRoot, high - ex.highest());
        return new int[]{minRoot, maxRoot};
    }

    public boolean fits(Exercise ex, int root) {
        return root + ex.lowest() >= low && root + ex.highest() <= high;
    }

    /**
     * 「半音ずつ上げていく」(Pro)ときの主音の並び: start から 1 つずつ上げ、上端まで行ったら折り返して start まで下りる。
     * 往復しないときは上りだけ。最大 24 回。
     */
    public int[] ladder(Exercise ex, int start, boolean roundTrip) {
        int top = Math.max(start, high - ex.highest());
        int up = Math.min(top - start, 12);
        int count = roundTrip ? up * 2 + 1 : up + 1;
        int[] r = new int[count];
        for (int i = 0; i <= up; i++) r[i] = start + i;
        if (roundTrip) for (int i = 1; i <= up; i++) r[up + i] = start + up - i;
        return r;
    }

    public String describe() {
        return label + "(" + Notes.karaoke(low) + "〜" + Notes.karaoke(high) + ")";
    }
}
