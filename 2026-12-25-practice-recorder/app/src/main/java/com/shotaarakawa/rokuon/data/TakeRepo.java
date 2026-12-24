package com.shotaarakawa.rokuon.data;

import android.content.Context;

import com.shotaarakawa.rokuon.core.Take;
import com.shotaarakawa.rokuon.core.TakeList;
import com.shotaarakawa.rokuon.core.Trim;
import com.shotaarakawa.rokuon.core.Wav;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * テイクの保存先: アプリ専用フォルダ files/takes/*.wav と一覧 files/takes.tsv(ストレージ権限は不要)。
 * 一覧が壊れても WAV から作り直せるよう、一覧にないファイルは起動時に拾い直す。
 */
public final class TakeRepo {
    private final File dir, index;
    private TakeList list;

    public TakeRepo(Context c) {
        dir = new File(c.getFilesDir(), "takes");
        index = new File(c.getFilesDir(), "takes.tsv");
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("保存フォルダを作れません");
    }

    public File dir() { return dir; }
    public File fileOf(Take t) { return new File(dir, t.file); }

    public synchronized TakeList list() {
        if (list == null) {
            String text = "";
            try {
                if (index.exists()) text = new String(Files.readAllBytes(index.toPath()), StandardCharsets.UTF_8);
            } catch (IOException ignored) { }
            list = TakeList.parse(text);
            recoverOrphans();
        }
        return list;
    }

    /** 一覧にない WAV(録音中に落ちた等)を拾う */
    private void recoverOrphans() {
        File[] files = dir.listFiles((d, n) -> n.endsWith(".wav"));
        if (files == null) return;
        boolean changed = false;
        for (File f : files) {
            if (list.find(f.getName()) != null) continue;
            try {
                Wav.Info info = Wav.readInfo(f);
                if (info.durationMs() < 300) { if (!f.delete()) f.deleteOnExit(); continue; }
                java.time.LocalDateTime at = java.time.LocalDateTime.ofInstant(
                        java.time.Instant.ofEpochMilli(f.lastModified()), java.time.ZoneId.systemDefault());
                list.add(new Take(f.getName(), "復元したテイク", "", at, info.durationMs(), 0, ""));
                changed = true;
            } catch (IOException e) {
                // 読めないファイルはそのまま残す(手動で取り出せるように)
            }
        }
        if (changed) save();
    }

    public synchronized void save() {
        File tmp = new File(index.getPath() + ".tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) {
            o.write(list().serialize().getBytes(StandardCharsets.UTF_8));
            o.getFD().sync();
        } catch (IOException e) {
            return;
        }
        if (!tmp.renameTo(index)) { if (!tmp.delete()) tmp.deleteOnExit(); }
    }

    /**
     * 録音が終わったファイルを一覧に加える(必要なら頭と終わりの無音を切る)。バックグラウンドで呼ぶ。
     * @return 追加したテイク。短すぎ(0.3 秒未満)なら削除して null
     */
    public Take finish(File f, Take draft, boolean autoTrim) throws IOException {
        Wav.Info info = Wav.readInfo(f);
        if (autoTrim && info.bits == 16 && info.channels == 1) {
            short[] pcm = Wav.readMono16(f);
            Trim.Range r = Trim.decide(pcm, info.sampleRate);
            if (r != null) {
                File tmp = new File(f.getPath() + ".trim");
                Wav.writeMono16(tmp, pcm, r.start, r.end, info.sampleRate);
                if (!tmp.renameTo(f)) throw new IOException("無音カットの保存に失敗");
                info = Wav.readInfo(f);
            }
        }
        if (info.durationMs() < 300) { if (!f.delete()) f.deleteOnExit(); return null; }
        draft.durationMs = info.durationMs();
        synchronized (this) {
            list().add(draft);
            save();
        }
        return draft;
    }

    public synchronized void delete(Take t) {
        File f = fileOf(t);
        if (f.exists() && !f.delete()) f.deleteOnExit();
        list().remove(t.file);
        save();
    }
}
