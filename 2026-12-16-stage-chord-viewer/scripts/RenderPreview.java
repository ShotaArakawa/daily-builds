import com.shotaarakawa.stagesheet.core.ChordPro;
import com.shotaarakawa.stagesheet.core.Display;
import com.shotaarakawa.stagesheet.core.SheetLayout;
import com.shotaarakawa.stagesheet.core.Song;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * 開発用: core の SheetLayout をそのまま使って、ステージ画面(SheetView と同じ寸法の考え方)を PNG に描く。
 * Android SDK がない環境で、コードの位置合わせ・折り返し・見出しの見え方を確かめるためのもの。
 * 使い方: scripts/render-preview.sh <曲のテキスト> <出力.png> [移調] [カポ] [幅dp]
 */
public class RenderPreview {
    static final float S = 2f; // 画面密度(dp → px)
    static final Color BG = new Color(0x0B0C10), CARD = new Color(0x1F232D), LINE = new Color(0x2C3240),
            TEXT = new Color(0xF4F5F7), MUTED = new Color(0x9AA3B2), ACCENT = new Color(0xFFC24B), SECTION = new Color(0x5CC8FF);

    public static void main(String[] a) throws Exception {
        String text = new String(Files.readAllBytes(Paths.get(a[0])), StandardCharsets.UTF_8);
        int transpose = a.length > 2 ? Integer.parseInt(a[2]) : 0;
        int capo = a.length > 3 ? Integer.parseInt(a[3]) : -1;
        int widthDp = a.length > 4 ? Integer.parseInt(a[4]) : 392;
        int heightDp = 820;
        Song song = ChordPro.parse(text);
        if (song.title.isEmpty() && !song.lines.isEmpty()) {
            song.title = song.lines.get(0).lyric().trim();
            song.dropTitleLine(song.title);
        }
        Display d = new Display(song, transpose, capo < 0 ? song.capo : capo);

        int W = Math.round(widthDp * S), H = Math.round(heightDp * S);
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(BG);
        g.fillRect(0, 0, W, H);

        float lp = 26 * S; // 歌詞 26sp
        final Font lyric = new Font("Noto Sans CJK JP", Font.PLAIN, Math.round(lp));
        final Font chord = new Font("Noto Sans CJK JP", Font.BOLD, Math.round(lp * 0.82f));
        Font section = new Font("Noto Sans CJK JP", Font.BOLD, Math.round(lp * 0.8f));
        Font comment = new Font("Noto Sans CJK JP", Font.ITALIC, Math.round(lp * 0.75f));
        Font title = new Font("Noto Sans CJK JP", Font.BOLD, Math.round(lp * 1.05f));
        Font meta = new Font("Noto Sans CJK JP", Font.PLAIN, Math.round(lp * 0.6f));
        Font ui = new Font("Noto Sans CJK JP", Font.PLAIN, Math.round(14 * S));
        Font uiBold = new Font("Noto Sans CJK JP", Font.BOLD, Math.round(15 * S));
        final FontMetrics lm = g.getFontMetrics(lyric), cm = g.getFontMetrics(chord);

        // 操作バー
        int barH = Math.round(104 * S);
        g.setColor(CARD);
        g.fillRect(0, 0, W, barH);
        drawButton(g, ui, "‹ 一覧", 6 * S, 6 * S, 64 * S, 40 * S, LINE, TEXT);
        g.setFont(uiBold);
        g.setColor(TEXT);
        g.drawString(song.title, 78 * S, 32 * S);
        drawButton(g, ui, "◀", W - 140 * S, 6 * S, 40 * S, 40 * S, LINE, TEXT);
        g.setFont(ui);
        g.setColor(MUTED);
        g.drawString("1/5", W - 92 * S, 31 * S);
        drawButton(g, ui, "▶", W - 50 * S, 6 * S, 40 * S, 40 * S, LINE, TEXT);
        float x = 6 * S;
        float y = 56 * S;
        x = drawButton(g, uiBold, "▶ 自動", x, y, 84 * S, 40 * S, ACCENT, new Color(0x1A1400)) + 10 * S;
        x = drawButton(g, ui, "−", x, y, 40 * S, 40 * S, LINE, TEXT) + 4 * S;
        g.setColor(TEXT); g.setFont(ui); g.drawString("×1.0", x, y + 26 * S); x += 40 * S;
        x = drawButton(g, ui, "+", x, y, 40 * S, 40 * S, LINE, TEXT) + 10 * S;
        x = drawButton(g, ui, "♭ −1", x, y, 52 * S, 40 * S, LINE, TEXT) + 4 * S;
        g.setColor(ACCENT); g.setFont(uiBold); g.drawString(d.soundingKey(), x, y + 26 * S); x += 30 * S;
        drawButton(g, ui, "♯ +1", x, y, 52 * S, 40 * S, LINE, TEXT);

        // 譜面
        float left = 14 * S;
        SheetLayout.Measurer m = new SheetLayout.Measurer() {
            @Override public float chord(String s) { return cm.stringWidth(s); }
            @Override public float lyric(String s) { return lm.stringWidth(s); }
        };
        List<SheetLayout.Row> rows = SheetLayout.layout(song, d, m, W - left - 10 * S, chord.getSize() * 0.35f);
        float top = barH;
        float ty = top + title.getSize() * 1.15f;
        g.setFont(title); g.setColor(TEXT); g.drawString(song.title, left, ty);
        String sub = song.artist.isEmpty() ? d.summary() : song.artist + (d.summary().isEmpty() ? "" : "  /  " + d.summary());
        java.util.List<String> metaLines = new java.util.ArrayList<>();
        if (g.getFontMetrics(meta).stringWidth(sub) <= W - left * 2) metaLines.add(sub);
        else { metaLines.add(song.artist); metaLines.add(d.summary()); }
        g.setFont(meta); g.setColor(MUTED);
        for (int i = 0; i < metaLines.size(); i++) g.drawString(metaLines.get(i), left, ty + meta.getSize() * (1.5f + 1.6f * i));
        float yy = top + title.getSize() * 1.4f + metaLines.size() * meta.getSize() * 1.6f + lp * 0.6f;
        for (SheetLayout.Row r : rows) {
            float h;
            switch (r.kind) {
                case BLANK: h = lp * 0.7f; break;
                case SECTION: h = section.getSize() * 1.9f; break;
                case COMMENT: h = comment.getSize() * 1.5f; break;
                default: h = (r.hasChords() ? chord.getSize() * 1.2f : 0) + (r.hasLyrics() || !r.hasChords() ? lp * 1.35f : lp * 0.3f);
            }
            if (yy > H) break;
            if (r.chorus) { g.setColor(LINE); g.fillRect(Math.round(4 * S), Math.round(yy), Math.round(3 * S), Math.round(h)); }
            switch (r.kind) {
                case BLANK: break;
                case SECTION: {
                    String t = r.lyrics.isEmpty() ? "" : r.lyrics.get(0).text;
                    FontMetrics sm = g.getFontMetrics(section);
                    float pad = section.getSize() * 0.35f, st = yy + section.getSize() * 0.35f;
                    g.setColor(new Color(0x5C, 0xC8, 0xFF, 0x33));
                    g.fillRoundRect(Math.round(left - pad), Math.round(st), Math.round(sm.stringWidth(t) + pad * 2), Math.round(section.getSize() * 1.35f), Math.round(pad * 2), Math.round(pad * 2));
                    g.setFont(section); g.setColor(SECTION); g.drawString(t, left, st + section.getSize() * 1.05f);
                    break;
                }
                case COMMENT:
                    g.setFont(comment); g.setColor(MUTED);
                    for (SheetLayout.Run run : r.lyrics) g.drawString(run.text, left + run.x, yy + comment.getSize() * 1.1f);
                    break;
                default:
                    g.setFont(chord); g.setColor(ACCENT);
                    for (SheetLayout.Run run : r.chords) g.drawString(run.text, left + run.x, yy + chord.getSize());
                    g.setFont(lyric); g.setColor(TEXT);
                    float ly = yy + (r.hasChords() ? chord.getSize() * 1.2f : 0) + lp;
                    for (SheetLayout.Run run : r.lyrics) g.drawString(run.text, left + run.x, ly);
            }
            yy += h;
        }
        // 下半分タップ=次 のガイド(説明用)
        g.setStroke(new BasicStroke(2 * S, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[]{8 * S, 8 * S}, 0));
        g.setColor(new Color(255, 255, 255, 40));
        int mid = Math.round(barH + (H - barH) / 2f);
        g.drawLine(0, mid, W, mid);
        g.dispose();
        javax.imageio.ImageIO.write(img, "png", new File(a[1]));
    }

    static float drawButton(Graphics2D g, Font f, String label, float x, float y, float w, float h, Color bg, Color fg) {
        g.setColor(bg);
        g.fillRoundRect(Math.round(x), Math.round(y), Math.round(w), Math.round(h), Math.round(10 * S), Math.round(10 * S));
        g.setFont(f);
        g.setColor(fg);
        FontMetrics fm = g.getFontMetrics(f);
        g.drawString(label, x + (w - fm.stringWidth(label)) / 2, y + h / 2 + fm.getAscent() / 2f - fm.getDescent() / 2f);
        return x + w;
    }
}
