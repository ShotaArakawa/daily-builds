package com.shotaarakawa.mimicopi.ui;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.mimicopi.core.Recents;
import com.shotaarakawa.mimicopi.core.Seek;
import com.shotaarakawa.mimicopi.core.TimeFormat;
import com.shotaarakawa.mimicopi.data.Settings;
import com.shotaarakawa.mimicopi.data.Store;

/** 曲一覧(最近開いた曲)と「曲を開く」。音源は端末のファイルをそのまま参照し、コピーしない。 */
public final class MainActivity extends Activity {
    private static final int REQ_OPEN = 1;

    private Store store;
    private LinearLayout list;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);

        LinearLayout root = Ui.screen(this);
        LinearLayout head = Ui.horizontal(this);
        LinearLayout titles = Ui.vertical(this);
        titles.addView(Ui.bold(this, "ミミコピ", 26, Ui.TEXT));
        titles.addView(Ui.text(this, "耳コピ・練習用プレイヤー", 13, Ui.MUTED));
        head.addView(titles, Ui.weight(1));
        Button settings = Ui.secondary(this, "設定");
        settings.setOnClickListener(v -> showSettings());
        head.addView(settings, new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 44)));
        root.addView(head);

        Button open = Ui.primary(this, "♪ 曲を開く");
        open.setOnClickListener(v -> pickFile());
        root.addView(open, Ui.margins(Ui.fill(this, 64), this, 0, 16, 0, 8));

        root.addView(Ui.bold(this, "最近の曲", 15, Ui.MUTED), Ui.margins(Ui.fill(this, 0), this, 0, 12, 0, 6));
        ScrollView scroll = new ScrollView(this);
        list = Ui.vertical(this);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        list.removeAllViews();
        Recents r = store.recents();
        if (r.size() == 0) {
            TextView empty = Ui.text(this,
                    "端末の音源(mp3 / m4a / wav / flac / ogg、動画の音声も)を開くと、\n"
                            + "・音程そのままで速度を 25〜150% に\n"
                            + "・キーを ±12 半音\n"
                            + "・A-B ループ、「だんだん速く」練習\n"
                            + "・「サビ」「ソロ」など区間ブックマーク\n"
                            + "で練習できます。曲ごとの設定は自動で保存されます。", 15, Ui.MUTED);
            empty.setLineSpacing(0, 1.3f);
            list.addView(empty);
            return;
        }
        for (Recents.Item it : r.items()) {
            Button row = Ui.secondary(this, it.title + (it.durationMs > 0 ? "\n" + TimeFormat.minSec(it.durationMs) : ""));
            row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
            row.setOnClickListener(v -> openPlayer(Uri.parse(it.uri), it.title));
            row.setOnLongClickListener(v -> {
                Ui.dialog(this).setTitle(it.title)
                        .setMessage("一覧から外しますか?(音源ファイルは消えません。速度・ループ・ブックマークの設定は消えます)")
                        .setPositiveButton("外す", (d, w) -> {
                            store.forget(it.uri);
                            try {
                                getContentResolver().releasePersistableUriPermission(Uri.parse(it.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            } catch (SecurityException ignored) {
                                // 許可がもともとない
                            }
                            refresh();
                        })
                        .setNegativeButton("キャンセル", null).show();
                return true;
            });
            list.addView(row, Ui.margins(Ui.fill(this, 0), this, 0, 4, 0, 4));
        }
    }

    /** フレームワークの Activity だけで作っている(AndroidX なし)ので startActivityForResult を使う */
    @SuppressWarnings("deprecation")
    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/*", "video/mp4", "video/quicktime", "video/webm", "application/ogg"});
        try {
            startActivityForResult(i, REQ_OPEN);
        } catch (android.content.ActivityNotFoundException e) {
            Toast.makeText(this, "ファイルを選ぶ画面を開けませんでした", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_OPEN || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            // 次回も同じファイルを開けるように読み取り許可を保持
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // 保持できないプロバイダもある(その場合は今回だけ開ける)
        }
        openPlayer(uri, Recents.titleFromFileName(displayName(uri)));
    }

    private void openPlayer(Uri uri, String title) {
        Intent i = new Intent(this, PlayerActivity.class);
        i.setData(uri);
        i.putExtra(PlayerActivity.EXTRA_TITLE, title);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(i);
    }

    private String displayName(Uri u) {
        try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (RuntimeException ignored) {
            // 名前なしでも開ける
        }
        return u.getLastPathSegment();
    }

    private void showSettings() {
        Settings s = new Settings(this);
        LinearLayout box = Ui.dialogBox(this);

        box.addView(Ui.text(this, "「◀」ボタンで戻す秒数", 14, android.graphics.Color.DKGRAY));
        RadioGroup back = new RadioGroup(this);
        back.setOrientation(RadioGroup.HORIZONTAL);
        for (int sec : Seek.BACK_CHOICES_SEC) {
            RadioButton rb = new RadioButton(this);
            rb.setText(sec + "秒");
            rb.setId(1000 + sec);
            back.addView(rb);
        }
        back.check(1000 + s.backSeconds());
        box.addView(back);

        CheckBox scale = new CheckBox(this);
        scale.setText("遅くしているときは戻す量も短くする");
        scale.setChecked(s.scaleBackWithSpeed());
        box.addView(scale);

        box.addView(Ui.text(this, "ループで頭に戻るときの休み(楽器を構え直す時間)", 14, android.graphics.Color.DKGRAY));
        RadioGroup gap = new RadioGroup(this);
        gap.setOrientation(RadioGroup.HORIZONTAL);
        int[] gaps = {0, 1000, 2000};
        String[] gapLabels = {"なし", "1秒", "2秒"};
        for (int i = 0; i < gaps.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setText(gapLabels[i]);
            rb.setId(2000 + i);
            gap.addView(rb);
            if (gaps[i] == s.loopGapMs()) gap.check(2000 + i);
        }
        box.addView(gap);

        TextView about = Ui.text(this, "\nミミコピは通信しません。音源ファイルは端末の中で再生するだけで、どこにも送られません。"
                + "\n姉妹サービス(Web): KeyTempo(BPM・キー判定)/ Tunetto(チューナー)", 12, android.graphics.Color.GRAY);
        box.addView(about);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        Ui.dialog(this).setTitle("設定").setView(sv)
                .setPositiveButton("保存", (d, w) -> {
                    int sel = back.getCheckedRadioButtonId();
                    if (sel >= 1000 && sel < 2000) s.setBackSeconds(sel - 1000);
                    s.setScaleBackWithSpeed(scale.isChecked());
                    int g = gap.getCheckedRadioButtonId();
                    if (g >= 2000 && g < 2000 + gaps.length) s.setLoopGapMs(gaps[g - 2000]);
                })
                .setNegativeButton("キャンセル", null).show();
    }
}
