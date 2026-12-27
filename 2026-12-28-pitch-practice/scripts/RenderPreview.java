import com.shotaarakawa.onteidrill.core.*;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * 開発用: 「メニュー」「歌っている途中」「結果」の 3 画面のプレビュー PNG を描く。
 * 声は合成(少し低め+高い音でぶら下がる歌い方)して、アプリと同じ検出 → ならし → 採点を通した本物の数字で描く。
 * 例: java RenderPreview docs/preview.png
 */
public class RenderPreview {
    static final Color BG = new Color(0x0B0C10), CARD = new Color(0x1F232D), LINE = new Color(0x2C3240), TEXT = new Color(0xF4F5F7),
            MUTED = new Color(0x9AA3B2), ACCENT = new Color(0x5CE1C6), ON = new Color(0x042019), OK = new Color(0x59D99A),
            AMBER = new Color(0xFFC24B), DANGER = new Color(0xFF6B6B), MISS = new Color(0xFF7AA8);
    static final String FONT = "Noto Sans CJK JP";
    static final int SR = 44100, FRAME = 2048, HOP = 1024;
    static final float D = 2f; // density

    public static void main(String[] a) throws Exception {
        String out = a.length > 0 ? a[0] : "preview.png";
        int pw = 720, ph = 1480, gap = 40;
        BufferedImage img = new BufferedImage(pw * 3 + gap * 4, ph + gap * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x30343C));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());

        Exercise ex = Exercises.byId("five");
        VoiceRange range = VoiceRange.preset("male");
        int root = range.suggestedRoot(ex);
        Timeline tl = Timeline.build(ex, root, 80, Timeline.Mode.CALL_RESPONSE);
        List<double[]> pts = new ArrayList<>();
        Scorer sc = simulate(tl, pts);

        menu((Graphics2D) g.create(gap, gap, pw, ph), pw, ph, range);
        long mid = tl.scoredSlots().get(2).startMs + 300;
        practice((Graphics2D) g.create(gap * 2 + pw, gap, pw, ph), pw, ph, tl, sc, pts, mid, false);
        practice((Graphics2D) g.create(gap * 3 + pw * 2, gap, pw, ph), pw, ph, tl, sc, pts, tl.totalMs, true);
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out + " score=" + sc.total() + " mean=" + Format.cents(sc.meanCents()));
    }

    /** 少し低め(−8¢)、高い音ほど下がる(ソで −35¢)、各音の頭は下からずり上げる声 */
    static Scorer simulate(Timeline tl, List<double[]> pts) {
        int n = (int) (tl.totalMs / 1000.0 * SR);
        float[] pcm = new float[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            long ms = (long) (i * 1000.0 / SR);
            Timeline.Slot s = null;
            for (Timeline.Slot x : tl.scoredSlots()) if (ms >= x.startMs && ms < x.endMs - 40) s = x;
            if (s == null) { phase = 0; continue; }
            double into = ms - s.startMs;
            double scoop = into < 120 ? -0.6 * (1 - into / 120.0) : 0;
            double vib = into > 400 ? 0.12 * Math.sin(2 * Math.PI * 5.5 * ms / 1000.0) : 0;
            double m = s.midi - 0.08 - 0.27 * (s.midi - tl.root) / 7.0 + scoop + vib;
            phase += 2 * Math.PI * Notes.midiToHz(m) / SR;
            pcm[i] = (float) (0.3 * (Math.sin(phase) + 0.4 * Math.sin(2 * phase) + 0.2 * Math.sin(3 * phase)) / 1.6);
        }
        Scorer sc = new Scorer(tl, Scorer.Strictness.NORMAL, true);
        PitchDetector det = new PitchDetector(SR, FRAME);
        PitchSmoother sm = new PitchSmoother();
        float[] frame = new float[FRAME];
        for (int end = FRAME; end <= n; end += HOP) {
            System.arraycopy(pcm, end - FRAME, frame, 0, FRAME);
            PitchResult r = det.detect(frame);
            double m = sm.push(r.voiced ? r.midi() : Double.NaN);
            long t = Math.round((end - FRAME / 2.0) * 1000.0 / SR);
            sc.add(t, m);
            pts.add(new double[]{t, m});
        }
        return sc;
    }

    static Font font(float sp, boolean bold) { return new Font(FONT, bold ? Font.BOLD : Font.PLAIN, Math.round(sp * D)); }

    static void text(Graphics2D g, String s, float x, float y, float sp, Color c, boolean bold) {
        g.setFont(font(sp, bold));
        g.setColor(c);
        g.drawString(s, x, y);
    }

    static void center(Graphics2D g, String s, float cx, float y, float sp, Color c, boolean bold) {
        g.setFont(font(sp, bold));
        int w = g.getFontMetrics().stringWidth(s);
        g.setColor(c);
        g.drawString(s, cx - w / 2f, y);
    }

    static void button(Graphics2D g, float x, float y, float w, float h, String s, Color bg, Color fg, float sp) {
        g.setColor(bg);
        g.fill(new RoundRectangle2D.Float(x, y, w, h, 20 * D / 2, 20 * D / 2));
        center(g, s, x + w / 2, y + h / 2 + sp * D * 0.36f, sp, fg, true);
    }

    static Color scoreColor(int s) { return s >= 75 ? OK : s >= 50 ? AMBER : DANGER; }

    static void menu(Graphics2D g, int w, int h, VoiceRange range) {
        g.setColor(BG);
        g.fillRect(0, 0, w, h);
        float p = 12 * D, y = 36 * D;
        text(g, "音程ドリル", p, y, 26, TEXT, true);
        y += 24 * D;
        text(g, "今日 2 回 / 5日連続", p, y, 15, MUTED, false);
        y += 12 * D;
        int[] vals = {72, 75, -1, 78, 80, 84, 86};
        float slot = (w - 2 * p) / vals.length;
        for (int i = 0; i < vals.length; i++) {
            float cx = p + slot * i + slot / 2, base = y + 42 * D;
            if (vals[i] < 0) { g.setColor(LINE); g.fill(new Ellipse2D.Float(cx - 2 * D, base - 4 * D, 4 * D, 4 * D)); continue; }
            float top = base - 38 * D * vals[i] / 100f;
            g.setColor(i == vals.length - 1 ? ACCENT : scoreColor(vals[i]));
            g.fill(new RoundRectangle2D.Float(cx - slot * 0.3f, top, slot * 0.6f, base - top, 4 * D, 4 * D));
        }
        y += 58 * D;
        text(g, "直近 7 日の平均点", p, y, 11, MUTED, false);
        y += 18 * D;
        text(g, "声の高さ", p, y, 15, TEXT, true);
        y += 8 * D;
        float cw = (w - 2 * p - 12 * D) / 4;
        for (int i = 0; i < 4; i++) {
            VoiceRange r = VoiceRange.PRESETS[i];
            boolean sel = r.id.equals(range.id);
            button(g, p + i * (cw + 4 * D), y, cw, 40 * D, r.label, sel ? ACCENT : CARD, sel ? ON : TEXT, 13);
        }
        y += 58 * D;
        text(g, range.describe(), p, y, 12, MUTED, false);
        y += 14 * D;
        float hw = (w - 2 * p - 8 * D) / 2;
        button(g, p, y, hw, 44 * D, "テンポ 80", CARD, TEXT, 15);
        button(g, p + hw + 8 * D, y, hw, 44 * D, "お手本→自分", CARD, TEXT, 15);
        y += 52 * D;
        button(g, p, y, hw, 44 * D, "判定 ふつう", CARD, TEXT, 15);
        button(g, p + hw + 8 * D, y, hw, 44 * D, "オクターブ違い OK", CARD, TEXT, 15);
        y += 70 * D;
        text(g, "練習メニュー", p, y, 15, TEXT, true);
        y += 8 * D;
        int[] best = {91, 86, 78, -1, -1};
        for (int i = 0; i < 5; i++) {
            Exercise e = Exercises.all().get(i);
            g.setColor(CARD);
            g.fill(new RoundRectangle2D.Float(p, y, w - 2 * p, 78 * D, 24 * D, 24 * D));
            boolean lock = !e.free;
            text(g, e.name + (lock ? "  [Pro]" : ""), p + 12 * D, y + 24 * D, 17, lock ? MUTED : TEXT, true);
            if (best[i] >= 0) {
                g.setFont(font(13, false));
                String b = "ベスト " + best[i];
                text(g, b, w - p - 12 * D - g.getFontMetrics().stringWidth(b), y + 24 * D, 13, scoreColor(best[i]), false);
            }
            text(g, e.doremiPreview(), p + 12 * D, y + 46 * D, 14, ACCENT, false);
            String desc = e.description.length() > 26 ? e.description.substring(0, 26) + "…" : e.description;
            text(g, desc, p + 12 * D, y + 66 * D, 12, MUTED, false);
            y += 84 * D;
        }
    }

    static void practice(Graphics2D g, int w, int h, Timeline tl, Scorer sc, List<double[]> pts, long now, boolean result) {
        g.setColor(BG);
        g.fillRect(0, 0, w, h);
        float p = 12 * D;
        button(g, p, p, 96 * D, 40 * D, "← メニュー", CARD, TEXT, 15);
        text(g, tl.exercise.name, p + 108 * D, p + 27 * D, 18, TEXT, true);
        float ry = p + 50 * D;
        button(g, p, ry, 84 * D, 44 * D, "▼ 半音", CARD, TEXT, 15);
        button(g, w - p - 84 * D, ry, 84 * D, 44 * D, "▲ 半音", CARD, TEXT, 15);
        center(g, Format.root(tl.root), w / 2f, ry + 29 * D, 16, TEXT, true);

        float top = ry + 56 * D;
        float bottomArea = result ? 330 * D : 140 * D;
        float rollH = h - top - bottomArea;
        roll(g, p, top, w - 2 * p, rollH, tl, sc, pts, now, result);

        float y = top + rollH + 34 * D;
        if (!result) {
            double m = Double.NaN;
            for (double[] pt : pts) if (pt[0] <= now) m = pt[1];
            center(g, Format.sung(m, tl.root), w / 2f, y, 22, TEXT, true);
            center(g, "どうぞ!", w / 2f, y + 26 * D, 15, ACCENT, false);
            button(g, p, h - p - 56 * D, (w - 2 * p) * 0.41f, 56 * D, "半音ずつ: オフ", CARD, TEXT, 15);
            button(g, p + (w - 2 * p) * 0.43f, h - p - 56 * D, (w - 2 * p) * 0.57f, 56 * D, "ストップ", ACCENT, ON, 18);
        } else {
            int total = sc.total();
            center(g, Scorer.grade(total), w / 2f, y - 12 * D, 15, scoreColor(total), false);
            center(g, total + " 点", w / 2f, y + 26 * D, 34, scoreColor(total), true);
            float ay = y + 52 * D;
            for (String a : sc.advice()) {
                for (String line : wrap(g, "・" + a, w - 2 * p, 13)) {
                    text(g, line, p, ay, 13, TEXT, false);
                    ay += 18 * D;
                }
            }
            float bw = (w - 2 * p - 8 * D) / 2;
            button(g, p, h - p - 120 * D, bw, 44 * D, "▲ 半音上げて", CARD, TEXT, 15);
            button(g, p + bw + 8 * D, h - p - 120 * D, bw, 44 * D, "シェア", CARD, TEXT, 15);
            button(g, p, h - p - 56 * D, (w - 2 * p) * 0.41f, 56 * D, "半音ずつ: オフ", CARD, TEXT, 15);
            button(g, p + (w - 2 * p) * 0.43f, h - p - 56 * D, (w - 2 * p) * 0.57f, 56 * D, "もう一度", ACCENT, ON, 18);
        }
    }

    static List<String> wrap(Graphics2D g, String s, float width, float sp) {
        g.setFont(font(sp, false));
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (g.getFontMetrics().stringWidth(cur.toString() + c) > width) {
                out.add(cur.toString());
                cur.setLength(0);
                cur.append("  ");
            }
            cur.append(c);
        }
        out.add(cur.toString());
        return out;
    }

    /** PitchRollView.onDraw と同じ描き方 */
    static void roll(Graphics2D g, float left, float top, float w, float h, Timeline tl, Scorer sc, List<double[]> pts, long now, boolean fit) {
        float labelW = 44 * D;
        double lo = tl.lowestMidi() - 3, hi = tl.highestMidi() + 3;
        if (hi - lo < 12) { double mid = (lo + hi) / 2; lo = mid - 6; hi = mid + 6; }
        int rows = (int) Math.round(hi - lo) + 1;
        float rowH = h / rows;
        long t0, t1;
        if (fit) { t0 = tl.singStartMs - 300; t1 = tl.totalMs - Timeline.TAIL_MS + 300; }
        else { t0 = now - 1500; t1 = t0 + 6000; }
        float plotW = w - labelW;
        Shape clip = g.getClip();
        g.clip(new Rectangle2D.Float(left, top, w, h));
        for (int i = 0; i < rows; i++) {
            int midi = (int) Math.round(hi) - i;
            float y = top + i * rowH;
            int pc = Math.floorMod(midi, 12);
            boolean black = pc == 1 || pc == 3 || pc == 6 || pc == 8 || pc == 10;
            g.setColor(new Color(black ? 0x101218 : 0x161A22));
            g.fill(new Rectangle2D.Float(left + labelW, y, plotW, rowH));
            int off = midi - tl.root;
            for (int k = 0; k < tl.exercise.size(); k++) {
                if (tl.exercise.step(k) == off) { text(g, Notes.movableDo(off), left + 4 * D, y + rowH / 2 + 4 * D, 11, MUTED, false); break; }
            }
        }
        int[] scores = new int[sc.notes().size()];
        for (int i = 0; i < scores.length; i++) scores[i] = sc.notes().get(i).score();
        int si = 0;
        for (Timeline.Slot s : tl.slots()) {
            boolean vis = !(s.endMs < t0 || s.startMs > t1);
            float x0 = left + labelW + (float) (s.startMs - t0) / (t1 - t0) * plotW + 1.5f * D;
            float x1 = left + labelW + (float) (s.endMs - t0) / (t1 - t0) * plotW - 1.5f * D;
            float y = top + (float) ((hi - s.midi) * rowH) + rowH * 0.1f;
            RoundRectangle2D r = new RoundRectangle2D.Float(x0, y, x1 - x0, rowH * 0.8f, 8 * D, 8 * D);
            if (vis) {
                Color base = !s.scored ? LINE : fit ? scoreColor(scores[si]) : ACCENT;
                g.setColor(s.scored ? new Color(base.getRed(), base.getGreen(), base.getBlue(), fit ? 0x66 : 0x55) : base);
                g.fill(r);
                if (s.scored) {
                    g.setColor(base);
                    g.setStroke(new BasicStroke(1.5f * D));
                    g.draw(r);
                    if (fit && x1 - x0 > 26 * D) text(g, String.valueOf(scores[si]), x0 + 4 * D, y - 3 * D, 11, TEXT, false);
                }
            }
            if (s.scored) si++;
        }
        if (!fit && tl.singStartMs >= t0 && tl.singStartMs <= t1) {
            float xs = left + labelW + (float) (tl.singStartMs - t0) / (t1 - t0) * plotW;
            text(g, "あなたの番", xs, top + 14 * D, 12, ACCENT, false);
        }
        g.setStroke(new BasicStroke(3.5f * D, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        float px = Float.NaN, py = Float.NaN;
        for (double[] pt : pts) {
            long t = (long) pt[0];
            double m = pt[1];
            if (t > now || t < t0 - 200 || t > t1 || Double.isNaN(m)) { px = Float.NaN; continue; }
            Timeline.Slot target = tl.at(t);
            double shown = m;
            Color c = TEXT;
            if (target != null) {
                shown = target.midi + Scorer.cents(m, target.midi, true) / 100.0;
                if (target.scored) c = Math.abs(Scorer.cents(m, target.midi, true)) <= 30 ? OK : MISS;
            }
            float xx = left + labelW + (float) (t - t0) / (t1 - t0) * plotW;
            float yy = top + (float) ((hi - shown) * rowH + rowH / 2);
            if (!Float.isNaN(px) && Math.abs(yy - py) < rowH * 4) {
                g.setColor(c);
                g.draw(new Line2D.Float(px, py, xx, yy));
            }
            px = xx;
            py = yy;
        }
        if (!fit) {
            float xx = left + labelW + (float) (now - t0) / (t1 - t0) * plotW;
            g.setColor(new Color(0xF4, 0xF5, 0xF7, 0x88));
            g.setStroke(new BasicStroke(1.5f * D));
            g.draw(new Line2D.Float(xx, top, xx, top + h));
        }
        g.setClip(clip);
    }
}
