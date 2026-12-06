package com.shotaarakawa.eardrill.ui;

import android.content.Context;

import com.shotaarakawa.eardrill.R;
import com.shotaarakawa.eardrill.core.Course;

/** コース名・説明のリソース対応と言語判定。 */
final class Texts {
    private Texts() {}

    static boolean japanese(Context c) {
        return "ja".equals(c.getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    static String title(Context c, Course course) {
        return c.getString(titleRes(course));
    }

    static String description(Context c, Course course) {
        switch (course) {
            case INTERVAL_INTRO: return c.getString(R.string.course_int_intro_desc);
            case INTERVAL_ALL: return c.getString(R.string.course_int_all_desc);
            case INTERVAL_HARMONIC: return c.getString(R.string.course_int_harm_desc);
            case CHORD_MAJ_MIN: return c.getString(R.string.course_chord_mm_desc);
            case CHORD_TRIADS: return c.getString(R.string.course_chord_tri_desc);
            default: return c.getString(R.string.course_chord_7th_desc);
        }
    }

    private static int titleRes(Course course) {
        switch (course) {
            case INTERVAL_INTRO: return R.string.course_int_intro;
            case INTERVAL_ALL: return R.string.course_int_all;
            case INTERVAL_HARMONIC: return R.string.course_int_harm;
            case CHORD_MAJ_MIN: return R.string.course_chord_mm;
            case CHORD_TRIADS: return R.string.course_chord_tri;
            default: return R.string.course_chord_7th;
        }
    }

    static String percent(double ratio) {
        return ratio < 0 ? "–" : Math.round(ratio * 100) + "%";
    }
}
