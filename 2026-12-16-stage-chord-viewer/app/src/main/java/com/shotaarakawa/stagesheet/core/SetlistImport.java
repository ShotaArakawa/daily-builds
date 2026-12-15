package com.shotaarakawa.stagesheet.core;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 貼り付けたセトリのテキスト(Setori の共有テキスト、YouTube チャプター、手書きのメモ)から
 * 曲名を取り出し、登録済みの曲と突き合わせて並べる。
 */
public final class SetlistImport {
    private SetlistImport() {}

    /** 登録済みの曲(id と曲名) */
    public static final class Entry {
        public final long id;
        public final String title;
        public Entry(long id, String title) { this.id = id; this.title = title; }
    }

    public static final class Result {
        /** セトリ順の曲 id(重複あり) */
        public final List<Long> ids = new ArrayList<>();
        /** 見つからなかった曲名 */
        public final List<String> missing = new ArrayList<>();
    }

    private static final Pattern TIMESTAMP = Pattern.compile("^\\d{1,2}:\\d{2}(?::\\d{2})?\\s+");
    private static final Pattern NUMBER = Pattern.compile("^(?:(?:M|EN|E)\\s*\\d{1,2}|\\d{1,2})(?:\\s*[.)、:]\\s*|\\s+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern BULLET = Pattern.compile("^[・\\-*●○◆◇■□►▶︎>]+\\s*");
    private static final Pattern TRAILING = Pattern.compile("\\s*[(（][^()（）]*[)）]\\s*$|\\s+\\d{1,2}:\\d{2}\\s*$");
    private static final Pattern SKIP = Pattern.compile("^(?:-+.*-+|mc.*|転換.*|se|encore|アンコール|en|setlist|set list|セトリ|セットリスト|オープニング)$", Pattern.CASE_INSENSITIVE);

    /** テキストから曲名を取り出す。番号付きの行が1つでもあれば番号付きの行だけを曲とみなす(見出し行を拾わない) */
    public static List<String> titles(String text) {
        List<String> numbered = new ArrayList<>();
        List<String> all = new ArrayList<>();
        if (text == null) return all;
        for (String raw : text.replace("\r", "").split("\n")) {
            String s = Normalizer.normalize(raw, Normalizer.Form.NFKC).trim();
            if (s.isEmpty()) continue;
            s = TIMESTAMP.matcher(s).replaceFirst("");
            boolean hasNumber = NUMBER.matcher(s).find();
            s = NUMBER.matcher(s).replaceFirst("");
            s = BULLET.matcher(s).replaceFirst("");
            String before;
            do { before = s; s = TRAILING.matcher(s).replaceFirst(""); } while (!s.equals(before));
            s = s.trim();
            if (s.isEmpty() || SKIP.matcher(s).matches()) continue;
            all.add(s);
            if (hasNumber) numbered.add(s);
        }
        return numbered.isEmpty() ? all : numbered;
    }

    /** 比較用: 全角半角・大文字小文字・空白・記号の違いを無視 */
    public static String key(String s) {
        String n = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        return n.replaceAll("[\\s\\p{Punct}「」『』【】〜~・、。!?!?♪☆★]", "");
    }

    public static Result match(List<String> titles, List<Entry> songs) {
        Result r = new Result();
        for (String t : titles) {
            String k = key(t);
            Long found = null;
            for (Entry e : songs) if (key(e.title).equals(k)) { found = e.id; break; }
            if (found == null && k.length() >= 2) {
                // 部分一致は候補が1つに絞れるときだけ(「花」が「花火」「花束」に化けないように)
                Long only = null;
                int hits = 0;
                for (Entry e : songs) {
                    String ek = key(e.title);
                    if (!ek.isEmpty() && (ek.contains(k) || k.contains(ek))) { only = e.id; hits++; }
                }
                if (hits == 1) found = only;
            }
            if (found != null) r.ids.add(found);
            else r.missing.add(t);
        }
        return r;
    }
}
