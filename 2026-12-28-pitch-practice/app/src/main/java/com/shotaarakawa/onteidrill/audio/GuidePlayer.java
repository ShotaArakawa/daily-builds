package com.shotaarakawa.onteidrill.audio;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.SystemClock;

/** お手本(GuideSynth で作った PCM)を鳴らす。練習 1 回分(長くても 30 秒ほど)をまとめて渡す MODE_STATIC。 */
public final class GuidePlayer {
    public static final int SAMPLE_RATE = 44100;

    private AudioTrack track;

    /** 鳴らし始めて、その時刻(uptimeMillis)を返す。失敗したら -1(無音で練習は続けられる)。 */
    public long play(short[] pcm) {
        stop();
        if (pcm.length == 0) return SystemClock.uptimeMillis();
        try {
            AudioTrack t = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.length * 2)
                    .build();
            t.write(pcm, 0, pcm.length);
            t.play();
            track = t;
            return SystemClock.uptimeMillis();
        } catch (IllegalArgumentException | IllegalStateException | UnsupportedOperationException e) {
            return -1;
        }
    }

    public void stop() {
        AudioTrack t = track;
        track = null;
        if (t == null) return;
        try {
            t.stop();
        } catch (IllegalStateException ignored) {
            // 再生前
        }
        t.release();
    }
}
