package com.shotaarakawa.rokuon.audio;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import com.shotaarakawa.rokuon.core.CountIn;

/** 録音前のカウント音を鳴らす(端末内で合成)。 */
public final class ClickPlayer {
    private static final int SR = 44100;
    private AudioTrack track;

    public void play(int bpm, int beats) {
        stop();
        short[] pcm = CountIn.clicks(bpm, beats, SR);
        if (pcm.length == 0) return;
        track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(SR)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.length * 2)
                .build();
        track.write(pcm, 0, pcm.length);
        track.play();
    }

    public void stop() {
        if (track != null) {
            try { track.stop(); } catch (IllegalStateException ignored) { }
            track.release();
            track = null;
        }
    }
}
