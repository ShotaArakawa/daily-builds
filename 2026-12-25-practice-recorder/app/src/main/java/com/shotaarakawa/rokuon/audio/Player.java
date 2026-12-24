package com.shotaarakawa.rokuon.audio;

import android.media.AudioAttributes;
import android.media.MediaPlayer;

import java.io.File;
import java.io.IOException;

/** テイクの再生(MediaPlayer)。聴き比べのときは同じ位置のまま別のファイルに切り替える。 */
public final class Player {
    public interface Listener { void onCompleted(); }

    private MediaPlayer mp;
    private File current;
    private Listener listener;

    public void setListener(Listener l) { listener = l; }

    public File current() { return current; }

    public void open(File f) throws IOException {
        release();
        mp = new MediaPlayer();
        mp.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
        mp.setDataSource(f.getPath());
        mp.prepare();
        mp.setOnCompletionListener(m -> { if (listener != null) listener.onCompleted(); });
        current = f;
    }

    /** 再生位置と再生中かどうかを保ったまま、別のテイクに切り替える(A/B 聴き比べ) */
    public void switchTo(File f) throws IOException {
        int pos = position();
        boolean was = isPlaying();
        open(f);
        mp.seekTo(Math.min(pos, Math.max(0, duration() - 50)));
        if (was) mp.start();
    }

    public void toggle() {
        if (mp == null) return;
        if (mp.isPlaying()) mp.pause(); else mp.start();
    }

    public void pause() { if (mp != null && mp.isPlaying()) mp.pause(); }

    public boolean isPlaying() { return mp != null && mp.isPlaying(); }

    public int position() { return mp == null ? 0 : mp.getCurrentPosition(); }

    public int duration() { return mp == null ? 0 : mp.getDuration(); }

    public void seek(int ms) { if (mp != null) mp.seekTo(Math.max(0, Math.min(ms, duration()))); }

    public void skip(int deltaMs) { seek(position() + deltaMs); }

    public void release() {
        if (mp != null) { mp.release(); mp = null; }
        current = null;
    }
}
