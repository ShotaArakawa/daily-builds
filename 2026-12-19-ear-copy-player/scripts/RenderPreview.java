import com.shotaarakawa.mimicopi.core.Bookmark;
import com.shotaarakawa.mimicopi.core.KeyName;
import com.shotaarakawa.mimicopi.core.Loop;
import com.shotaarakawa.mimicopi.core.Peaks;
import com.shotaarakawa.mimicopi.core.SongState;
import com.shotaarakawa.mimicopi.core.Tempo;
import com.shotaarakawa.mimicopi.core.TimeFormat;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/**
 * 開発用: 再生画面(PlayerActivity と同じ並び・寸法)を PNG に描く。Android SDK なしで見た目を確かめ、
 * ストア用スクリーンショットの下書きにする。波形は合成した「曲」(静かなイントロ→Aメロ→サビ…)を
 * core の Peaks に通して作るので、波形の作り方もここで目視確認できる。
 * 使い方: scripts/render-preview.sh <出力.png>
 */
public class RenderPreview {
    static final float S = 2.5f; // dp → px
    static final Color BG = new Color(0x0B0C10), CARD = new Color(0x1F232D), LINE = new Color(0x2C3240),
            TEXT = new Color(0xF4F5F7), MUTED = new Color(0x9AA3B2), ACCENT = new Color(0xFFC24B),
            LOOPC = new Color(0x5CC8FF), ON_ACCENT = new Color(0x1A1400);

    static Graphics2D g;
    static String fontName = "Noto Sans CJK JP";

    public static void main(String[] a) throws Exception {
        int wDp = 392, hDp = 1130;
        BufferedImage img = new BufferedImage(px(wDp), px(hDp), BufferedImage.TYPE_INT_RGB);
        g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(BG);
        g.fillRect(0, 0, img.getWidth(), img.getHeight());

        long duration = 214_000;
        float[] peaks = synthPeaks(duration);
        SongState st = new SongState();
        st.speed = 0.75f;
        st.semitones = 2;
        st.originalKey = "C";
        st.originalBpm = 128;
        st.addBookmark(new Bookmark("イントロ", 0, 12_000));
        st.addBookmark(new Bookmark("Aメロ", 12_000, 41_500));
        st.addBookmark(new Bookmark("サビ", 62_300, 84_800));
        st.addBookmark(new Bookmark("ソロ", 131_000, 152_400));
        st.loop = st.bookmarks().get(2).toLoop();
        long pos = 71_400;

        float x0 = 12, w = wDp - 24, y = 12;
        // タイトル行
        button(x0, y, 48, 44, CARD, "←", TEXT, 15, false);
        text("夜明けのデモ曲(練習用)", x0 + 58, y + 29, 17, TEXT, true);
        button(x0 + w - 84, y, 84, 44, CARD, "キー/BPM", TEXT, 13, false);
        y += 54;

        // 波形
        float wh = 120;
        round(x0, y, w, wh, 10, CARD);
        drawWave(peaks, duration, pos, st, x0 + 6, y, w - 12, wh);
        y += wh + 4;
        text(TimeFormat.withTenths(pos) + " / " + TimeFormat.minSec(duration), x0, y + 28, 20, TEXT, true);
        text("サビ", x0 + w - 100 - 46, y + 27, 14, LOOPC, false);
        button(x0 + w - 100, y + 4, 100, 40, CARD, "区間を拡大", TEXT, 13, false);
        y += 48;

        // 再生操作
        float[] weights = {0.8f, 1.5f, 1.5f, 0.9f};
        String[] labels = {"|◀", "◀ 5秒", "II 停止", "5秒▶"};
        Color[] bgs = {CARD, LOOPC, ACCENT, CARD};
        Color[] fgs = {TEXT, BG, ON_ACCENT, TEXT};
        float total = 0;
        for (float f : weights) total += f;
        float bx = x0, gap = 8, usable = w - gap * 3;
        for (int i = 0; i < 4; i++) {
            float bw = usable * weights[i] / total;
            button(bx, y + 8, bw, 64, bgs[i], labels[i], fgs[i], i == 2 ? 22 : (i == 1 ? 20 : 17), i >= 1 && i <= 2);
            bx += bw + gap;
        }
        y += 80;
        g.setColor(LINE);
        g.fillRect(0, px(y), px(wDp), px(1));
        y += 6;

        // A-B ループ
        text("A-B ループ", x0, y + 30, 15, MUTED, true);
        y += 42;
        float third = (w - 16) / 3f;
        button(x0, y, third, 56, CARD, "A " + TimeFormat.withTenths(st.loop.a), TEXT, 15, false);
        button(x0 + third + 8, y, third, 56, CARD, "B " + TimeFormat.withTenths(st.loop.b), TEXT, 15, false);
        button(x0 + 2 * third + 16, y, third, 56, LOOPC, "ループ ON", BG, 15, true);
        y += 62;
        String[] nudges = {"A −0.1", "A +0.1", "B −0.1", "B +0.1"};
        float q = (w - 12) / 4f;
        for (int i = 0; i < 4; i++) button(x0 + i * (q + 4), y, q, 44, CARD, nudges[i], TEXT, 14, false);
        y += 50;
        text("区間 " + TimeFormat.withTenths(st.loop.length()) + " ・ 6 回くり返し", x0 + 2, y + 16, 13, MUTED, false);
        y += 22;

        // 速度
        text("速度(音程はそのまま)", x0, y + 32, 15, MUTED, true);
        y += 42;
        button(x0, y, 64, 52, CARD, "−", TEXT, 18, false);
        centered(Tempo.speedLabel(st.speed) + "  ♩=" + Math.round(Tempo.bpmAt(st.originalBpm, st.speed)), x0 + w / 2, y + 35, 22, TEXT, true);
        button(x0 + w - 64, y, 64, 52, CARD, "+", TEXT, 18, false);
        y += 58;
        for (int i = 0; i < Tempo.PRESETS.length; i++) {
            boolean sel = Tempo.PRESETS[i] == st.speed;
            button(x0 + i * (q + 4), y, q, 44, sel ? LINE : CARD, Tempo.speedLabel(Tempo.PRESETS[i]), sel ? ACCENT : TEXT, 14, sel);
        }
        y += 52;
        round(x0 + 6, y + 10, 20, 20, 4, ACCENT);
        text("✓", x0 + 10, y + 26, 14, ON_ACCENT, true);
        text("だんだん速く", x0 + 36, y + 26, 15, TEXT, false);
        button(x0 + w - 72, y, 72, 40, CARD, "設定", TEXT, 14, false);
        y += 44;
        text("いま 75% ・ 目標 100% まであと 10 周", x0 + 2, y + 12, 13, MUTED, false);
        y += 16;

        // キー
        text("キー(速さはそのまま)", x0, y + 32, 15, MUTED, true);
        y += 42;
        button(x0, y, 72, 52, CARD, "♭ −1", TEXT, 15, false);
        centered(Tempo.keyLabel(st.semitones, st.cents) + "  (" + KeyName.shifted(st.originalKey, st.semitones) + ")", x0 + w / 2, y + 34, 20, TEXT, true);
        button(x0 + w - 72, y, 72, 52, CARD, "♯ +1", TEXT, 15, false);
        y += 58;
        float u = (w - 8) / 3.4f;
        button(x0, y, u, 44, CARD, "−5¢", TEXT, 14, false);
        button(x0 + u + 4, y, u * 1.4f, 44, CARD, "原曲キー", TEXT, 14, false);
        button(x0 + u * 2.4f + 8, y, u, 44, CARD, "+5¢", TEXT, 14, false);
        y += 52;

        // ブックマーク
        text("区間ブックマーク", x0, y + 30, 15, MUTED, true);
        y += 40;
        for (Bookmark b : st.bookmarks()) {
            if (y > hDp - 50) break;
            boolean cur = b.equals(st.bookmarks().get(2));
            round(x0, y, w, 46, 10, cur ? LINE : CARD);
            text("● " + b.label(), x0 + 14, y + 29, 15, cur ? LOOPC : TEXT, cur);
            y += 52;
        }

        g.dispose();
        File out = new File(a.length > 0 ? a[0] : "preview.png");
        javax.imageio.ImageIO.write(img, "png", out);
        System.out.println("wrote " + out + " (" + img.getWidth() + "x" + img.getHeight() + ")");
    }

    /** 曲の構成に合わせて音量が変わる合成波形 → Peaks で 2000 ビンに */
    static float[] synthPeaks(long durationMs) {
        int sr = 8000;
        Peaks p = new Peaks(sr);
        Random r = new Random(7);
        long[] bounds = {0, 12_000, 41_500, 62_300, 84_800, 110_000, 131_000, 152_400, 178_000, 200_000, durationMs};
        double[] level = {0.18, 0.42, 0.55, 0.95, 0.35, 0.6, 0.85, 0.5, 1.0, 0.25};
        short[] buf = new short[sr / 10];
        long frames = durationMs * sr / 1000;
        for (long f = 0; f < frames; f += buf.length) {
            for (int i = 0; i < buf.length; i++) {
                long ms = (f + i) * 1000 / sr;
                int sec = 0;
                while (sec < level.length - 1 && ms >= bounds[sec + 1]) sec++;
                double beat = 0.65 + 0.35 * Math.pow(Math.max(0, Math.cos(2 * Math.PI * ms / 468.75)), 6);
                double v = level[sec] * beat * (0.7 + 0.3 * r.nextDouble()) * Math.sin((f + i) * 0.31);
                buf[i] = (short) Math.max(-32767, Math.min(32767, v * 32767));
            }
            p.addPcm16(buf, buf.length, 1);
        }
        return p.toBins(2000);
    }

    static void drawWave(float[] peaks, long duration, long pos, SongState st, float x, float y, float w, float h) {
        float top = 14, mid = y + top + (h - top) / 2f, half = (h - top) / 2f - 4;
        Loop l = st.loop;
        float ax = x + w * l.a / duration, bxp = x + w * l.b / duration;
        g.setColor(new Color(0x5C, 0xC8, 0xFF, 46));
        g.fillRect(px(ax), px(y), px(bxp - ax), px(h));
        g.setColor(LOOPC);
        g.fillRect(px(ax) - 2, px(y), 5, px(h));
        g.fillRect(px(bxp) - 2, px(y), 5, px(h));
        float headX = x + w * pos / duration;
        Color unplayed = new Color(0x9A, 0xA3, 0xB2, 150);
        for (float xx = x; xx < x + w; xx += 2) {
            int i = (int) Math.min(peaks.length - 1, (long) ((xx - x) / w * peaks.length));
            float bh = Math.max(0.5f, peaks[i] * half);
            g.setColor(xx <= headX ? ACCENT : unplayed);
            g.fillRect(px(xx), px(mid - bh), Math.max(1, px(1)), px(bh * 2));
        }
        float labelEnd = -1;
        for (Bookmark b : st.bookmarks()) {
            float mx = x + w * b.start / duration;
            g.setColor(LOOPC);
            g.fillRect(px(mx) - 1, px(y), 3, px(top));
            if (mx + 5 > labelEnd) {
                text(b.name, mx + 5, y + top - 3, 11, LOOPC, false);
                labelEnd = mx + 10 + g.getFontMetrics().stringWidth(b.name) / S;
            }
        }
        g.setColor(TEXT);
        g.setStroke(new BasicStroke(S * 2));
        g.drawLine(px(headX), px(y), px(headX), px(y + h));
    }

    static int px(float dp) { return Math.round(dp * S); }

    static Font font(float sp, boolean bold) { return new Font(fontName, bold ? Font.BOLD : Font.PLAIN, px(sp)); }

    static void round(float x, float y, float w, float h, float r, Color c) {
        g.setColor(c);
        g.fill(new RoundRectangle2D.Float(px(x), px(y), px(w), px(h), px(r * 2), px(r * 2)));
    }

    static void text(String s, float x, float y, float sp, Color c, boolean bold) {
        g.setFont(font(sp, bold));
        g.setColor(c);
        g.drawString(s, px(x), px(y));
    }

    static void centered(String s, float cx, float y, float sp, Color c, boolean bold) {
        g.setFont(font(sp, bold));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(c);
        g.drawString(s, px(cx) - fm.stringWidth(s) / 2, px(y));
    }

    static void button(float x, float y, float w, float h, Color bg, String label, Color fg, float sp, boolean bold) {
        round(x, y, w, h, 10, bg);
        g.setFont(font(sp, bold));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(fg);
        g.drawString(label, px(x + w / 2) - fm.stringWidth(label) / 2, px(y + h / 2) + (fm.getAscent() - fm.getDescent()) / 2);
    }
}
