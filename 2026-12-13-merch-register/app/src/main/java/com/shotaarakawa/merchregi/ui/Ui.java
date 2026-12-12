package com.shotaarakawa.merchregi.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 画面はコードで組み立てる(XML レイアウトを持たず、APK を小さく・変更しやすく)。暗い背景+大きな文字でライブハウスの暗い物販卓でも見やすく。 */
final class Ui {
    private Ui() {}

    static final int BG = Color.parseColor("#14161C");
    static final int CARD = Color.parseColor("#1F232D");
    static final int LINE = Color.parseColor("#2C3240");
    static final int TEXT = Color.parseColor("#F4F5F7");
    static final int MUTED = Color.parseColor("#9AA3B2");
    static final int ACCENT = Color.parseColor("#FFC24B");
    static final int ON_ACCENT = Color.parseColor("#1A1400");
    static final int DANGER = Color.parseColor("#FF6B6B");
    static final int OK = Color.parseColor("#59D99A");

    /** 商品ボタンの色(Item.color の 0〜5) */
    static final int[] ITEM_COLORS = {
            Color.parseColor("#3B5BDB"), Color.parseColor("#C2255C"), Color.parseColor("#2B8A3E"),
            Color.parseColor("#E67700"), Color.parseColor("#6741D9"), Color.parseColor("#0B7285"),
    };

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable rounded(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    static LinearLayout vertical(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout horizontal(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    static TextView bold(Context c, CharSequence s, float sp, int color) {
        TextView t = text(c, s, sp, color);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }

    static Button button(Context c, CharSequence s, int bg, int fg) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(fg);
        b.setTextSize(15);
        b.setBackground(rounded(c, bg, 10));
        b.setStateListAnimator(null);
        int p = dp(c, 8);
        b.setPadding(p, p, p, p);
        return b;
    }

    static Button primary(Context c, CharSequence s) {
        Button b = button(c, s, ACCENT, ON_ACCENT);
        b.setTextSize(18);
        b.setTypeface(null, android.graphics.Typeface.BOLD);
        return b;
    }

    static Button secondary(Context c, CharSequence s) { return button(c, s, CARD, TEXT); }

    static EditText input(Context c, CharSequence hint, boolean number) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        e.setTextSize(18);
        if (number) e.setInputType(InputType.TYPE_CLASS_NUMBER);
        return e;
    }

    /** ダイアログは明るいテーマ(暗い物販卓でも読みやすいよう、入力は白地に黒文字) */
    static android.app.AlertDialog.Builder dialog(Context c) {
        return new android.app.AlertDialog.Builder(c, android.R.style.Theme_Material_Light_Dialog_Alert);
    }

    static EditText dialogInput(Context c, CharSequence hint, boolean number) {
        EditText e = input(c, hint, number);
        e.setTextColor(Color.BLACK);
        e.setHintTextColor(Color.GRAY);
        return e;
    }

    /** ダイアログ内の余白付きの縦並び */
    static LinearLayout dialogBox(Context c) {
        LinearLayout box = vertical(c);
        box.setPadding(dp(c, 20), dp(c, 8), dp(c, 20), 0);
        return box;
    }

    static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, w);
    }

    static LinearLayout.LayoutParams fill(Context c, float heightDp) {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                heightDp <= 0 ? LinearLayout.LayoutParams.WRAP_CONTENT : dp(c, heightDp));
    }

    static LinearLayout.LayoutParams margins(LinearLayout.LayoutParams lp, Context c, float l, float t, float r, float b) {
        lp.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return lp;
    }

    /** 余白付きの画面の土台 */
    static LinearLayout screen(Context c) {
        LinearLayout root = vertical(c);
        root.setBackgroundColor(BG);
        int p = dp(c, 12);
        root.setPadding(p, p, p, p);
        return root;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        v.setLayoutParams(margins(fill(c, 1), c, 0, 6, 0, 6));
        return v;
    }
}
