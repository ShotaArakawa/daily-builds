package com.shotaarakawa.rokuon.core;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 1 回分の録音(テイク)。音声は WAV ファイル、情報は一覧ファイルの 1 行。 */
public final class Take {
    public String file;
    public String title;
    /** 曲名(空なら未分類) */
    public String song;
    public LocalDateTime createdAt;
    public long durationMs;
    /** 0〜3 の★ */
    public int stars;
    public String memo;

    public Take(String file, String title, String song, LocalDateTime createdAt, long durationMs, int stars, String memo) {
        this.file = file;
        this.title = title == null ? "" : title;
        this.song = song == null ? "" : song;
        this.createdAt = createdAt;
        this.durationMs = durationMs;
        this.stars = Math.max(0, Math.min(3, stars));
        this.memo = memo == null ? "" : memo;
    }

    public LocalDate day() { return createdAt.toLocalDate(); }

    public void setStars(int s) { stars = Math.max(0, Math.min(3, s)); }

    /** ★をタップしたとき: 同じ数ならリセット、それ以外はその数に */
    public void tapStar(int n) { setStars(stars == n ? 0 : n); }

    public String starsLabel() {
        StringBuilder b = new StringBuilder();
        for (int i = 1; i <= 3; i++) b.append(i <= stars ? '★' : '☆');
        return b.toString();
    }

    // ---- 1 行のテキストとして保存(タブ区切り。タブ・改行・\ はエスケープ) ----
    public String toLine() {
        return String.join("\t", "v1", esc(file), esc(title), esc(song), createdAt.toString(), Long.toString(durationMs),
                Integer.toString(stars), esc(memo));
    }

    public static Take fromLine(String line) {
        String[] p = line.split("\t", -1);
        if (p.length < 8 || !"v1".equals(p[0])) throw new IllegalArgumentException("読めない行: " + line);
        return new Take(unesc(p[1]), unesc(p[2]), unesc(p[3]), LocalDateTime.parse(p[4]), Long.parseLong(p[5]),
                Integer.parseInt(p[6]), unesc(p[7]));
    }

    static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "");
    }

    static String unesc(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                b.append(n == 't' ? '\t' : n == 'n' ? '\n' : n);
            } else b.append(c);
        }
        return b.toString();
    }
}
