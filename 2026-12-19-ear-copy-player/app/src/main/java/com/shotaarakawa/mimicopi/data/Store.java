package com.shotaarakawa.mimicopi.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.shotaarakawa.mimicopi.core.Peaks;
import com.shotaarakawa.mimicopi.core.Recents;
import com.shotaarakawa.mimicopi.core.SongState;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 端末内の保存先。曲ごとの練習設定と最近の曲は SharedPreferences(自動バックアップ対象)、
 * 波形はキャッシュ(消えても作り直せる)。音源ファイルそのものはコピーしない。
 */
public final class Store {
    public static final String SONGS = "songs";
    private final Context app;
    private final SharedPreferences songs;

    public Store(Context c) {
        app = c.getApplicationContext();
        songs = app.getSharedPreferences(SONGS, Context.MODE_PRIVATE);
    }

    public SongState load(String uri) {
        return SongState.decode(songs.getString("s_" + key(uri), null));
    }

    public void save(String uri, SongState st) {
        songs.edit().putString("s_" + key(uri), st.encode()).apply();
    }

    public Recents recents() {
        return Recents.decode(songs.getString("recents", null));
    }

    public void saveRecents(Recents r) {
        songs.edit().putString("recents", r.encode()).apply();
    }

    public void forget(String uri) {
        Recents r = recents();
        r.remove(uri);
        songs.edit().putString("recents", r.encode()).remove("s_" + key(uri)).apply();
        //noinspection ResultOfMethodCallIgnored
        peaksFile(uri).delete();
    }

    // ---- 波形キャッシュ ----

    public float[] loadPeaks(String uri) {
        File f = peaksFile(uri);
        if (!f.isFile() || f.length() == 0 || f.length() > 1 << 20) return null;
        byte[] b = new byte[(int) f.length()];
        try (FileInputStream in = new FileInputStream(f)) {
            int off = 0;
            while (off < b.length) {
                int n = in.read(b, off, b.length - off);
                if (n < 0) return null;
                off += n;
            }
            return Peaks.dequantize(b);
        } catch (IOException e) {
            return null;
        }
    }

    public void savePeaks(String uri, float[] bins) {
        try (FileOutputStream out = new FileOutputStream(peaksFile(uri))) {
            out.write(Peaks.quantize(bins));
        } catch (IOException ignored) {
            // キャッシュなので失敗しても次回作り直すだけ
        }
    }

    private File peaksFile(String uri) {
        return new File(app.getCacheDir(), "peaks-" + key(uri) + ".bin");
    }

    static String key(String uri) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] h = md.digest(uri.getBytes(StandardCharsets.UTF_8));
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 10; i++) s.append(String.format(java.util.Locale.ROOT, "%02x", h[i] & 0xFF));
            return s.toString();
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(uri.hashCode());
        }
    }
}
