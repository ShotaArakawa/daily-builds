package com.shotaarakawa.tempolog.audio;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;

import com.shotaarakawa.tempolog.core.ClickRenderer;
import com.shotaarakawa.tempolog.core.ClickSynth;
import com.shotaarakawa.tempolog.core.MetronomeClock;

import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * AudioTrack(ストリーミング)にクリック音を書き込み続けるエンジン。
 * クリック位置はサンプル単位で決まる(Handler/Timer で鳴らす方式と違いテンポが揺れない)。
 * 画面の拍表示は再生ヘッド位置と照合して出すので、音と光がずれにくい。
 */
public final class MetronomeEngine {

    public interface BeatCallback {
        void onBeat(MetronomeClock.TickType type, int beatInBar);
    }

    private static final int BLOCK_FRAMES = 256;
    private static final MetronomeClock.TickType[] TYPES = MetronomeClock.TickType.values();

    private final int sampleRate;
    private final ClickRenderer renderer;
    private final ConcurrentLinkedQueue<long[]> pendingBeats = new ConcurrentLinkedQueue<>();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private volatile boolean running;
    private AudioTrack track;
    private Thread audioThread;
    private BeatCallback callback;

    public MetronomeEngine() {
        int sr = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC);
        sampleRate = sr > 0 ? sr : 48000;
        renderer = new ClickRenderer(new MetronomeClock(sampleRate));
    }

    public MetronomeClock clock() { return renderer.getClock(); }
    public void setSound(ClickSynth.Sound s) { renderer.setSound(s); }
    public void setVolume(float v) { renderer.setVolume(v); }
    public void setBeatCallback(BeatCallback cb) { this.callback = cb; }
    public boolean isRunning() { return running; }

    public synchronized void start() {
        if (running) return;
        int minBuf = AudioTrack.getMinBufferSize(sampleRate,
                AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        int bufBytes = Math.max(minBuf, BLOCK_FRAMES * 2 * 4);
        track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .setBufferSizeInBytes(bufBytes)
                .build();
        renderer.reset();
        pendingBeats.clear();
        running = true;
        final AudioTrack t = track;
        audioThread = new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO);
            short[] buf = new short[BLOCK_FRAMES];
            ClickRenderer.BeatListener l = (frame, type, beat) ->
                    pendingBeats.add(new long[]{frame, type.ordinal(), beat});
            t.play();
            while (running) {
                renderer.render(buf, BLOCK_FRAMES, l);
                int w = t.write(buf, 0, BLOCK_FRAMES); // ブロッキング書き込み
                if (w < 0) break;
            }
        }, "metronome-audio");
        audioThread.start();
        ui.post(beatPoller);
    }

    public synchronized void stop() {
        if (!running) return;
        running = false;
        ui.removeCallbacks(beatPoller);
        try {
            if (audioThread != null) audioThread.join(500);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        if (track != null) {
            try {
                track.pause();
                track.flush();
            } catch (IllegalStateException ignored) {
            }
            track.release();
            track = null;
        }
        pendingBeats.clear();
    }

    /** 再生ヘッドが拍の位置に到達したら UI に通知する。 */
    private final Runnable beatPoller = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            AudioTrack t = track;
            if (t != null) {
                long head = t.getPlaybackHeadPosition() & 0xFFFFFFFFL;
                long[] e;
                while ((e = pendingBeats.peek()) != null && e[0] <= head) {
                    pendingBeats.poll();
                    BeatCallback cb = callback;
                    if (cb != null) cb.onBeat(TYPES[(int) e[1]], (int) e[2]);
                }
            }
            ui.postDelayed(this, 8);
        }
    };
}
