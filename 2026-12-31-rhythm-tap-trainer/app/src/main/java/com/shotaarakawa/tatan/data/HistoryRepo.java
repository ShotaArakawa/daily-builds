package com.shotaarakawa.tatan.data;

import android.content.Context;

import com.shotaarakawa.tatan.core.Session;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** 練習の記録(files/history.tsv に 1 回 1 行で追記)。サーバーには送らない。 */
public final class HistoryRepo {
    private final File file;

    public HistoryRepo(Context c) {
        file = new File(c.getFilesDir(), "history.tsv");
    }

    public List<Session> load() {
        List<Session> l = new ArrayList<>();
        if (!file.exists()) return l;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                Session s = Session.parse(line);
                if (s != null) l.add(s);
            }
        } catch (IOException ignored) {
        }
        return l;
    }

    public void append(Session s) {
        try (Writer w = new OutputStreamWriter(new FileOutputStream(file, true), StandardCharsets.UTF_8)) {
            w.write(s.toLine());
            w.write('\n');
        } catch (IOException ignored) {
        }
    }
}
