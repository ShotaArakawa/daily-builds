package com.shotaarakawa.mimicopi.audio;

import android.content.Context;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import com.shotaarakawa.mimicopi.core.Peaks;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;

/**
 * 波形を作るために音源を最後までデコードする(別スレッド)。
 * MediaExtractor + MediaCodec のみ使用(端末が再生できる形式なら mp3/m4a/aac/flac/wav/ogg/動画の音声すべて)。
 * 再生とは別なので、デコードが遅い端末でも再生はすぐ始められる。
 */
public final class PeakLoader {
    public interface Callback {
        void onPeaks(float[] bins);
        void onFailed();
    }

    public static final int BINS = 2000;
    private static final long TIMEOUT_US = 10_000;

    private volatile boolean cancelled;
    private Thread thread;

    public void start(Context context, Uri uri, Callback cb) {
        final Context app = context.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        thread = new Thread(() -> {
            float[] bins = null;
            try {
                bins = decode(app, uri);
            } catch (Exception e) {
                bins = null;
            }
            final float[] result = bins;
            main.post(() -> {
                if (cancelled) return;
                if (result != null) cb.onPeaks(result);
                else cb.onFailed();
            });
        }, "peaks");
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    public void cancel() {
        cancelled = true;
        if (thread != null) thread.interrupt();
    }

    private float[] decode(Context app, Uri uri) throws Exception {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        try {
            ex.setDataSource(app, uri, null);
            int track = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat f = ex.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) { track = i; fmt = f; break; }
            }
            if (track < 0) return null;
            ex.selectTrack(track);
            int sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));
            codec.configure(fmt, null, null, 0);
            codec.start();

            Peaks peaks = new Peaks(sampleRate);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false;
            boolean floatPcm = false;
            short[] shorts = new short[0];
            while (!cancelled) {
                if (!inputDone) {
                    int in = codec.dequeueInputBuffer(TIMEOUT_US);
                    if (in >= 0) {
                        ByteBuffer buf = codec.getInputBuffer(in);
                        int size = buf == null ? -1 : ex.readSampleData(buf, 0);
                        if (size < 0) {
                            codec.queueInputBuffer(in, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            codec.queueInputBuffer(in, 0, size, ex.getSampleTime(), 0);
                            ex.advance();
                        }
                    }
                }
                int out = codec.dequeueOutputBuffer(info, TIMEOUT_US);
                if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat of = codec.getOutputFormat();
                    if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channels = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    floatPcm = of.containsKey(MediaFormat.KEY_PCM_ENCODING)
                            && of.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT;
                } else if (out >= 0) {
                    ByteBuffer ob = codec.getOutputBuffer(out);
                    if (ob != null && info.size > 0) {
                        ob.position(info.offset);
                        ob.limit(info.offset + info.size);
                        ByteBuffer le = ob.slice().order(ByteOrder.LITTLE_ENDIAN);
                        if (floatPcm) {
                            FloatBuffer fb = le.asFloatBuffer();
                            int ch = Math.max(1, channels);
                            while (fb.remaining() >= ch) {
                                float m = 0;
                                for (int c = 0; c < ch; c++) m = Math.max(m, Math.abs(fb.get()));
                                peaks.addFrame(m);
                            }
                        } else {
                            ShortBuffer sb = le.asShortBuffer();
                            int n = sb.remaining();
                            if (shorts.length < n) shorts = new short[n];
                            sb.get(shorts, 0, n);
                            peaks.addPcm16(shorts, n, channels);
                        }
                    }
                    codec.releaseOutputBuffer(out, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
                }
            }
            if (cancelled) return null;
            return peaks.toBins(BINS);
        } finally {
            if (codec != null) {
                try { codec.stop(); } catch (IllegalStateException ignored) { /* 既に止まっている */ }
                codec.release();
            }
            ex.release();
        }
    }
}
