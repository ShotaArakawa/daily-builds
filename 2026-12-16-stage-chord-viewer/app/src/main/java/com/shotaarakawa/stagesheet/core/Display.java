package com.shotaarakawa.stagesheet.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * ステージでの表示の仕方(移調とカポ)。
 * 譜面に書かれたコードは「{capo:} の位置で押さえるフォーム」とみなす(カポなしの譜面なら実音)。
 * transpose: 実際に鳴るキーを何半音動かすか / stageCapo: 今日つけるカポ。
 */
public final class Display {
    public final int transpose;
    public final int stageCapo;
    private final Song song;
    private final int shift;
    private final boolean flat;

    /** かんたんに弾けるフォームのキー */
    static final List<String> EASY_MAJOR = Arrays.asList("C", "G", "D", "A", "E");
    static final List<String> EASY_MINOR = Arrays.asList("Am", "Em", "Dm");

    public Display(Song song, int transpose, int stageCapo) {
        this.song = song;
        this.transpose = transpose;
        this.stageCapo = Math.max(0, Math.min(11, stageCapo));
        this.shift = song.capo + transpose - this.stageCapo;
        String shape = shapeKey();
        int root = Chord.keyRoot(shape);
        this.flat = root >= 0 ? Chord.prefersFlat(root, Chord.isMinorKey(shape)) : writtenWithFlats(song);
    }

    /** 実際に鳴るキー */
    public String soundingKey() {
        String k = song.effectiveKey();
        return k.isEmpty() ? "" : Chord.transposeKey(k, song.capo + transpose);
    }

    /** 押さえるフォームのキー */
    public String shapeKey() {
        String k = song.effectiveKey();
        return k.isEmpty() ? "" : Chord.transposeKey(k, shift);
    }

    /** 画面に出すコード */
    public String chord(String written) {
        if (written == null) return null;
        return Chord.transpose(written, shift, flat);
    }

    /** 見出しの1行(「キー G(原曲+2)・カポ2: Fのフォーム・♩=120・3:45」) */
    public String summary() {
        List<String> parts = new ArrayList<>();
        String k = soundingKey();
        if (!k.isEmpty()) {
            String t = transpose == 0 ? "" : "(原曲" + (transpose > 0 ? "+" : "") + transpose + ")";
            parts.add("キー " + k + t);
        } else if (transpose != 0) {
            parts.add("移調 " + (transpose > 0 ? "+" : "") + transpose);
        }
        if (stageCapo > 0) parts.add("カポ" + stageCapo + (shapeKey().isEmpty() ? "" : ": " + shapeKey() + "のフォーム"));
        if (song.tempo > 0) parts.add("♩=" + song.tempo);
        if (song.durationSec > 0) parts.add(Durations.format(song.durationSec));
        return String.join("・", parts);
    }

    /** カポの候補(鳴るキーはそのまま、押さえやすいフォームになる位置)。0 を含め最大 max 個、カポの低い順 */
    public static List<Integer> capoOptions(String soundingKey, int max) {
        List<Integer> out = new ArrayList<>();
        if (Chord.keyRoot(soundingKey) < 0) return out;
        boolean minor = Chord.isMinorKey(soundingKey);
        for (int capo = 0; capo <= 7 && out.size() < max; capo++) {
            String shape = Chord.transposeKey(soundingKey, -capo);
            if ((minor ? EASY_MINOR : EASY_MAJOR).contains(shape)) out.add(capo);
        }
        return out;
    }

    private static boolean writtenWithFlats(Song s) {
        int flats = 0, sharps = 0;
        for (Song.Line l : s.lines) {
            for (Song.Segment seg : l.segments) {
                if (seg.chord == null || seg.chord.length() < 2) continue;
                char c = seg.chord.charAt(1);
                if (c == 'b') flats++;
                else if (c == '#') sharps++;
            }
        }
        return flats > sharps;
    }
}
