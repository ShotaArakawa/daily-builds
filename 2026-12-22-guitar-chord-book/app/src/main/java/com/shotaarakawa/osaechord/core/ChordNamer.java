package com.shotaarakawa.osaechord.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 逆引き: 押さえた形(各弦のフレット)からコード名を当てる。候補を「ありそうな順」に返す。 */
public final class ChordNamer {
    private ChordNamer() {}

    public static final class Match implements Comparable<Match> {
        public final Chord chord;
        public final double score;
        Match(Chord chord, double score) { this.chord = chord; this.score = score; }
        @Override public int compareTo(Match o) { return Double.compare(score, o.score); }
        @Override public String toString() { return chord.name(); }
    }

    public static List<Match> name(int[] frets, Tuning t, int limit) {
        int mask = 0, lowestMidi = Integer.MAX_VALUE, bass = -1;
        for (int i = 0; i < frets.length; i++) {
            if (frets[i] < 0) continue;
            int m = t.open[i] + frets[i];
            mask |= 1 << Note.pc(m);
            if (m < lowestMidi) { lowestMidi = m; bass = Note.pc(m); }
        }
        List<Match> out = new ArrayList<>();
        if (Integer.bitCount(mask) < 2) return out;

        Map<String, Match> found = new LinkedHashMap<>();
        for (int root = 0; root < 12; root++) {
            if ((mask & (1 << root)) == 0) continue;
            for (ChordType ct : ChordType.ALL) {
                int full = 0, req = 0;
                for (int x : ct.tones) full |= 1 << Note.pc(root + x);
                for (int x : ct.required()) req |= 1 << Note.pc(root + x);
                double complexity = ct.chipOrder * 0.04 + (ct.tones.length - 3) * 0.3;
                int missing = Integer.bitCount(full & ~mask);
                // 1) 鳴っている音がすべて構成音
                if ((mask & ~full) == 0 && (mask & req) == req) {
                    double sc = complexity + missing * 0.6;
                    int b = -1;
                    if (t.bassMatters && bass != root) { b = bass; sc += 1.5; }
                    add(found, new Chord(root, ct, b, Chord.defaultFlats(root)), sc);
                }
                // 2) ベースだけが構成音の外(C/D のような分数コード)
                if (t.bassMatters && bass != root) {
                    int upper = upperMask(frets, t, bass);
                    if ((mask & ~full) == (1 << bass) && (upper & req) == req) {
                        add(found, new Chord(root, ct, bass, Chord.defaultFlats(root)), complexity + missing * 0.6 + 3.0);
                    }
                }
            }
        }
        out.addAll(found.values());
        Collections.sort(out);
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    /** ベース音以外で鳴っている音(同じ音名が上でも鳴っていればそれも含める) */
    private static int upperMask(int[] frets, Tuning t, int bassPc) {
        int lowest = Integer.MAX_VALUE, lowIdx = -1;
        for (int i = 0; i < frets.length; i++) {
            if (frets[i] < 0) continue;
            int m = t.open[i] + frets[i];
            if (m < lowest) { lowest = m; lowIdx = i; }
        }
        int mask = 0;
        for (int i = 0; i < frets.length; i++) if (frets[i] >= 0 && i != lowIdx) mask |= 1 << Note.pc(t.open[i] + frets[i]);
        return mask;
    }

    private static void add(Map<String, Match> found, Chord c, double score) {
        String k = c.name();
        Match old = found.get(k);
        if (old == null || score < old.score) found.put(k, new Match(c, score));
    }
}
