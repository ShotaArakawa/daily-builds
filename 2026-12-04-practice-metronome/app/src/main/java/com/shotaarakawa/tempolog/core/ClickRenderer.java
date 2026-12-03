package com.shotaarakawa.tempolog.core;

/**
 * MetronomeClock と ClickSynth をつないで、モノラル 16bit の出力バッファを埋める。
 * 音声スレッドから呼ぶことを想定(このクラス内ではメモリ確保しない)。
 * バッファをまたぐクリックも途切れずに鳴る。
 */
public final class ClickRenderer implements MetronomeClock.TickListener {

    /** クリックの発生を通知する(absoluteFrame は再生開始からの通算フレーム)。 */
    public interface BeatListener {
        void onBeat(long absoluteFrame, MetronomeClock.TickType type, int beatInBar);
    }

    private final MetronomeClock clock;
    private volatile ClickSynth.Sound sound = ClickSynth.Sound.BEEP;
    private short[][] samples; // TickType.ordinal() ごと
    private ClickSynth.Sound builtFor;
    private volatile float volume = 1.0f;

    private short[] voice;      // 鳴っている途中のクリック
    private int voicePos;
    private long framesRendered;

    public ClickRenderer(MetronomeClock clock) {
        this.clock = clock;
        rebuild();
    }

    private void rebuild() {
        int sr = clock.getSampleRate();
        MetronomeClock.TickType[] types = MetronomeClock.TickType.values();
        short[][] s = new short[types.length][];
        for (MetronomeClock.TickType t : types) s[t.ordinal()] = ClickSynth.render(t, sound, sr);
        samples = s;
        builtFor = sound;
    }

    public void setSound(ClickSynth.Sound s) { this.sound = s; }
    public void setVolume(float v) { this.volume = Math.max(0f, Math.min(1f, v)); }
    public MetronomeClock getClock() { return clock; }

    public void reset() {
        clock.reset();
        voice = null;
        voicePos = 0;
        framesRendered = 0;
    }

    public long getFramesRendered() { return framesRendered; }

    public void render(final short[] out, final int frames, final BeatListener listener) {
        if (builtFor != sound) rebuild(); // 音色変更はバッファ境界で反映
        java.util.Arrays.fill(out, 0, frames, (short) 0);
        // 前のバッファから続くクリック
        mixVoice(out, 0, frames);
        curOut = out;
        curFrames = frames;
        curListener = listener;
        clock.process(frames, this);
        curOut = null;
        curListener = null;
        framesRendered += frames;
    }

    // process() 中だけ使う作業用フィールド(ラムダを使わず音声スレッドでの確保を避ける)
    private short[] curOut;
    private int curFrames;
    private BeatListener curListener;

    @Override
    public void onTick(int offset, MetronomeClock.TickType type, int beatInBar, long tickIndex) {
        if (curListener != null) curListener.onBeat(framesRendered + offset, type, beatInBar);
        voice = samples[type.ordinal()];
        voicePos = 0;
        mixVoice(curOut, offset, curFrames); // 新しいクリックが前の余韻を上書きする
    }

    /** voice を out[from..frames) に書き込み、書いたフレーム数を返す。 */
    private int mixVoice(short[] out, int from, int frames) {
        if (voice == null) return 0;
        float vol = volume;
        int n = Math.min(frames - from, voice.length - voicePos);
        for (int i = 0; i < n; i++) {
            out[from + i] = (short) Math.round(voice[voicePos + i] * vol);
        }
        voicePos += n;
        if (voicePos >= voice.length) voice = null;
        return n;
    }
}
