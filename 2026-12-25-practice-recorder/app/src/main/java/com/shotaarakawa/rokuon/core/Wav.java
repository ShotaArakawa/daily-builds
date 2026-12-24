package com.shotaarakawa.rokuon.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;

/** 16bit PCM の WAV 読み書き(録音は先にヘッダを書いておき、停止時にサイズを書き直す)。 */
public final class Wav {
    private Wav() {}

    public static final int HEADER_BYTES = 44;

    public static final class Info {
        public final int sampleRate, channels, bits;
        /** data チャンクの開始位置とバイト数 */
        public final long dataOffset, dataBytes;

        Info(int sampleRate, int channels, int bits, long dataOffset, long dataBytes) {
            this.sampleRate = sampleRate; this.channels = channels; this.bits = bits;
            this.dataOffset = dataOffset; this.dataBytes = dataBytes;
        }

        public long frames() { return dataBytes / ((long) channels * (bits / 8)); }
        public long durationMs() { return frames() * 1000L / sampleRate; }
    }

    public static byte[] header(int sampleRate, int channels, int bits, long dataBytes) {
        byte[] h = new byte[HEADER_BYTES];
        int blockAlign = channels * bits / 8;
        ascii(h, 0, "RIFF");
        le32(h, 4, 36 + dataBytes);
        ascii(h, 8, "WAVE");
        ascii(h, 12, "fmt ");
        le32(h, 16, 16);
        le16(h, 20, 1);
        le16(h, 22, channels);
        le32(h, 24, sampleRate);
        le32(h, 28, (long) sampleRate * blockAlign);
        le16(h, 32, blockAlign);
        le16(h, 34, bits);
        ascii(h, 36, "data");
        le32(h, 40, dataBytes);
        return h;
    }

    /** 録音停止時: RIFF と data のサイズを書き直す */
    public static void patchSizes(RandomAccessFile f, long dataBytes) throws IOException {
        byte[] b = new byte[4];
        le32(b, 0, 36 + dataBytes);
        f.seek(4); f.write(b);
        le32(b, 0, dataBytes);
        f.seek(40); f.write(b);
    }

    public static Info readInfo(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) { return readInfo(in, file.length()); }
    }

    /** チャンクを順に読んで fmt と data を探す(LIST などの余分なチャンクがあっても読める) */
    public static Info readInfo(InputStream in, long totalLength) throws IOException {
        byte[] h = readN(in, 12);
        if (!"RIFF".equals(str(h, 0)) || !"WAVE".equals(str(h, 8))) throw new IOException("WAV ではありません");
        long pos = 12;
        int sr = 0, ch = 0, bits = 0;
        boolean fmt = false;
        while (true) {
            byte[] c = readN(in, 8);
            pos += 8;
            String id = str(c, 0);
            long size = u32(c, 4);
            if ("fmt ".equals(id)) {
                byte[] f = readN(in, (int) size);
                if (u16(f, 0) != 1) throw new IOException("PCM 以外の WAV には未対応");
                ch = u16(f, 2); sr = (int) u32(f, 4); bits = u16(f, 14);
                fmt = true;
            } else if ("data".equals(id)) {
                if (!fmt) throw new IOException("fmt チャンクがありません");
                // 録音中に落ちてサイズが 0 のままのファイルも、実際の長さから救う
                long avail = totalLength > 0 ? totalLength - pos : size;
                long bytes = (size == 0 || size > avail) ? Math.max(0, avail) : size;
                return new Info(sr, ch, bits, pos, bytes);
            } else {
                skip(in, size);
            }
            pos += size + (size & 1);
            if ((size & 1) == 1) skip(in, 1);
        }
    }

    /** モノラルにまとめた 16bit サンプルを読む(ステレオは左右平均) */
    public static short[] readMono16(File file) throws IOException {
        Info info = readInfo(file);
        if (info.bits != 16) throw new IOException("16bit 以外には未対応");
        try (InputStream in = new FileInputStream(file)) {
            skip(in, info.dataOffset);
            int frames = (int) info.frames();
            short[] out = new short[frames];
            byte[] buf = new byte[8192 - 8192 % (2 * info.channels)];
            int f = 0;
            long left = (long) frames * 2 * info.channels;
            while (left > 0 && f < frames) {
                int n = in.read(buf, 0, (int) Math.min(buf.length, left));
                if (n < 0) break;
                left -= n;
                for (int i = 0; i + 2 * info.channels <= n && f < frames; i += 2 * info.channels) {
                    int sum = 0;
                    for (int c = 0; c < info.channels; c++) sum += (short) ((buf[i + 2 * c] & 0xff) | (buf[i + 2 * c + 1] << 8));
                    out[f++] = (short) (sum / info.channels);
                }
            }
            return f == frames ? out : java.util.Arrays.copyOf(out, f);
        }
    }

    public static void writeMono16(File file, short[] pcm, int from, int to, int sampleRate) throws IOException {
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(header(sampleRate, 1, 16, (long) (to - from) * 2));
            out.write(toBytes(pcm, from, to));
        }
    }

    public static byte[] toBytes(short[] pcm, int from, int to) {
        byte[] b = new byte[(to - from) * 2];
        for (int i = from, j = 0; i < to; i++, j += 2) { b[j] = (byte) pcm[i]; b[j + 1] = (byte) (pcm[i] >> 8); }
        return b;
    }

    public static byte[] encodeMono16(short[] pcm, int sampleRate) {
        // ByteArrayOutputStream.writeBytes は Android API 33 からなので write(byte[], int, int) を使う
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] h = header(sampleRate, 1, 16, (long) pcm.length * 2), d = toBytes(pcm, 0, pcm.length);
        o.write(h, 0, h.length);
        o.write(d, 0, d.length);
        return o.toByteArray();
    }

    // ---- バイト操作 ----
    static void ascii(byte[] b, int o, String s) { for (int i = 0; i < 4; i++) b[o + i] = (byte) s.charAt(i); }
    static void le16(byte[] b, int o, int v) { b[o] = (byte) v; b[o + 1] = (byte) (v >> 8); }
    static void le32(byte[] b, int o, long v) { for (int i = 0; i < 4; i++) b[o + i] = (byte) (v >> (8 * i)); }
    static int u16(byte[] b, int o) { return (b[o] & 0xff) | (b[o + 1] & 0xff) << 8; }
    static long u32(byte[] b, int o) { return (b[o] & 0xffL) | (b[o + 1] & 0xffL) << 8 | (b[o + 2] & 0xffL) << 16 | (b[o + 3] & 0xffL) << 24; }
    static String str(byte[] b, int o) { return new String(b, o, 4, java.nio.charset.StandardCharsets.US_ASCII); }

    static byte[] readN(InputStream in, int n) throws IOException {
        byte[] b = new byte[n];
        int off = 0;
        while (off < n) {
            int r = in.read(b, off, n - off);
            if (r < 0) throw new IOException("ファイルが途中で終わっています");
            off += r;
        }
        return b;
    }

    static void skip(InputStream in, long n) throws IOException {
        while (n > 0) {
            long s = in.skip(n);
            if (s <= 0) { if (in.read() < 0) throw new IOException("ファイルが途中で終わっています"); s = 1; }
            n -= s;
        }
    }
}
