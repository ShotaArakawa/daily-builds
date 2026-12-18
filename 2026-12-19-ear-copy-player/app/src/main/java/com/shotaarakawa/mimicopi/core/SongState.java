package com.shotaarakawa.mimicopi.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 曲ごとに覚えておく練習設定(速度・キー・ループ・ブックマーク・前回の位置・原曲キー/BPM)。
 * 次にその曲を開いたら続きから練習できる。保存はテキスト 1 本(encode/decode)。
 */
public final class SongState {
    public float speed = 1f;
    public int semitones = 0;
    public int cents = 0;
    public Loop loop = Loop.NONE;
    public long position = 0;
    /** 原曲キー(任意。例 "E♭")。入っていればキー変更後の名前を出す */
    public String originalKey = "";
    /** 原曲 BPM(任意)。入っていれば速度を BPM でも表示 */
    public float originalBpm = 0;
    private final List<Bookmark> bookmarks = new ArrayList<>();

    public List<Bookmark> bookmarks() { return Collections.unmodifiableList(bookmarks); }

    /** 開始位置順に追加。 */
    public void addBookmark(Bookmark b) {
        int i = 0;
        while (i < bookmarks.size() && bookmarks.get(i).start <= b.start) i++;
        bookmarks.add(i, b);
    }

    public void removeBookmark(int index) {
        if (index >= 0 && index < bookmarks.size()) bookmarks.remove(index);
    }

    public void replaceBookmark(int index, Bookmark b) {
        if (index < 0 || index >= bookmarks.size()) return;
        bookmarks.remove(index);
        addBookmark(b);
    }

    /** いまの位置を含む区間ブックマーク(表示用)。なければ -1。 */
    public int bookmarkAt(long pos) {
        for (int i = bookmarks.size() - 1; i >= 0; i--) {
            Bookmark b = bookmarks.get(i);
            if (b.isRange() && pos >= b.start && pos < b.end) return i;
        }
        return -1;
    }

    // ---- 保存形式: 1 行 1 項目の key=value。文字列は % エスケープ ----

    public String encode() {
        StringBuilder s = new StringBuilder();
        s.append("v=1\n");
        s.append("speed=").append(fmt(speed)).append('\n');
        s.append("semi=").append(semitones).append('\n');
        s.append("cents=").append(cents).append('\n');
        s.append("a=").append(loop.a).append('\n');
        s.append("b=").append(loop.b).append('\n');
        s.append("loop=").append(loop.enabled ? 1 : 0).append('\n');
        s.append("pos=").append(position).append('\n');
        s.append("key=").append(escape(originalKey)).append('\n');
        s.append("bpm=").append(fmt(originalBpm)).append('\n');
        for (Bookmark b : bookmarks) {
            s.append("bm=").append(b.start).append(',').append(b.end).append(',').append(escape(b.name)).append('\n');
        }
        return s.toString();
    }

    /** 壊れた行は読み飛ばす(古い版・手で編集されたデータでも開けるように)。 */
    public static SongState decode(String text) {
        SongState st = new SongState();
        if (text == null) return st;
        long a = Loop.UNSET, b = Loop.UNSET;
        boolean on = false;
        for (String line : text.split("\n")) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = line.substring(0, eq);
            String v = line.substring(eq + 1).trim();
            try {
                switch (k) {
                    case "speed": st.speed = Tempo.clampSpeed(Float.parseFloat(v)); break;
                    case "semi": st.semitones = Tempo.clampSemitones(Integer.parseInt(v)); break;
                    case "cents": st.cents = Tempo.clampCents(Integer.parseInt(v)); break;
                    case "a": a = Long.parseLong(v); break;
                    case "b": b = Long.parseLong(v); break;
                    case "loop": on = "1".equals(v); break;
                    case "pos": st.position = Math.max(0, Long.parseLong(v)); break;
                    case "key": st.originalKey = unescape(v); break;
                    case "bpm": st.originalBpm = Math.max(0, Float.parseFloat(v)); break;
                    case "bm": {
                        String[] p = v.split(",", 3);
                        if (p.length == 3) st.addBookmark(new Bookmark(unescape(p[2]), Long.parseLong(p[0]), Long.parseLong(p[1])));
                        break;
                    }
                    default: break;
                }
            } catch (NumberFormatException ignored) {
                // 読めない行は無視
            }
        }
        if (a >= 0 && b >= 0 && b - a < Loop.MIN_LENGTH_MS) b = Loop.UNSET;
        st.loop = new Loop(a, b, on);
        return st;
    }

    private static String fmt(float f) {
        return String.format(Locale.ROOT, "%.3f", f);
    }

    static String escape(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '%' || c == '\n' || c == '\r' || c == ',' || c == '=') {
                b.append('%').append(String.format(Locale.ROOT, "%02X", (int) c));
            } else {
                b.append(c);
            }
        }
        return b.toString();
    }

    static String unescape(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '%' && i + 2 < s.length()) {
                try {
                    b.append((char) Integer.parseInt(s.substring(i + 1, i + 3), 16));
                    i += 2;
                    continue;
                } catch (NumberFormatException ignored) {
                    // そのまま
                }
            }
            b.append(c);
        }
        return b.toString();
    }
}
