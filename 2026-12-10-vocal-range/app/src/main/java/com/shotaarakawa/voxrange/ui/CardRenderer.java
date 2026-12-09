package com.shotaarakawa.voxrange.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import com.shotaarakawa.voxrange.R;
import com.shotaarakawa.voxrange.core.Notes;
import com.shotaarakawa.voxrange.core.VoiceGuide;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** SNS 用の結果カード(1080×1080 PNG)を作って cache/share/ に書き出す。 */
final class CardRenderer {
    static final int SIZE = 1080;

    private CardRenderer() {}

    static Bitmap render(Context ctx, int low, int high) {
        Bitmap bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawColor(0xFF101826);

        p.setColor(0xFF1C2638);
        c.drawRoundRect(new RectF(60, 60, SIZE - 60, SIZE - 60), 48, 48, p);

        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xFF93A0B8);
        p.setTextSize(44);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText(ctx.getString(R.string.card_title), SIZE / 2f, 200, p);

        p.setColor(0xFFEEF3FA);
        p.setTextSize(128);
        c.drawText(Notes.karaoke(low) + " – " + Notes.karaoke(high), SIZE / 2f, 390, p);

        p.setTypeface(Typeface.DEFAULT);
        p.setColor(0xFF93A0B8);
        p.setTextSize(48);
        int[] span = Notes.span(low, high);
        c.drawText(Notes.scientific(low) + " – " + Notes.scientific(high) + "  ·  "
                + ctx.getString(R.string.span_format, span[0], span[1]), SIZE / 2f, 470, p);

        VoiceGuide.Type type = VoiceGuide.closest(low, high);
        if (type != null) {
            p.setColor(0xFFFFB347);
            p.setTextSize(52);
            c.drawText(ctx.getString(R.string.voice_type_format, Texts.voiceType(ctx, type)), SIZE / 2f, 570, p);
        }

        RangeBarView.drawKeyboard(c, p, new RectF(120, 650, SIZE - 120, 820), low, high, Double.NaN, 3f);

        p.setColor(0xFF6FD3C0);
        p.setTextSize(42);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawText(ctx.getString(R.string.card_footer), SIZE / 2f, 940, p);
        return bmp;
    }

    /** cache/share/range.png に保存してそのファイルを返す。 */
    static File writePng(Context ctx, int low, int high) throws IOException {
        File dir = new File(ctx.getCacheDir(), "share");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("mkdir failed");
        File f = new File(dir, ShareImageProvider.FILE_NAME);
        Bitmap bmp = render(ctx, low, high);
        try (FileOutputStream out = new FileOutputStream(f)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        } finally {
            bmp.recycle();
        }
        return f;
    }
}
