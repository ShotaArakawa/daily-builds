package com.shotaarakawa.eardrill.audio;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import com.shotaarakawa.eardrill.core.Question;
import com.shotaarakawa.eardrill.core.ToneSynth;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 出題音の再生。ToneSynth で合成した PCM を AudioTrack(MODE_STATIC)で鳴らす。
 * 合成は専用スレッドで行い(UI を止めない)、新しい再生は前の再生を止めてから始める。
 */
public final class TonePlayer {
    private final int sampleRate;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private AudioTrack track;

    public TonePlayer(Context context) {
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        int sr = 48000;
        String prop = am == null ? null : am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE);
        if (prop != null) {
            try {
                sr = Integer.parseInt(prop);
            } catch (NumberFormatException ignored) {
                // 既定値のまま
            }
        }
        sampleRate = sr;
    }

    public int sampleRate() { return sampleRate; }

    /** 問題を合成して鳴らす。 */
    public void play(Question q) {
        play(q.notes, q.style);
    }

    public void play(int[] notes, com.shotaarakawa.eardrill.core.Style style) {
        final int[] n = notes.clone();
        worker.execute(() -> playPcm(ToneSynth.render(n, style, sampleRate)));
    }

    private synchronized void playPcm(short[] pcm) {
        stopLocked();
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.length * 2)
                    .build();
            track.write(pcm, 0, pcm.length);
            track.play();
        } catch (RuntimeException e) {
            // 出力デバイス切替直後などで失敗しても落とさない(もう一度押せば鳴る)
            stopLocked();
        }
    }

    public synchronized void stop() {
        stopLocked();
    }

    private void stopLocked() {
        if (track == null) return;
        try {
            track.stop();
        } catch (IllegalStateException ignored) {
            // 未再生
        }
        track.release();
        track = null;
    }

    public void release() {
        stop();
        worker.shutdownNow();
    }
}
