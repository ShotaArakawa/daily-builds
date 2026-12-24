package com.shotaarakawa.rokuon.audio;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;

import com.shotaarakawa.rokuon.core.Level;
import com.shotaarakawa.rokuon.core.Wav;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * マイク → 16bit モノラル WAV。ファイルへ直接書くのでメモリを使わず、長時間でも OK。
 * 楽器・歌の音がつぶれないよう、対応端末では UNPROCESSED(自動音量調整なし)の入力を使う。
 */
public final class Recorder {
    public interface Listener {
        /** 約 50ms ごと(メインスレッド) */
        void onLevel(double peakDb, boolean clipped, long elapsedMs);
        /** 停止・上限到達後(メインスレッド) */
        void onStopped(File file, long elapsedMs, boolean reachedLimit);
        void onError(String message);
    }

    public static final int SAMPLE_RATE = 44100;

    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean running;
    private Thread thread;

    public boolean isRunning() { return running; }

    public static int audioSource(AudioManager am) {
        String v = am == null ? null : am.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED);
        return "true".equals(v) ? MediaRecorder.AudioSource.UNPROCESSED : MediaRecorder.AudioSource.MIC;
    }

    /** RECORD_AUDIO 権限を確認してから呼ぶ */
    public void start(File out, int source, long maxMs, Listener l) {
        if (running) return;
        running = true;
        thread = new Thread(() -> loop(out, source, maxMs, l), "recorder");
        thread.start();
    }

    public void stop() { running = false; }

    @SuppressWarnings("MissingPermission")
    private void loop(File out, int source, long maxMs, Listener l) {
        int min = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (min <= 0) { fail(l, "この端末ではマイクを使えません"); return; }
        int block = SAMPLE_RATE / 20; // 50ms
        AudioRecord rec;
        try {
            rec = new AudioRecord(source, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    Math.max(min, block * 2 * 4));
        } catch (RuntimeException e) {
            fail(l, "マイクを開けません(" + e.getMessage() + ")");
            return;
        }
        if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
            rec.release();
            fail(l, "マイクを開けません。ほかのアプリが使っていないか確認してください");
            return;
        }
        long bytes = 0;
        boolean limit = false;
        short[] buf = new short[block];
        try (RandomAccessFile f = new RandomAccessFile(out, "rw")) {
            f.setLength(0);
            f.write(Wav.header(SAMPLE_RATE, 1, 16, 0));
            rec.startRecording();
            long lastPatch = 0;
            while (running) {
                int n = rec.read(buf, 0, buf.length);
                if (n < 0) throw new IOException("録音エラー " + n);
                if (n == 0) continue;
                f.write(Wav.toBytes(buf, 0, n));
                bytes += n * 2L;
                long ms = bytes * 1000 / (SAMPLE_RATE * 2L);
                double pk = Level.toDb(Level.peak(buf, 0, n));
                boolean clip = Level.clipped(buf, 0, n);
                main.post(() -> l.onLevel(pk, clip, ms));
                // 途中で落ちても救えるよう、10 秒ごとにヘッダのサイズを更新しておく
                if (ms - lastPatch > 10_000) {
                    Wav.patchSizes(f, bytes);
                    f.seek(f.length());
                    lastPatch = ms;
                }
                if (ms >= maxMs) { limit = true; break; }
            }
            Wav.patchSizes(f, bytes);
        } catch (IOException | RuntimeException e) {
            running = false;
            try { rec.stop(); } catch (RuntimeException ignored) { }
            rec.release();
            fail(l, "録音を保存できません: " + e.getMessage());
            return;
        }
        try { rec.stop(); } catch (RuntimeException ignored) { }
        rec.release();
        running = false;
        long ms = bytes * 1000 / (SAMPLE_RATE * 2L);
        boolean reached = limit;
        main.post(() -> l.onStopped(out, ms, reached));
    }

    private void fail(Listener l, String msg) {
        running = false;
        main.post(() -> l.onError(msg));
    }
}
