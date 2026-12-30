import com.shotaarakawa.tatan.core.*;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * 開発用: 「メニュー」「叩いている途中」「結果」の 3 画面のプレビュー PNG を描く(Android の RhythmView と同じ描き方を AWT でまねる)。
 * 叩き方は合成(裏の音が 44ms 遅れる・表は少し走る・ばらつき 12ms)して、アプリと同じ対応づけ → 採点を通した本物の数字で描く。
 * 例: java RenderPreview docs/preview.png
 */
public class RenderPreview {
    static final Color BG = new Color(0x0B0C10), CARD = new Color(0x1F232D), LINE = new Color(0x2C3240), TEXT = new Color(0xF4F5F7),
            MUTED = new Color(0x9AA3B2), ACCENT = new Color(0x5CE1C6), ON = new Color(0x042019), OK = new Color(0x59D99A),
            AMBER = new Color(0xFFC24B), DANGER = new Color(0xFF6B6B);
    static final String FONT = "Noto Sans CJK JP";
    static final float D = 2f;

    public static void main(String[] a) throws Exception {
        String out = a.length > 0 ? a[0] : "preview.png";
        int pw = 720, ph = 1480, gap = 40;
        BufferedImage img = new BufferedImage(pw * 3 + gap * 4, ph + gap * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x30343C));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());

        Rhythm r = Rhythms.byId("e");
        Timeline tl = Timeline.drill(r, 92, 4, true);
        double[] taps = simulate(tl);
        Scorer.Result res = Scorer.score(tl, taps, Scorer.Strictness.NORMAL);

        menu(sub(g, gap, gap, pw, ph), pw, ph, Rhythms.byId("sync"));
        practice(sub(g, gap * 2 + pw, gap, pw, ph), pw, ph, tl, taps);
        result(sub(g, gap * 3 + pw * 2, gap, pw, ph), pw, ph, tl, res);
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out + " score=" + res.score + " mean=" + Format.ms(res.meanMs) + " advice=" + res.advice);
    }

    static Graphics2D sub(Graphics2D g, int x, int y, int w, int h) {
        Graphics2D s = (Graphics2D) g.create(x, y, w, h);
        s.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        s.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        s.setColor(BG);
        s.fillRect(0, 0, w, h);
        return s;
    }

    static double[] simulate(Timeline tl) {
        java.util.Random rnd = new java.util.Random(4);
        double[] t = new double[tl.expected.length];
        for (int i = 0; i < t.length; i++) {
            boolean on = tl.rhythm.onBeat[tl.expectedIndex[i]];
            t[i] = tl.expected[i] - 12 + (on ? 0 : 44) + 12 * rnd.nextGaussian();
        }
        return t;
    }

    // ---------- 共通 ----------
    static void text(Graphics2D g, String s, float x, float y, float sp, Color c, boolean bold) {
        g.setFont(new Font(FONT, bold ? Font.BOLD : Font.PLAIN, Math.round(sp * D)));
        g.setColor(c);
        g.drawString(s, x, y);
    }

    static void center(Graphics2D g, String s, float cx, float y, float sp, Color c, boolean bold) {
        g.setFont(new Font(FONT, bold ? Font.BOLD : Font.PLAIN, Math.round(sp * D)));
        int w = g.getFontMetrics().stringWidth(s);
        g.setColor(c);
        g.drawString(s, cx - w / 2f, y);
    }

    static void button(Graphics2D g, String s, float x, float y, float w, float h, boolean primary) {
        g.setColor(primary ? ACCENT : CARD);
        g.fill(new RoundRectangle2D.Float(x, y, w, h, 20 * D / 2, 20 * D / 2));
        center(g, s, x + w / 2, y + h / 2 + (primary ? 9 : 7) * D / 2 * 1.3f, primary ? 18 : 15, primary ? ON : TEXT, primary);
    }

    static Color judgeColor(int j) { return j == 0 ? OK : j == 1 ? AMBER : j == 2 ? DANGER : MUTED; }

    /** RhythmView と同じ描き方 */
    static void rhythm(Graphics2D g, float x0, float y0, float w, float h, Rhythm r, double beatMs, double[] per, Scorer.Strictness st,
                       double[] tapPos, int[] tapJ, double playhead) {
        int rows = r.bars;
        float rowH = h / rows;
        float left = x0 + 14 * D, right = x0 + w - 14 * D, span = right - left;
        int bpb = r.beatsPerBar;
        for (int row = 0; row < rows; row++) {
            float top = y0 + row * rowH, cy = top + rowH * 0.55f;
            for (int k = 0; k < bpb; k++) {
                int div = Math.max(1, r.divisions[row * bpb + k]);
                for (int j = 0; j < div; j++) {
                    float x = left + span * (k + (float) j / div) / bpb;
                    g.setColor(j == 0 ? MUTED : LINE);
                    g.setStroke(new BasicStroke(j == 0 ? 2 * D : D));
                    float len = j == 0 ? rowH * 0.32f : rowH * 0.16f;
                    g.draw(new Line2D.Float(x, cy - len, x, cy + len * 0.35f));
                }
                text(g, Integer.toString(k + 1), left + span * k / bpb + 3 * D, top + 13 * D, 11, MUTED, false);
            }
            g.setColor(LINE);
            g.setStroke(new BasicStroke(2 * D));
            g.draw(new Line2D.Float(left, cy, right, cy));
            g.draw(new Line2D.Float(right, cy - rowH * 0.32f, right, cy + rowH * 0.32f));
        }
        float rad = Math.min(11 * D, rowH * 0.14f);
        for (int i = 0; i < r.onsets.length; i++) {
            double b = r.onsets[i];
            int row = Math.min(rows - 1, (int) Math.floor(b / bpb));
            float cy = y0 + row * rowH + rowH * 0.55f;
            float x = left + (float) (span * (b - row * bpb) / bpb);
            Color col = per == null ? TEXT : judgeColor(Scorer.judge(per[i], st));
            g.setColor(col);
            g.fill(new Ellipse2D.Float(x - rad, cy - rad, rad * 2, rad * 2));
            if (per != null) {
                double ms = per[i];
                if (Double.isNaN(ms)) center(g, "ミス", x, cy + rad + 14 * D, 10, MUTED, false);
                else {
                    float dx = (float) (span / bpb * (ms / beatMs));
                    g.setStroke(new BasicStroke(3 * D));
                    g.draw(new Line2D.Float(x, cy - rad - 6 * D, x + dx, cy - rad - 6 * D));
                    center(g, Format.ms(ms).replace("ms", ""), x, cy + rad + 14 * D, 10, col, false);
                }
            }
        }
        if (tapPos != null) {
            for (int t = 0; t < tapPos.length; t++) {
                double b = tapPos[t] * r.lengthBeats();
                int row = Math.max(0, Math.min(rows - 1, (int) Math.floor(b / bpb)));
                float cy = y0 + row * rowH + rowH * 0.55f;
                float x = left + (float) (span * (b - row * bpb) / bpb);
                g.setColor(judgeColor(tapJ[t]));
                g.setStroke(new BasicStroke(3 * D));
                g.draw(new Line2D.Float(x, cy - rowH * 0.36f, x, cy - rad - 2 * D));
            }
        }
        if (playhead >= 0) {
            double b = playhead * r.lengthBeats();
            int row = Math.max(0, Math.min(rows - 1, (int) Math.floor(b / bpb)));
            float x = left + (float) (span * (b - row * bpb) / bpb);
            g.setColor(ACCENT);
            g.setStroke(new BasicStroke(2 * D));
            g.draw(new Line2D.Float(x, y0 + row * rowH + 4 * D, x, y0 + (row + 1) * rowH - 4 * D));
        }
    }

    // ---------- 画面 ----------
    static void menu(Graphics2D g, int w, int h, Rhythm r) {
        float p = 12 * D, y = p + 26 * D;
        text(g, "リズム感ドリル", p, y, 24, TEXT, true);
        text(g, "今日 2 回 / 5日連続", w - p - 128 * D, y - 4 * D, 13, MUTED, false);
        y += 22 * D;
        text(g, "クリックに合わせて画面を叩くと、ずれを ms で表示", p, y, 13, MUTED, false);
        y += 12 * D;
        float bw = (w - 2 * p - 8 * D) / 2;
        button(g, "見て叩く", p, y, bw, 46 * D, true);
        button(g, "テンポキープ", p + bw + 8 * D, y, bw, 46 * D, false);
        y += 66 * D;
        text(g, "譜面を見ながらクリックに合わせて叩きます。", p, y, 13, MUTED, false);
        y += 18 * D;
        text(g, "表・裏・3 連のどこでずれるかが分かります", p, y, 13, MUTED, false);
        y += 14 * D;
        float ch = 150 * D;
        g.setColor(CARD);
        g.fill(new RoundRectangle2D.Float(p, y, w - 2 * p, ch, 24 * D / 2, 24 * D / 2));
        text(g, r.name, p + 12 * D, y + 32 * D, 20, TEXT, true);
        text(g, Format.level(r.level), w - p - 80 * D, y + 30 * D, 13, AMBER, false);
        text(g, r.hint, p + 12 * D, y + 52 * D, 13, MUTED, false);
        rhythm(g, p + 12 * D, y + 58 * D, w - 2 * p - 24 * D, 70 * D, r, 60000.0 / 96, null, Scorer.Strictness.NORMAL, null, null, -1);
        text(g, "合格した最高 BPM: 92", p + 12 * D, y + ch - 10 * D, 13, MUTED, false);
        y += ch + 14 * D;
        float sw = (w - 2 * p) / 5.6f;
        String[] st = {"−5", "−1", null, "+1", "+5"};
        float x = p;
        for (String s : st) {
            if (s == null) {
                center(g, "BPM 96", x + sw * 0.8f, y + 32 * D, 22, TEXT, true);
                x += sw * 1.6f;
                continue;
            }
            button(g, s, x + 2 * D, y, sw - 4 * D, 46 * D, false);
            x += sw;
        }
        y += 56 * D;
        float ow = (w - 2 * p - 16 * D);
        button(g, "お手本: 先に聴く", p, y, ow * 0.41f, 46 * D, false);
        button(g, "4 周", p + ow * 0.41f + 8 * D, y, ow * 0.24f, 46 * D, false);
        button(g, "判定: ふつう", p + ow * 0.65f + 16 * D, y, ow * 0.35f, 46 * D, false);
        y += 56 * D;
        button(g, "合格したら自動で +5 BPM: オン", p, y, w - 2 * p, 46 * D, false);
        y += 58 * D;
        button(g, "はじめる(15秒)", p, y, w - 2 * p, 64 * D, true);
        y += 76 * D;
        button(g, "タイミング調整(+42ms)", p, y, (w - 2 * p) * 0.6f, 46 * D, false);
        button(g, "記録", p + (w - 2 * p) * 0.6f + 8 * D, y, (w - 2 * p) * 0.4f - 8 * D, 46 * D, false);
    }

    static void practice(Graphics2D g, int w, int h, Timeline tl, double[] taps) {
        float p = 12 * D, y = p + 14 * D;
        text(g, tl.rhythm.name + "  BPM " + tl.bpm, p, y, 14, MUTED, false);
        // 3 周目の途中
        double now = tl.judgeStartMs + tl.barMs * 2 + tl.barMs * 0.62;
        center(g, "叩いて! 3/4", w / 2f, y + 42 * D, 26, TEXT, true);
        int n = 0;
        for (int i = 0; i < taps.length; i++) if (tl.expectedLoop[i] == 2 && taps[i] < now) n++;
        double[] pos = new double[n];
        int[] j = new int[n];
        int k = 0;
        for (int i = 0; i < taps.length; i++) {
            if (tl.expectedLoop[i] != 2 || taps[i] >= now) continue;
            pos[k] = Math.max(0, Math.min(0.999, (tl.rhythm.onsets[tl.expectedIndex[i]] + (taps[i] - tl.expected[i]) / tl.beatMs) / tl.rhythm.lengthBeats()));
            j[k++] = Scorer.judge(taps[i] - tl.expected[i], Scorer.Strictness.NORMAL);
        }
        float rv = 80 * D;
        rhythm(g, p, y + 60 * D, w - 2 * p, rv, tl.rhythm, tl.beatMs, null, Scorer.Strictness.NORMAL, pos, j, tl.patternPos(now));
        float top = y + 60 * D + rv + 8 * D, bottom = h - p - 52 * D - 8 * D;
        g.setColor(new Color(0x24402F)); // 直前のタップがぴったりで少し光っている
        g.fill(new RoundRectangle2D.Float(p, top, w - 2 * p, bottom - top, 36 * D / 2, 36 * D / 2));
        center(g, "ここを叩く", w / 2f, (top + bottom) / 2 - 4 * D, 15, MUTED, false);
        center(g, "(ペダル・キーボードでも OK)", w / 2f, (top + bottom) / 2 + 18 * D, 15, MUTED, false);
        button(g, "やめる", p, h - p - 52 * D, w - 2 * p, 52 * D, false);
    }

    static void result(Graphics2D g, int w, int h, Timeline tl, Scorer.Result r) {
        float p = 12 * D, y = p + 14 * D;
        text(g, tl.rhythm.name + "  BPM " + tl.bpm + "  判定 " + r.strictness.label, p, y, 14, MUTED, false);
        Color sc = r.score >= Scorer.PASS ? OK : r.score >= 60 ? AMBER : DANGER;
        center(g, r.score + " 点", w / 2f, y + 76 * D, 56, sc, true);
        center(g, "ぴったり " + r.great + " / おしい " + r.good + " / ずれ " + r.off + " / ミス " + r.missed, w / 2f, y + 104 * D, 14, TEXT, false);
        center(g, "平均 " + Format.lateEarly(r.meanMs) + "   ばらつき ±" + Math.round(r.spreadMs) + "ms", w / 2f, y + 126 * D, 15, MUTED, false);
        float ry = y + 140 * D;
        rhythm(g, p, ry, w - 2 * p, 90 * D, tl.rhythm, tl.beatMs, r.perNoteMeanMs, r.strictness, null, null, -1);
        ry += 90 * D + 14 * D;
        text(g, "音ごとの平均のずれ(右の線 = 遅い / 左 = 早い)", p, ry, 12, MUTED, false);
        ry += 26 * D;
        for (String a : r.advice) {
            for (String line : wrap(g, "・" + a, w - 2 * p, 15)) {
                text(g, line, p, ry, 15, TEXT, false);
                ry += 22 * D;
            }
            ry += 4 * D;
        }
        ry += 10 * D;
        float bw = (w - 2 * p - 8 * D);
        button(g, r.passed() ? "次は BPM " + (tl.bpm + 5) : "もう一度", p, ry, bw * 0.56f, 56 * D, true);
        if (!r.passed()) button(g, "メニュー", p + bw * 0.56f + 8 * D, ry, bw * 0.44f, 56 * D, false);
        ry += 66 * D;
        button(g, "メニュー", p, ry, bw / 2, 46 * D, false);
        button(g, "結果をシェア", p + bw / 2 + 8 * D, ry, bw / 2, 46 * D, false);
    }

    static java.util.List<String> wrap(Graphics2D g, String s, float width, float sp) {
        g.setFont(new Font(FONT, Font.PLAIN, Math.round(sp * D)));
        FontMetrics fm = g.getFontMetrics();
        java.util.List<String> out = new java.util.ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (fm.stringWidth(cur.toString() + c) > width) {
                out.add(cur.toString());
                cur.setLength(0);
                cur.append("  ");
            }
            cur.append(c);
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }
}
