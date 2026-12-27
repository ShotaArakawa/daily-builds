package com.shotaarakawa.onteidrill.data;

import android.content.Context;

import com.shotaarakawa.onteidrill.core.Session;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** 練習の記録(files/history.tsv に 1 回 1 行で追記)。 */
public final class HistoryRepo {
    /** これを超えたら古い記録から捨てる(1 日 20 回 × 1 年くらい) */
    static final int MAX_ROWS = 8000;

    private final File file;
    private List<Session> cache;

    public HistoryRepo(Context c) {
        file = new File(c.getFilesDir(), "history.tsv");
    }

    public synchronized List<Session> all() {
        if (cache == null) {
            String text = "";
            try {
                if (file.exists()) text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            } catch (IOException ignored) {
                // 読めなければ空で始める
            }
            cache = Session.parseAll(text);
        }
        return new ArrayList<>(cache);
    }

    public synchronized void add(Session s) {
        all();
        cache.add(s);
        if (cache.size() > MAX_ROWS) {
            cache = new ArrayList<>(cache.subList(cache.size() - MAX_ROWS, cache.size()));
            rewrite();
            return;
        }
        try (FileOutputStream out = new FileOutputStream(file, true)) {
            out.write((s.toLine() + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // 記録に失敗しても練習は続けられる
        }
    }

    private void rewrite() {
        StringBuilder b = new StringBuilder();
        for (Session s : cache) b.append(s.toLine()).append('\n');
        try (FileOutputStream out = new FileOutputStream(file, false)) {
            out.write(b.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // 次回の追記で直る
        }
    }
}
