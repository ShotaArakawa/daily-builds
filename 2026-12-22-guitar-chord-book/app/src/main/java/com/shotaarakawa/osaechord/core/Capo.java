package com.shotaarakawa.osaechord.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * カポ換算。曲のコード(実際に鳴る音)とカポ位置から「押さえる形」を出し、
 * いちばん押さえやすくなるカポ位置を提案する。
 */
public final class Capo {
    private Capo() {}

    public static final int MAX_CAPO = 7;

    public static final class Option {
        public final int capo;
        /** 押さえる形のコード(曲のコードを capo だけ下げたもの) */
        public final List<Chord> shapes;
        /** それぞれのいちばん押さえやすい形(見つからなければ null) */
        public final List<Voicing> voicings;
        /** 合計の押さえにくさ(小さいほどよい) */
        public final double cost;
        /** 一番難しいコードの名前(説明用)。全部かんたんなら null */
        public final String hardest;

        Option(int capo, List<Chord> shapes, List<Voicing> voicings, double cost, String hardest) {
            this.capo = capo;
            this.shapes = shapes;
            this.voicings = voicings;
            this.cost = cost;
            this.hardest = hardest;
        }

        public int barreCount() {
            int n = 0;
            for (Voicing v : voicings) if (v == null || v.hasBarre()) n++;
            return n;
        }
    }

    /** 曲のコードを capo だけ下げた形にする */
    public static Chord shapeFor(Chord sounding, int capo) { return capo == 0 ? sounding : sounding.transpose(-capo); }

    /** 押さえる形+カポ位置から、実際に鳴るコード */
    public static Chord soundingFor(Chord shape, int capo) { return shape.transpose(capo); }

    /** カポ 0〜maxCapo のすべての案(capo 順)。同じコードは 1 回だけ数える */
    public static List<Option> options(List<Chord> song, Tuning t, int maxCapo) {
        Map<String, Voicing> cache = new HashMap<>();
        List<Option> out = new ArrayList<>();
        for (int k = 0; k <= maxCapo; k++) {
            List<Chord> shapes = new ArrayList<>();
            List<Voicing> vs = new ArrayList<>();
            double cost = 0;
            double worst = -1;
            String hardest = null;
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (Chord c : song) {
                Chord s = shapeFor(c, k);
                String key = t.id + ":" + s.name();
                Voicing v;
                if (cache.containsKey(key)) v = cache.get(key);
                else { v = VoicingFinder.easiest(s, t); cache.put(key, v); }
                shapes.add(s);
                vs.add(v);
                if (seen.add(s.name())) {
                    double sc = v == null ? 20 : Math.max(0, v.score);
                    cost += sc;
                    if (sc > worst) { worst = sc; hardest = s.name(); }
                }
            }
            if (worst < 5.0) hardest = null;
            // カポが高いほど音が細くなるので少しだけ不利に
            cost += k * 0.3;
            out.add(new Option(k, shapes, vs, cost, hardest));
        }
        return out;
    }

    /** いちばん押さえやすいカポ位置 */
    public static int best(List<Option> options) {
        int best = 0;
        for (Option o : options) if (o.cost < options.get(best).cost - 1e-9) best = o.capo;
        return best;
    }
}
