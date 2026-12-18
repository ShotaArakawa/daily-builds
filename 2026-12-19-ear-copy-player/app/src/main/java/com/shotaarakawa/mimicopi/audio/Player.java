package com.shotaarakawa.mimicopi.audio;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.net.Uri;

import java.io.IOException;

/**
 * MediaPlayer の薄いラッパー。速度(音程そのまま)とピッチは PlaybackParams(Android 6.0+ の
 * 標準タイムストレッチ)で変える。外部ライブラリ不要・サーバー不要。
 *
 * 注意: 一時停止中に setPlaybackParams(speed>0) を呼ぶと再生が始まってしまう端末があるため、
 * 停止中の変更は覚えておくだけにして、play() のときにまとめて反映する。
 */
public final class Player {
    public interface Listener {
        void onPrepared(long durationMs);
        void onCompleted();
        void onError(String message);
    }

    private final Context app;
    private final AudioManager audio;
    private final Listener listener;
    private MediaPlayer mp;
    private boolean prepared;
    private float speed = 1f;
    private float pitch = 1f;
    private AudioFocusRequest focusRequest;
    private Runnable onFocusLost;

    public Player(Context c, Listener l) {
        app = c.getApplicationContext();
        audio = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        listener = l;
    }

    public void open(Uri uri) {
        release();
        mp = new MediaPlayer();
        mp.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build());
        mp.setOnPreparedListener(p -> {
            prepared = true;
            listener.onPrepared(Math.max(0, p.getDuration()));
        });
        mp.setOnCompletionListener(p -> listener.onCompleted());
        mp.setOnErrorListener((p, what, extra) -> {
            prepared = false;
            listener.onError("再生できませんでした(" + what + "/" + extra + ")");
            return true;
        });
        try {
            mp.setDataSource(app, uri);
            mp.prepareAsync();
        } catch (IOException | IllegalArgumentException | SecurityException | IllegalStateException e) {
            listener.onError("ファイルを開けませんでした。移動・削除されたか、読み取りの許可が切れています。");
        }
    }

    public boolean isPrepared() { return prepared; }

    public boolean isPlaying() {
        return prepared && mp != null && mp.isPlaying();
    }

    public long position() {
        return prepared && mp != null ? mp.getCurrentPosition() : 0;
    }

    public long duration() {
        return prepared && mp != null ? Math.max(0, mp.getDuration()) : 0;
    }

    public void play() {
        if (!prepared || mp == null) return;
        if (!requestFocus()) return;
        try {
            // speed>0 の setPlaybackParams は再生も開始する
            mp.setPlaybackParams(new PlaybackParams().setSpeed(speed).setPitch(pitch));
        } catch (IllegalArgumentException | IllegalStateException e) {
            // 端末が対応しない組み合わせ → 等速で再生
            listener.onError("この端末ではこの速度/キーにできませんでした。等速で再生します。");
            speed = 1f;
            pitch = 1f;
        }
        if (!mp.isPlaying()) mp.start();
    }

    public void pause() {
        if (prepared && mp != null && mp.isPlaying()) mp.pause();
    }

    public void seekTo(long ms) {
        if (!prepared || mp == null) return;
        mp.seekTo(Math.max(0, ms), MediaPlayer.SEEK_CLOSEST);
    }

    /** 速度とピッチ倍率。再生中ならすぐ反映、停止中なら次の play() で反映。 */
    public void setParams(float speed, float pitch) {
        this.speed = speed;
        this.pitch = pitch;
        if (isPlaying()) {
            try {
                mp.setPlaybackParams(mp.getPlaybackParams().setSpeed(speed).setPitch(pitch));
            } catch (IllegalArgumentException | IllegalStateException e) {
                listener.onError("この端末ではこの速度/キーにできませんでした。");
            }
        }
    }

    public void release() {
        prepared = false;
        if (mp != null) {
            mp.release();
            mp = null;
        }
        abandonFocus();
    }

    // ---- オーディオフォーカス(電話・他アプリの再生で一時停止) ----

    private final AudioManager.OnAudioFocusChangeListener focusListener = change -> {
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            pause();
            if (onFocusLost != null) onFocusLost.run();
        }
    };

    /** フォーカスを失って止まったときに画面を更新するため */
    public void setOnFocusLost(Runnable r) { onFocusLost = r; }

    private boolean requestFocus() {
        if (audio == null) return true;
        if (focusRequest == null) {
            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setOnAudioFocusChangeListener(focusListener)
                    .build();
        }
        return audio.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    private void abandonFocus() {
        if (audio != null && focusRequest != null) audio.abandonAudioFocusRequest(focusRequest);
    }
}
