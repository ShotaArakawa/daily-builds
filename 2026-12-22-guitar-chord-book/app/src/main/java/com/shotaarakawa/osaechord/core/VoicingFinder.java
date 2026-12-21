package com.shotaarakawa.osaechord.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * コードから押さえ方を自動で探す(手作りの表を持たないので、どんなルート・種類・分数コードでも出せる)。
 * 4 フレット幅の窓をずらしながら、各弦の候補(鳴らさない/開放/窓内で構成音になるフレット)を総当たりし、
 * 「構成音がそろう」「ベースがルート」「指 4 本で押さえられる」ものを残して押さえやすさ順に並べる。
 */
public final class VoicingFinder {
    private VoicingFinder() {}

    public static final int MAX_FRET = 15;
    /** 押さえる指の最大の開き(フレット数) */
    public static final int MAX_SPAN = 3;

    public static List<Voicing> find(Chord chord, Tuning t, int limit) {
        int allowed = chord.toneMask();
        int required = chord.requiredMask();
        int optional = chord.optionalMask();
        int bass = chord.bassPc();
        int n = t.strings();
        int minSounding = minSounding(chord, t);

        Map<String, Voicing> best = new HashMap<>();
        int[] cur = new int[n];
        for (int lo = 1; lo <= MAX_FRET - MAX_SPAN; lo++) {
            int[][] options = new int[n][];
            for (int s = 0; s < n; s++) options[s] = options(t.open[s], lo, allowed, t.allowMutes);
            search(0, options, cur, chord, t, required, optional, bass, minSounding, best);
        }
        List<Voicing> all = new ArrayList<>(best.values());
        Collections.sort(all, BY_SCORE);
        List<Voicing> out = new ArrayList<>();
        for (Voicing v : all) {
            if (isWorseSubset(v, out)) continue;
            out.add(v);
            if (out.size() >= limit) break;
        }
        return out;
    }

    /** いちばん押さえやすい形(なければ null) */
    public static Voicing easiest(Chord chord, Tuning t) {
        List<Voicing> l = find(chord, t, 1);
        return l.isEmpty() ? null : l.get(0);
    }

    static final Comparator<Voicing> BY_SCORE = new Comparator<Voicing>() {
        @Override public int compare(Voicing a, Voicing b) {
            int c = Double.compare(a.score, b.score);
            return c != 0 ? c : a.code().compareTo(b.code());
        }
    };

    static int minSounding(Chord chord, Tuning t) {
        if (!t.allowMutes) return t.strings();
        if (chord.type == ChordType.POWER) return 2;
        return Math.min(4, t.strings());
    }

    private static int[] options(int open, int lo, int allowed, boolean mutes) {
        int[] tmp = new int[2 + MAX_SPAN + 1];
        int k = 0;
        if (mutes) tmp[k++] = -1;
        if ((allowed & (1 << Note.pc(open))) != 0) tmp[k++] = 0;
        for (int f = lo; f <= lo + MAX_SPAN; f++) if ((allowed & (1 << Note.pc(open + f))) != 0) tmp[k++] = f;
        return Arrays.copyOf(tmp, k);
    }

    private static void search(int s, int[][] options, int[] cur, Chord chord, Tuning t, int required, int optional,
                               int bass, int minSounding, Map<String, Voicing> best) {
        if (s == cur.length) {
            Voicing v = evaluate(cur.clone(), chord, t, required, optional, bass, minSounding);
            if (v != null) {
                String key = v.code();
                Voicing old = best.get(key);
                if (old == null || v.score < old.score) best.put(key, v);
            }
            return;
        }
        for (int f : options[s]) {
            cur[s] = f;
            search(s + 1, options, cur, chord, t, required, optional, bass, minSounding, best);
        }
    }

    /** 押さえ方として成り立てば Voicing を返す(点数付き)。成り立たなければ null。 */
    static Voicing evaluate(int[] frets, Chord chord, Tuning t, int required, int optional, int bass, int minSounding) {
        int n = frets.length;
        int sounding = 0, mask = 0, first = -1, last = -1, lowestMidi = Integer.MAX_VALUE, lowestPc = -1;
        int minF = Integer.MAX_VALUE, maxF = 0;
        for (int i = 0; i < n; i++) {
            if (frets[i] < 0) continue;
            sounding++;
            if (first < 0) first = i;
            last = i;
            int m = t.open[i] + frets[i];
            mask |= 1 << Note.pc(m);
            if (m < lowestMidi) { lowestMidi = m; lowestPc = Note.pc(m); }
            if (frets[i] > 0) { minF = Math.min(minF, frets[i]); maxF = Math.max(maxF, frets[i]); }
        }
        if (sounding < minSounding) return null;
        if ((mask & required) != required) return null;
        if (t.bassMatters && lowestPc != bass) return null;
        if (minF != Integer.MAX_VALUE && maxF - minF > MAX_SPAN) return null;

        int interiorMutes = 0;
        for (int i = first; i <= last; i++) if (frets[i] < 0) interiorMutes++;
        int trailingMutes = n - 1 - last;
        boolean power = chord.type == ChordType.POWER;
        if (interiorMutes > 1 || (!power && trailingMutes > 1)) return null;

        Fingering fg = finger(frets);
        if (fg == null) return null;

        // ---- 点数(小さいほど押さえやすい) ----
        double score = fg.count;
        if (fg.barreFret > 0) score += fg.barreTo - fg.barreFrom >= 4 ? 2.5 : 1.2;
        if (minF != Integer.MAX_VALUE) {
            score += (minF - 1) * (t.allowMutes ? 0.35 : 0.5);
            score += (maxF - minF) * 0.6;
        }
        int opens = 0, mutes = 0;
        for (int f : frets) { if (f == 0) opens++; if (f < 0) mutes++; }
        score -= opens * 0.3;
        if (power) score += interiorMutes * 3.0 + Math.max(0, sounding - 3) * 0.8; // パワーコードは低音 2〜3 本で
        else score += mutes * 0.6 + interiorMutes * 3.0 + trailingMutes * 1.2;
        // 開放弦と高いポジションの組み合わせは響きが散りやすい
        if (opens > 0 && maxF >= 5) score += 0.8;
        // 押さえた弦にはさまれた開放弦(4 フレット以上を使う形)は教本に少ない変わった形になりやすい
        if (maxF >= 4) for (int i = first + 1; i < last; i++) if (frets[i] == 0 && hasFrettedBelow(frets, i) && hasFrettedAbove(frets, i)) score += 0.7;
        int missing = Integer.bitCount(optional & ~mask);
        score += missing * 0.5;
        score -= KnownShapes.bonus(chord, t, frets);
        // ギターはベースを 6 弦か 5 弦に置きたい
        if (t.bassMatters && first > 1) score += 0.8 * (first - 1);
        return new Voicing(frets, fg.fingers, fg.barreFret, fg.barreFrom, fg.barreTo, score);
    }

    private static boolean hasFrettedBelow(int[] f, int i) { for (int k = 0; k < i; k++) if (f[k] > 0) return true; return false; }

    private static boolean hasFrettedAbove(int[] f, int i) { for (int k = i + 1; k < f.length; k++) if (f[k] > 0) return true; return false; }

    /** コードを決めずに指の割り当てだけ求める(逆引きで自分が押さえた形の表示用)。押さえられなければ null */
    public static Voicing fingerOnly(int[] frets) {
        Fingering fg = finger(frets);
        if (fg == null) return null;
        return new Voicing(frets.clone(), fg.fingers, fg.barreFret, fg.barreFrom, fg.barreTo, fg.count);
    }

    static final class Fingering {
        int[] fingers;
        int count;
        int barreFret, barreFrom = -1, barreTo = -1;
    }

    /**
     * 指の割り当て。セーハなしで 4 本以内に収まればそれを、収まらなければ一番低いフレットをセーハにする。
     * 指番号は「フレットの低い順、同じフレットなら低い弦から」1, 2, 3, 4。
     */
    static Fingering finger(int[] frets) {
        int n = frets.length;
        int minF = Integer.MAX_VALUE, fretted = 0;
        for (int f : frets) if (f > 0) { fretted++; minF = Math.min(minF, f); }
        Fingering fg = new Fingering();
        fg.fingers = new int[n];
        if (fretted == 0) return fg;

        if (fretted <= 4) {
            assign(frets, fg.fingers, 1, -1, -1, -1);
            fg.count = fretted;
            return fg;
        }
        int from = -1, to = -1;
        for (int i = 0; i < n; i++) if (frets[i] == minF) { if (from < 0) from = i; to = i; }
        if (from == to) return null;
        for (int i = from; i <= to; i++) if (frets[i] < minF) return null; // セーハの下に開放弦・ミュートは置けない
        int others = 0;
        for (int i = 0; i < n; i++) if (frets[i] > minF) others++;
        if (1 + others > 4) return null;
        // 1 弦側まで伸ばせるなら伸ばす(実際の押さえ方に近い。下の弦もセーハで押さえられている扱い)
        int ext = to;
        while (ext + 1 < n && frets[ext + 1] >= minF) ext++;
        fg.barreFret = minF;
        fg.barreFrom = from;
        fg.barreTo = ext;
        for (int i = 0; i < n; i++) if (frets[i] == minF && i >= from && i <= ext) fg.fingers[i] = 1;
        assign(frets, fg.fingers, 2, minF, from, ext);
        fg.count = 1 + others;
        return fg;
    }

    private static void assign(int[] frets, int[] fingers, int startFinger, int barreFret, int from, int to) {
        int n = frets.length;
        Integer[] idx = new Integer[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        Arrays.sort(idx, (a, b) -> frets[a] != frets[b] ? Integer.compare(frets[a], frets[b]) : Integer.compare(a, b));
        int f = startFinger;
        for (int i : idx) {
            if (frets[i] <= 0) continue;
            if (barreFret > 0 && frets[i] == barreFret && i >= from && i <= to) continue;
            fingers[i] = f++;
        }
    }

    /** v が、より押さえやすい形から弦を減らしただけの形なら true(一覧が似た形で埋まらないように) */
    private static boolean isWorseSubset(Voicing v, List<Voicing> better) {
        for (Voicing b : better) {
            boolean subset = true, differs = false;
            for (int i = 0; i < v.frets.length; i++) {
                if (v.frets[i] == b.frets[i]) continue;
                if (v.frets[i] == -1) { differs = true; continue; }
                subset = false;
                break;
            }
            if (subset && differs) return true;
        }
        return false;
    }
}
