package com.shotaarakawa.voxrange.audio;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;

import com.shotaarakawa.voxrange.core.PitchDetector;
import com.shotaarakawa.voxrange.core.PitchResult;

/**
 * マイクから読み、2048 サンプルの窓を 1024 サンプルずつずらしてピッチ検出し、結果をメインスレッドへ渡す。
 * 44.1kHz は全端末で使えることが保証されているのでこれに固定(約 43 回/秒)。
 * 録音データは端末の外へ出さず、保存もしない(結果の音名だけを使う)。
 */
public final class MicPitchSource {
    public interface Listener {
        void onPitch(PitchResult r);
        void onError();
    }

    public static final int SAMPLE_RATE = 44100;
    public static final int FRAME = 2048;
    public static final int HOP = 1024;

    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile boolean running;
    private Thread thread;

    public MicPitchSource(Listener listener) {
        this.listener = listener;
    }

    public boolean isRunning() { return running; }

    /** RECORD_AUDIO 許可を得てから呼ぶ。 */
    public void start() {
        if (running) return;
        running = true;
        thread = new Thread(this::loop, "mic-pitch");
        thread.start();
    }

    public void stop() {
        running = false;
        Thread t = thread;
        thread = null;
        if (t != null) {
            try {
                t.join(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void loop() {
        int minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT);
        AudioRecord rec;
        try {
            rec = new AudioRecord.Builder()
                    // VOICE_RECOGNITION は端末の自動音量調整・ノイズ抑制が弱く、ピッチ検出に向く
                    .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                    .setAudioFormat(new AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                            .build())
                    .setBufferSizeInBytes(Math.max(minBuf, FRAME * 4 * 2))
                    .build();
        } catch (SecurityException | UnsupportedOperationException | IllegalArgumentException e) {
            fail();
            return;
        }
        if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
            rec.release();
            fail();
            return;
        }
        PitchDetector detector = new PitchDetector(SAMPLE_RATE, FRAME);
        float[] frame = new float[FRAME];
        float[] hop = new float[HOP];
        int filled = 0;
        try {
            rec.startRecording();
            while (running) {
                int n = rec.read(hop, 0, HOP, AudioRecord.READ_BLOCKING);
                if (n <= 0) {
                    if (n < 0) {
                        fail();
                        break;
                    }
                    continue;
                }
                // 窓を左へずらして新しいサンプルを右端に足す
                System.arraycopy(frame, n, frame, 0, FRAME - n);
                System.arraycopy(hop, 0, frame, FRAME - n, n);
                filled = Math.min(FRAME, filled + n);
                if (filled < FRAME) continue;
                final PitchResult r = detector.detect(frame);
                main.post(() -> {
                    if (running) listener.onPitch(r);
                });
            }
        } catch (IllegalStateException e) {
            fail();
        } finally {
            try {
                rec.stop();
            } catch (IllegalStateException ignored) {
                // 録音開始前に失敗した場合
            }
            rec.release();
        }
    }

    private void fail() {
        running = false;
        main.post(listener::onError);
    }
}
