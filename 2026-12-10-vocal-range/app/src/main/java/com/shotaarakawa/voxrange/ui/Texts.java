package com.shotaarakawa.voxrange.ui;

import android.content.Context;

import com.shotaarakawa.voxrange.R;
import com.shotaarakawa.voxrange.core.KeySuggester;
import com.shotaarakawa.voxrange.core.Notes;
import com.shotaarakawa.voxrange.core.VoiceGuide;

/** core の値を画面の文字列にする。 */
final class Texts {
    private Texts() {}

    static String voiceType(Context ctx, VoiceGuide.Type t) {
        switch (t) {
            case BASS: return ctx.getString(R.string.vt_bass);
            case BARITONE: return ctx.getString(R.string.vt_baritone);
            case TENOR: return ctx.getString(R.string.vt_tenor);
            case ALTO: return ctx.getString(R.string.vt_alto);
            case MEZZO_SOPRANO: return ctx.getString(R.string.vt_mezzo);
            default: return ctx.getString(R.string.vt_soprano);
        }
    }

    static String range(Context ctx, int low, int high) {
        int[] s = Notes.span(low, high);
        return ctx.getString(R.string.range_format, Notes.label(low), Notes.label(high), s[0], s[1]);
    }

    static String key(Context ctx, int shift) {
        return shift == 0 ? ctx.getString(R.string.key_original) : ctx.getString(R.string.key_format, shift);
    }

    /** 提案 1 行: 「キー -3」「1オクターブ下で キー +2」。 */
    static String suggestion(Context ctx, KeySuggester.Option o) {
        String k = key(ctx, o.keyShift);
        if (o.octave < 0) return ctx.getString(R.string.octave_down_format, k);
        if (o.octave > 0) return ctx.getString(R.string.octave_up_format, k);
        return k;
    }

    static String fit(Context ctx, KeySuggester.Fit f) {
        switch (f) {
            case COMFORTABLE: return ctx.getString(R.string.fit_ok);
            case TIGHT: return ctx.getString(R.string.fit_tight);
            default: return ctx.getString(R.string.fit_out);
        }
    }

    static int fitColor(Context ctx, KeySuggester.Fit f) {
        switch (f) {
            case COMFORTABLE: return ctx.getColor(R.color.good);
            case TIGHT: return ctx.getColor(R.color.pro);
            default: return ctx.getColor(R.color.bad);
        }
    }
}
