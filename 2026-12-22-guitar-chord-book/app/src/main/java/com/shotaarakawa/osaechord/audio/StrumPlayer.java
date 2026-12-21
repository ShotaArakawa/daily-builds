package com.shotaarakawa.osaechord.audio;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import com.shotaarakawa.osaechord.core.Strum;

/** 押さえ方を合成音で鳴らす。新しく鳴らすと前の音は止める。合成は別スレッド(1 秒ぶんで数 ms)。 */
public final class StrumPlayer {
    private static final int SR = 22050;
    private AudioTrack track;
    private final Object lock = new Object();

    public void play(final int[] midiNotes, final boolean up) {
        if (midiNotes == null || midiNotes.length == 0) return;
        new Thread(new Runnable() {
            @Override public void run() {
                short[] pcm = Strum.render(midiNotes, SR, up ? 12 : 18, 2.2, up);
                synchronized (lock) {
                    releaseLocked();
                    AudioTrack t = new AudioTrack.Builder()
                            .setAudioAttributes(new AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                            .setAudioFormat(new AudioFormat.Builder()
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setSampleRate(SR)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                            .setTransferMode(AudioTrack.MODE_STATIC)
                            .setBufferSizeInBytes(pcm.length * 2)
                            .build();
                    t.write(pcm, 0, pcm.length);
                    t.play();
                    track = t;
                }
            }
        }, "strum").start();
    }

    public void release() {
        synchronized (lock) { releaseLocked(); }
    }

    private void releaseLocked() {
        if (track != null) {
            try { track.stop(); } catch (IllegalStateException ignored) { }
            track.release();
            track = null;
        }
    }
}
