package com.shotaarakawa.rokuon.core;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import org.junit.Test;

public class WavTest {
    static short[] sine(int sr, double freq, double sec, double amp) {
        short[] s = new short[(int) (sr * sec)];
        for (int i = 0; i < s.length; i++) s[i] = (short) (Math.sin(2 * Math.PI * freq * i / sr) * amp * 32767);
        return s;
    }

    @Test public void headerIsStandard44Bytes() throws Exception {
        byte[] h = Wav.header(44100, 1, 16, 88200);
        assertEquals(44, h.length);
        Wav.Info i = Wav.readInfo(new ByteArrayInputStream(h), 44 + 88200);
        assertEquals(44100, i.sampleRate);
        assertEquals(1, i.channels);
        assertEquals(16, i.bits);
        assertEquals(44, i.dataOffset);
        assertEquals(1000, i.durationMs());
    }

    @Test public void roundTripMono() throws Exception {
        short[] s = sine(48000, 440, 0.5, 0.5);
        File f = File.createTempFile("rokuon_rt", ".wav");
        Wav.writeMono16(f, s, 0, s.length, 48000);
        assertEquals(44 + s.length * 2L, f.length());
        assertArrayEquals(s, Wav.readMono16(f));
        assertEquals(500, Wav.readInfo(f).durationMs());
    }

    @Test public void writeRangeKeepsOnlyRange() throws Exception {
        short[] s = new short[1000];
        for (int i = 0; i < s.length; i++) s[i] = (short) i;
        File f = File.createTempFile("rokuon_rg", ".wav");
        Wav.writeMono16(f, s, 100, 300, 8000);
        short[] r = Wav.readMono16(f);
        assertEquals(200, r.length);
        assertEquals(100, r[0]);
        assertEquals(299, r[199]);
    }

    @Test public void patchSizesAfterStreamingRecord() throws Exception {
        // 録音と同じ手順: サイズ 0 のヘッダ → PCM を追記 → 停止時に書き直す
        short[] s = sine(44100, 220, 0.25, 0.3);
        File f = File.createTempFile("rokuon_st", ".wav");
        try (RandomAccessFile raf = new RandomAccessFile(f, "rw")) {
            raf.write(Wav.header(44100, 1, 16, 0));
            raf.write(Wav.toBytes(s, 0, s.length));
            Wav.patchSizes(raf, s.length * 2L);
        }
        Wav.Info i = Wav.readInfo(f);
        assertEquals(s.length * 2L, i.dataBytes);
        assertArrayEquals(s, Wav.readMono16(f));
    }

    @Test public void recoversFileWithZeroSize() throws Exception {
        // 録音中にアプリが落ちてヘッダのサイズが 0 のまま → 実際の長さから読む
        short[] s = sine(44100, 220, 0.1, 0.3);
        File f = File.createTempFile("rokuon_cr", ".wav");
        try (FileOutputStream o = new FileOutputStream(f)) {
            o.write(Wav.header(44100, 1, 16, 0));
            o.write(Wav.toBytes(s, 0, s.length));
        }
        assertEquals(s.length, Wav.readMono16(f).length);
    }

    @Test public void stereoWithExtraChunkIsMixedToMono() throws Exception {
        // LIST チャンク(奇数長)付きのステレオ WAV
        int frames = 100;
        byte[] list = "LIST".getBytes("US-ASCII");
        byte[] fmt = Wav.header(8000, 2, 16, frames * 4L);
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        o.write(fmt, 0, 36);
        o.write(list); o.write(new byte[]{3, 0, 0, 0, 'a', 'b', 'c', 0});
        o.write(fmt, 36, 8);
        for (int i = 0; i < frames; i++) {
            short l = 1000, r = 3000;
            o.write(new byte[]{(byte) l, (byte) (l >> 8), (byte) r, (byte) (r >> 8)});
        }
        File f = File.createTempFile("rokuon_st2", ".wav");
        try (FileOutputStream fo = new FileOutputStream(f)) { o.writeTo(fo); }
        short[] m = Wav.readMono16(f);
        assertEquals(frames, m.length);
        assertEquals(2000, m[0]);
        assertEquals(2, Wav.readInfo(f).channels);
    }

    @Test(expected = java.io.IOException.class) public void rejectsNonWav() throws Exception {
        Wav.readInfo(new ByteArrayInputStream("hello world, not a wav".getBytes()), 22);
    }

    @Test public void encodeMatchesWrite() throws Exception {
        short[] s = sine(8000, 100, 0.05, 0.2);
        byte[] b = Wav.encodeMono16(s, 8000);
        assertEquals(44 + s.length * 2, b.length);
        assertEquals((byte) s[1], b[46]);
    }
}
