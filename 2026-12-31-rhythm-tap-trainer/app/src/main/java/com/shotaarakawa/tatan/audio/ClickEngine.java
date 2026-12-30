package com.shotaarakawa.tatan.audio;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTimestamp;
import android.media.AudioTrack;
import android.os.SystemClock;

import com.shotaarakawa.tatan.core.ClickRenderer;
import com.shotaarakawa.tatan.core.Timeline;

/**
 * 時間割どおりにクリックを鳴らし、タップの時刻を「時間割の ms」に変換する。
 * AudioTrack.getTimestamp(実際にスピーカーから出たフレームとその時刻)を使うので、
 * 出力の遅れ(バッファ分)は自動で差し引かれる。残りの遅れ(タッチの反応・Bluetooth)はタイミング調整で引く。
 */
public final class ClickEngine {
    public interface Listener {
        /** 再生が最後まで終わった(UI スレッドではない) */
        void onFinished();
    }

    private static final int CHUNK = 256;
    /** 最初のクリックの前の無音(ms) */
    private static final int LEAD_MS = 300;

    private final int sampleRate;
    private final long leadFrames;
    private volatile AudioTrack track;
    private volatile Thread thread;
    private volatile boolean running;
    private final AudioTimestamp ts = new AudioTimestamp();
    /** getTimestamp が使えないときの目安(書き込み開始のおおよその時刻) */
    private volatile long startUptimeMs;
    private float volume = 1f;

    public ClickEngine(AudioManager am) {
        int sr = 48000;
        try {
            String s = am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE);
            if (s != null) sr = Integer.parseInt(s);
        } catch (RuntimeException ignored) {
        }
        sampleRate = sr;
        leadFrames = (long) sampleRate * LEAD_MS / 1000;
    }

    public void setVolume(float v) { volume = v; }

    public synchronized void start(Timeline tl, boolean guideSound, Listener listener) {
        stop();
        final ClickRenderer renderer = new ClickRenderer(tl.clicks, tl.endMs, sampleRate, leadFrames, guideSound);
        renderer.setVolume(volume);
        int min = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT);
        final AudioTrack t = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                .setBufferSizeInBytes(Math.max(min, CHUNK * 4 * 4))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build();
        track = t;
        running = true;
        Thread th = new Thread(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
            float[] buf = new float[CHUNK];
            long pos = 0;
            t.play();
            startUptimeMs = SystemClock.uptimeMillis();
            boolean more = true;
            while (running && more) {
                more = renderer.render(buf, pos, CHUNK);
                int w = t.write(buf, 0, CHUNK, AudioTrack.WRITE_BLOCKING);
                if (w < 0) break;
                pos += CHUNK;
            }
            if (running) {
                // 書き込んだ分が鳴り終わるのを待つ
                long until = SystemClock.uptimeMillis() + 400;
                while (running && SystemClock.uptimeMillis() < until) SystemClock.sleep(20);
            }
            boolean natural = running;
            running = false;
            try {
                t.stop();
            } catch (IllegalStateException ignored) {
            }
            t.release();
            if (natural && listener != null) listener.onFinished();
        }, "click-engine");
        thread = th;
        th.start();
    }

    public synchronized void stop() {
        running = false;
        Thread th = thread;
        if (th != null && th != Thread.currentThread()) {
            try {
                th.join(800);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        thread = null;
        track = null;
    }

    public boolean isRunning() { return running; }

    /**
     * uptimeMillis(MotionEvent.getEventTime など)を時間割の ms に変換する。
     * uptimeMillis と System.nanoTime はどちらも CLOCK_MONOTONIC なので直接比べられる。
     */
    public double toTimelineMs(long eventUptimeMs) {
        AudioTrack t = track;
        if (t != null) {
            try {
                if (t.getTimestamp(ts) && ts.framePosition > 0) {
                    double framesAtEvent = ts.framePosition + (eventUptimeMs * 1_000_000L - ts.nanoTime) * (double) sampleRate / 1e9;
                    return (framesAtEvent - leadFrames) * 1000.0 / sampleRate;
                }
            } catch (IllegalStateException ignored) {
            }
        }
        // 目安: 再生開始からの経過時間(出力の遅れの分は調整で吸収)
        return eventUptimeMs - startUptimeMs - LEAD_MS;
    }

    /** いま鳴っている位置(画面のカーソル用) */
    public double nowMs() { return toTimelineMs(SystemClock.uptimeMillis()); }
}
