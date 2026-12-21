import com.shotaarakawa.osaechord.core.*;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * 開発用: 「調べる」画面と「カポ」画面のプレビュー PNG を描く(Android の View と同じ DiagramLayout を使う)。
 * 例: java RenderPreview docs/preview.png F "Ab Fm Db Eb"
 */
public class RenderPreview {
    static final Color BG = new Color(0x0B0C10), CARD = new Color(0x1F232D), LINE = new Color(0x2C3240), TEXT = new Color(0xF4F5F7),
            MUTED = new Color(0x9AA3B2), ACCENT = new Color(0xFFC24B), ROOT = new Color(0x5CC8FF), ON = new Color(0x1A1400),
            DANGER = new Color(0xFF6B6B), OK = new Color(0x59D99A);
    static final String FONT = "Noto Sans CJK JP";

    public static void main(String[] a) throws Exception {
        String out = a.length > 0 ? a[0] : "preview.png";
        String chordName = a.length > 1 ? a[1] : "F";
        String song = a.length > 2 ? a[2] : "Ab Fm Db Eb";
        int pw = 720, ph = 1480, gap = 40;
        BufferedImage img = new BufferedImage(pw * 3 + gap * 4, ph + gap * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x30343C));
        g.fillRect(0, 0, img.getWidth(), img.getHeight());

        Graphics2D p1 = (Graphics2D) g.create(gap, gap, pw, ph);
        search(p1, pw, ph, Chord.parse(chordName), Tuning.GUITAR, 0);
        Graphics2D p2 = (Graphics2D) g.create(gap * 2 + pw, gap, pw, ph);
        capo(p2, pw, ph, Chord.parseList(song, null), Tuning.GUITAR);
        Graphics2D p3 = (Graphics2D) g.create(gap * 3 + pw * 2, gap, pw, ph);
        search(p3, pw, ph, Chord.parse("Am7"), Tuning.UKULELE, 0);
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    static void frame(Graphics2D g, int w, int h, Tuning t, int tab) {
        g.setColor(BG);
        g.fillRect(0, 0, w, h);
        text(g, "押さえ方図鑑", 24, 70, 44, TEXT, true, false);
        pill(g, w - 330, 30, 180, 64, CARD, t.label + " ▼", TEXT, 26);
        pill(g, w - 136, 30, 112, 64, CARD, "設定", TEXT, 26);
        String[] tabs = {"調べる", "逆引き", "カポ", "お気に入り"};
        int tw = (w - 48 - 24) / 4;
        for (int i = 0; i < 4; i++) pill(g, 24 + i * (tw + 8), 116, tw, 76, i == tab ? ACCENT : CARD, tabs[i], i == tab ? ON : TEXT, 28);
    }

    static void search(Graphics2D g, int w, int h, Chord c, Tuning t, int unused) {
        frame(g, w, h, t, 0);
        int y = 216;
        g.setColor(CARD);
        g.fill(new RoundRectangle2D.Float(24, y, w - 48, 80, 20, 20));
        text(g, c.name(), 32, 48, y + 52, TEXT, false, false);
        y += 100;
        int x = 24;
        for (int r = 0; r < 7; r++) {
            String n = Note.name(r, Chord.defaultFlats(r));
            pill(g, x, y, 92, 80, r == c.root ? ACCENT : CARD, n, r == c.root ? ON : TEXT, 30);
            x += 100;
        }
        y += 92;
        x = 24;
        String[] types = {"メジャー", "m", "7", "M7", "m7", "sus4", "add9"};
        for (String s : types) {
            boolean on = (s.equals("メジャー") && c.type.symbol.isEmpty()) || s.equals(c.type.symbol);
            int tw = Math.max(80, s.length() * 30 + 30);
            pill(g, x, y, tw, 72, on ? ACCENT : CARD, s, on ? ON : TEXT, 26);
            x += tw + 8;
        }
        y += 140;
        text(g, c.name(), 68, 24, y, TEXT, true, false);
        pill(g, w - 316, y - 66, 140, 72, CARD, "半音↓", TEXT, 26);
        pill(g, w - 164, y - 66, 140, 72, CARD, "半音↑", TEXT, 26);
        StringBuilder tones = new StringBuilder();
        for (int iv : c.type.tones) tones.append(tones.length() > 0 ? "・" : "").append(Note.name(c.root + iv, c.flats));
        text(g, c.type.reading + " | 構成音 " + tones, 26, 24, y + 46, MUTED, false, false);
        text(g, "タップで試聴 / ☆でお気に入り", 22, 24, y + 84, MUTED, false, false);
        y += 110;
        List<Voicing> vs = VoicingFinder.find(c, t, 4);
        int cw = (w - 48 - 16) / 2;
        for (int i = 0; i < vs.size(); i++) {
            int cx = 24 + (i % 2) * (cw + 16), cy = y + (i / 2) * (int) (cw * 1.15f + 150);
            card(g, cx, cy, cw, vs.get(i), c, t, null);
        }
    }

    static int card(Graphics2D g, int x, int y, int cw, Voicing v, Chord c, Tuning t, String title) {
        int dh = (int) (cw * 1.15f) - 24;
        int top = title != null ? 50 : 0;
        int ch = dh + 130 + top;
        g.setColor(CARD);
        g.fill(new RoundRectangle2D.Float(x, y, cw, ch, 24, 24));
        if (title != null) text(g, title, 34, x + cw / 2, y + 46, TEXT, true, true);
        diagram((Graphics2D) g.create(x + 12, y + 12 + top, cw - 24, dh), v, t, c, cw - 24, dh);
        int lv = v.difficultyLevel();
        text(g, v.difficultyLabel(), 26, x + 16, y + dh + 60 + top, lv == 1 ? OK : lv == 2 ? ACCENT : DANGER, false, false);
        text(g, "☆", 40, x + cw - 50, y + dh + 64 + top, ACCENT, false, false);
        text(g, v.code(), 24, x + 16, y + dh + 106 + top, MUTED, false, false);
        return ch;
    }

    static void capo(Graphics2D g, int w, int h, List<Chord> song, Tuning t) {
        frame(g, w, h, t, 2);
        int y = 240;
        text(g, "曲のコード(原曲キー)を並べて入力", 24, 24, y, MUTED, false, false);
        y += 16;
        g.setColor(CARD);
        g.fill(new RoundRectangle2D.Float(24, y, w - 48, 110, 20, 20));
        StringBuilder s = new StringBuilder();
        for (Chord c : song) s.append(c.name()).append(' ');
        text(g, s.toString().trim(), 32, 48, y + 64, TEXT, false, false);
        y += 130;
        pill(g, 24, y, w - 48, 92, ACCENT, "カポを計算", ON, 34);
        y += 116;
        List<Capo.Option> opts = Capo.options(song, t, Capo.MAX_CAPO);
        int best = Capo.best(opts);
        for (Capo.Option o : opts) {
            if (o.capo > 5) break;
            boolean b = o.capo == best;
            java.util.LinkedHashSet<String> uniq = new java.util.LinkedHashSet<>();
            for (Chord c : o.shapes) uniq.add(c.name());
            int rh = b ? 520 : 140;
            g.setColor(b ? LINE : CARD);
            g.fill(new RoundRectangle2D.Float(24, y, w - 48, rh, 24, 24));
            text(g, o.capo == 0 ? "カポなし" : "カポ " + o.capo, 34, 48, y + 52, b ? ACCENT : TEXT, true, false);
            int barres = o.barreCount();
            String right = (b ? "★おすすめ  " : "") + (barres == 0 ? "セーハなし" : "セーハ " + barres);
            text(g, right, 24, w - 48 - width(g, right, 24), y + 50, b ? ACCENT : MUTED, false, false);
            text(g, "押さえる形: " + String.join(" ", uniq), 30, 48, y + 102, TEXT, false, false);
            if (b) {
                int cx = 48, cw = 150;
                int i = 0;
                for (Chord c : o.shapes) {
                    Voicing v = o.voicings.get(i++);
                    if (v == null) continue;
                    card(g, cx, y + 130, cw + 10, v, c, t, c.name());
                    cx += cw + 22;
                }
            }
            y += rh + 12;
        }
    }

    static void diagram(Graphics2D g, Voicing v, Tuning t, Chord c, float w, float h) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        for (DiagramLayout.Prim p : DiagramLayout.build(v, t, c, DiagramLayout.Label.FINGER, w, h)) {
            Color col;
            switch (p.role) {
                case NUT: col = TEXT; break;
                case DOT: col = ACCENT; break;
                case ROOT: col = ROOT; break;
                case DOT_TEXT: col = ON; break;
                case MUTED: col = DANGER; break;
                default: col = MUTED;
            }
            g.setColor(col);
            switch (p.kind) {
                case LINE:
                    g.setStroke(new BasicStroke(p.size));
                    g.draw(new Line2D.Float(p.x1, p.y1, p.x2, p.y2));
                    break;
                case DOT:
                    g.fill(new Ellipse2D.Float(p.x1 - p.size, p.y1 - p.size, p.size * 2, p.size * 2));
                    break;
                case BAR:
                    g.fill(new RoundRectangle2D.Float(p.x1, p.y1, p.x2 - p.x1, p.y2 - p.y1, p.size * 2, p.size * 2));
                    break;
                case OPEN:
                    g.setStroke(new BasicStroke(Math.max(1.5f, p.size * 0.28f)));
                    g.draw(new Ellipse2D.Float(p.x1 - p.size, p.y1 - p.size, p.size * 2, p.size * 2));
                    break;
                case MUTE:
                    g.setStroke(new BasicStroke(p.size));
                    g.draw(new Line2D.Float(p.x1, p.y1, p.x2, p.y2));
                    g.draw(new Line2D.Float(p.x1, p.y2, p.x2, p.y1));
                    break;
                case TEXT:
                    g.setFont(new Font(FONT, p.role == DiagramLayout.Role.DOT_TEXT ? Font.BOLD : Font.PLAIN, Math.round(p.size)));
                    int tw = g.getFontMetrics().stringWidth(p.text);
                    g.drawString(p.text, p.x1 - tw / 2f, p.y1 + p.size * 0.36f);
                    break;
            }
        }
    }

    static int width(Graphics2D g, String s, int size) {
        g.setFont(new Font(FONT, Font.PLAIN, size));
        return g.getFontMetrics().stringWidth(s);
    }

    static void text(Graphics2D g, String s, int size, int x, int y, Color c, boolean bold, boolean center) {
        g.setFont(new Font(FONT, bold ? Font.BOLD : Font.PLAIN, size));
        g.setColor(c);
        int dx = center ? g.getFontMetrics().stringWidth(s) / 2 : 0;
        g.drawString(s, x - dx, y);
    }

    static void pill(Graphics2D g, int x, int y, int w, int h, Color bg, String s, Color fg, int size) {
        g.setColor(bg);
        g.fill(new RoundRectangle2D.Float(x, y, w, h, 20, 20));
        g.setFont(new Font(FONT, Font.PLAIN, size));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(fg);
        g.drawString(s, x + (w - fm.stringWidth(s)) / 2, y + (h + fm.getAscent() - fm.getDescent()) / 2);
    }
}
