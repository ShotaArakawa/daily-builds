import com.shotaarakawa.rokuon.core.*;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * 開発用: 「録音中」と「一覧+再生パネル」の 2 画面のプレビュー PNG を描く(core の計算をそのまま使う)。
 * 例: java RenderPreview docs/preview.png
 */
public class RenderPreview {
    static final Color BG = new Color(0x0B0C10), CARD = new Color(0x1F232D), LINE = new Color(0x2C3240), TEXT = new Color(0xF4F5F7),
            MUTED = new Color(0x9AA3B2), ACCENT = new Color(0xFFC24B), REC = new Color(0xFF4D5E), ON = new Color(0x1A1400),
            OK = new Color(0x59D99A);
    static final String FONT = "Noto Sans CJK JP";
    static final LocalDate TODAY = LocalDate.parse("2026-12-25");

    public static void main(String[] a) throws Exception {
        String out = a.length > 0 ? a[0] : "preview.png";
        int pw = 720, ph = 1480, gap = 40;
        BufferedImage img = new BufferedImage(pw * 2 + gap * 3, ph + gap * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x30343C));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        TakeList list = demo();
        screen((Graphics2D) g.create(gap, gap, pw, ph), pw, ph, list, true, null);
        screen((Graphics2D) g.create(gap * 2 + pw, gap, pw, ph), pw, ph, list, false, list.all().get(0));
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    static TakeList demo() {
        TakeList l = new TakeList();
        String[][] d = {
                {"2026-12-25T21:42:10", "マリーゴールド", "204000", "2", "サビの入りが走る"},
                {"2026-12-25T21:30:05", "マリーゴールド", "198000", "0", ""},
                {"2026-12-25T21:12:40", "", "95000", "0", "スケール練習"},
                {"2026-12-24T22:05:00", "マリーゴールド", "201000", "3", "これがベスト"},
                {"2026-12-24T21:50:00", "Cメジャー スケール", "60000", "0", ""},
                {"2026-12-23T20:10:00", "マリーゴールド", "210000", "1", ""},
        };
        for (int k = d.length - 1; k >= 0; k--) { // 録った順に追加(番号が実際と同じになる)
            String[] r = d[k];
            LocalDateTime at = LocalDateTime.parse(r[0]);
            Take t = new Take(Format.fileName(at), Format.defaultTitle(r[1], at, l.nextNumber(at.toLocalDate(), r[1])), r[1], at,
                    Long.parseLong(r[2]), Integer.parseInt(r[3]), r[4]);
            l.add(t);
        }
        return l;
    }

    /** 歌っぽい波形(フレーズごとの山と息継ぎ) */
    static short[] fakeAudio(int sr, double sec, long seed) {
        java.util.Random r = new java.util.Random(seed);
        short[] s = new short[(int) (sr * sec)];
        double env = 0;
        for (int i = 0; i < s.length; i++) {
            double t = i / (double) sr;
            double phrase = Math.sin(2 * Math.PI * t / 6.0);
            double target = phrase > -0.3 ? 0.25 + 0.35 * Math.abs(Math.sin(2 * Math.PI * t / 1.7)) : 0.01;
            if (t > sec * 0.62 && t < sec * 0.8) target *= 1.6;
            env += (target - env) * 0.0005;
            s[i] = (short) (Math.sin(2 * Math.PI * 220 * t) * env * 32767 * (0.8 + 0.2 * r.nextDouble()));
        }
        return s;
    }

    static void screen(Graphics2D g, int w, int h, TakeList list, boolean recording, Take sel) {
        g.setColor(BG);
        g.fillRect(0, 0, w, h);
        text(g, "練習ロクオン", 44, 24, 72, TEXT, true);
        pill(g, w - 136, 26, 112, 64, CARD, "設定", TEXT, 26);
        text(g, Stats.summary(list.all(), TODAY), 26, 24, 128, MUTED, false);
        g.setColor(CARD);
        g.fill(new RoundRectangle2D.Float(24, 150, w - 48, 90, 20, 20));
        text(g, "曲: マリーゴールド", 30, 48, 207, TEXT, false);
        // メーター
        int my = 270, mh = 40, lamp = 64, bw = w - 48 - lamp - 16;
        g.setColor(CARD);
        g.fill(new RoundRectangle2D.Float(24, my, bw, mh, 12, 12));
        double shown = recording ? -9 : -60, hold = recording ? -5 : -60;
        float pos = Level.position(shown) * bw, gx = Level.position(-18) * bw, yx = Level.position(-6) * bw;
        g.setColor(OK); g.fill(new RoundRectangle2D.Float(24, my, Math.min(pos, gx), mh, 12, 12));
        if (pos > gx) { g.setColor(ACCENT); g.fill(new Rectangle2D.Float(24 + gx, my, Math.min(pos, yx) - gx, mh)); }
        if (recording) { g.setColor(TEXT); float hx = Level.position(hold) * bw; g.fill(new Rectangle2D.Float(24 + hx - 3, my, 3, mh)); }
        g.setColor(LINE); g.fill(new RoundRectangle2D.Float(w - 24 - lamp, my, lamp, mh, 12, 12));
        text(g, "CLIP", 18, w - 24 - lamp + 12, my + 28, MUTED, false);
        text(g, recording ? "録音レベル: " + Level.advice(hold, false) : "録音レベル: 押すと表示", 24, 24, my + 80, recording ? OK : MUTED, false);
        // 録音ボタン
        int by = 390, bs = 224;
        g.setColor(recording ? CARD : REC);
        g.fill(new Ellipse2D.Float(24, by, bs, bs));
        g.setColor(REC);
        g.setStroke(new BasicStroke(8));
        g.draw(new Ellipse2D.Float(28, by + 4, bs - 8, bs - 8));
        String bl = recording ? "■ 止める" : "● 録音";
        text(g, bl, 34, 24 + (bs - width(g, bl, 34, true)) / 2, by + bs / 2 + 12, recording ? REC : TEXT, true);
        text(g, recording ? Format.elapsed(83_400) : Format.elapsed(sel != null ? sel.durationMs : 0), 68, 24 + bs + 32, by + 92, TEXT, true);
        pill(g, 24 + bs + 32, by + 128, w - 48 - bs - 32, 80, CARD, "カウント: 4拍・100BPM", TEXT, 26);
        // 一覧
        int y = by + bs + 70;
        text(g, "テイク", 34, 24, y, TEXT, true);
        pill(g, w - 200, y - 46, 176, 64, CARD, "すべて ▼", TEXT, 26);
        y += 20;
        int bottom = sel != null ? h - 520 : h - 10;
        Shape old = g.getClip();
        g.clipRect(0, y, w, bottom - y);
        for (Map.Entry<LocalDate, List<Take>> e : TakeList.byDay(list.all()).entrySet()) {
            long tot = 0;
            for (Take t : e.getValue()) tot += t.durationMs;
            y += 44;
            text(g, Format.dayHeader(e.getKey(), TODAY) + "  " + e.getValue().size() + " テイク・" + Format.minutes(tot), 26, 24, y, MUTED, true);
            y += 16;
            for (Take t : e.getValue()) {
                g.setColor(t == sel ? LINE : CARD);
                g.fill(new RoundRectangle2D.Float(24, y, w - 48, 112, 24, 24));
                text(g, t.title, 30, 44, y + 46, TEXT, true);
                String info = Format.duration(t.durationMs) + " ・ " + t.createdAt.getHour() + ":" + String.format("%02d", t.createdAt.getMinute())
                        + (t.stars > 0 ? " ・ " + t.starsLabel() : "") + (t.memo.isEmpty() ? "" : " ・ " + t.memo);
                text(g, info, 24, 44, y + 88, t.stars > 0 ? ACCENT : MUTED, false);
                pill(g, w - 24 - 20 - 100, y + 20, 100, 72, BG.brighter(), "▶", TEXT, 30);
                y += 124;
            }
        }
        g.setClip(old);
        if (sel != null) panel(g, w, h, list, sel);
    }

    static void panel(Graphics2D g, int w, int h, TakeList list, Take sel) {
        int py = h - 510;
        g.setColor(LINE);
        g.fill(new RoundRectangle2D.Float(0, py, w, 510, 32, 32));
        text(g, sel.title, 34, 24, py + 56, TEXT, true);
        pill(g, w - 24 - 84, py + 16, 84, 64, CARD, "×", TEXT, 30);
        text(g, Format.dayHeader(sel.day(), TODAY) + " " + sel.createdAt.getHour() + ":" + sel.createdAt.getMinute() + " ・ "
                + Format.duration(sel.durationMs) + " ・ 曲: " + sel.song, 24, 24, py + 98, MUTED, false);
        int wy = py + 120, wh = 128, ww = w - 48;
        g.setColor(CARD);
        g.fill(new RoundRectangle2D.Float(24, wy, ww, wh, 20, 20));
        int cols = ww / 6;
        float[] pk = Waveform.normalized(Waveform.peaks(fakeAudio(8000, sel.durationMs / 1000.0, 3), cols));
        float progress = 0.38f;
        for (int i = 0; i < cols; i++) {
            float x = 24 + i * 6f, amp = Math.max(2, pk[i] * wh * 0.44f);
            g.setColor((i / (float) cols) <= progress ? ACCENT : MUTED);
            g.fill(new Rectangle2D.Float(x, wy + wh / 2f - amp, 4, amp * 2));
        }
        g.setColor(TEXT);
        g.fill(new Rectangle2D.Float(24 + progress * ww - 2, wy, 4, wh));
        Take prev = list.previousOfSameSong(sel);
        text(g, "A: このテイク(「前と比較」で " + prev.title + " へ)", 22, 24, wy + wh + 34, ACCENT, false);
        int cy = wy + wh + 56, bw3 = (w - 48 - 32) / 3;
        pill(g, 24, cy, bw3, 80, CARD, "−5秒", TEXT, 28);
        pill(g, 24 + bw3 + 16, cy, bw3, 80, ACCENT, "一時停止", ON, 30);
        pill(g, 24 + 2 * (bw3 + 16), cy, bw3, 80, CARD, "前と比較", TEXT, 28);
        int sy = cy + 96, x = 24;
        for (int i = 0; i < 3; i++) { pill(g, x, sy, 72, 72, CARD, i < sel.stars ? "★" : "☆", i < sel.stars ? ACCENT : MUTED, 34); x += 80; }
        pill(g, x, sy, 178, 72, CARD, "名前・メモ", TEXT, 26); x += 186;
        pill(g, x, sy, 100, 72, CARD, "共有", TEXT, 26); x += 108;
        pill(g, x, sy, w - 24 - x, 72, CARD, "削除", new Color(0xFF6B6B), 26);
    }

    static void pill(Graphics2D g, int x, int y, int w, int h, Color bg, String s, Color fg, int size) {
        g.setColor(bg);
        g.fill(new RoundRectangle2D.Float(x, y, w, h, 20, 20));
        text(g, s, size, x + (w - width(g, s, size, false)) / 2, y + h / 2 + size * 0.36f, fg, false);
    }

    static int width(Graphics2D g, String s, int size, boolean bold) {
        return g.getFontMetrics(new Font(FONT, bold ? Font.BOLD : Font.PLAIN, size)).stringWidth(s);
    }

    static void text(Graphics2D g, String s, int size, float x, float y, Color c, boolean bold) {
        g.setFont(new Font(FONT, bold ? Font.BOLD : Font.PLAIN, size));
        g.setColor(c);
        g.drawString(s, x, y);
    }
}
