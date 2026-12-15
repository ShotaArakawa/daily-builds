package com.shotaarakawa.stagesheet.ui;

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
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.stagesheet.core.ChordPro;
import com.shotaarakawa.stagesheet.core.Durations;
import com.shotaarakawa.stagesheet.core.Samples;
import com.shotaarakawa.stagesheet.core.TextDecode;
import com.shotaarakawa.stagesheet.data.Db;
import com.shotaarakawa.stagesheet.data.Settings;
import com.shotaarakawa.stagesheet.data.SongRow;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** 曲一覧(いまのセトリ順 / 全曲)。タップでステージ表示、長押しで編集・セトリ・共有・削除。 */
public final class MainActivity extends Activity {
    private static final int REQ_OPEN = 1;

    private Db db;
    private Settings settings;
    private LinearLayout list;
    private Button setlistTab, allTab;
    private TextView empty;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        db = Db.get(this);
        settings = new Settings(this);
        seedIfFirstRun();

        LinearLayout root = Ui.screen(this);
        LinearLayout head = Ui.horizontal(this);
        head.addView(Ui.bold(this, "ステージ譜", 24, Ui.TEXT), Ui.weight(1));
        Button gear = Ui.secondary(this, "設定");
        gear.setOnClickListener(v -> showSettings());
        head.addView(gear);
        root.addView(head);

        LinearLayout tabs = Ui.horizontal(this);
        tabs.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 6));
        setlistTab = Ui.secondary(this, "セトリ");
        setlistTab.setOnClickListener(v -> { settings.setShowAllSongs(false); render(); });
        allTab = Ui.secondary(this, "全曲");
        allTab.setOnClickListener(v -> { settings.setShowAllSongs(true); render(); });
        tabs.addView(setlistTab, Ui.margins(Ui.weight(1), this, 0, 0, 4, 0));
        tabs.addView(allTab, Ui.margins(Ui.weight(1), this, 4, 0, 0, 0));
        root.addView(tabs);

        ScrollView sv = new ScrollView(this);
        LinearLayout box = Ui.vertical(this);
        list = Ui.vertical(this);
        box.addView(list);
        empty = Ui.text(this, "", 15, Ui.MUTED);
        empty.setPadding(0, Ui.dp(this, 24), 0, 0);
        empty.setGravity(Gravity.CENTER_HORIZONTAL);
        box.addView(empty);
        sv.addView(box);
        root.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout actions = Ui.horizontal(this);
        actions.setPadding(0, Ui.dp(this, 8), 0, 0);
        Button add = Ui.primary(this, "＋ 曲を追加");
        add.setOnClickListener(v -> addSong());
        Button open = Ui.secondary(this, "ファイル");
        open.setOnClickListener(v -> openFiles());
        Button edit = Ui.secondary(this, "セトリ編集");
        edit.setOnClickListener(v -> startActivity(new Intent(this, SetlistActivity.class)));
        actions.addView(add, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1.4f), this, 0, 0, 4, 0));
        actions.addView(open, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1), this, 4, 0, 4, 0));
        actions.addView(edit, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1), this, 4, 0, 0, 0));
        root.addView(actions);

        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    /** 初回は見本の曲2つと「今日のセトリ」を入れておく(何を貼ればいいか一目でわかるように) */
    private void seedIfFirstRun() {
        if (settings.seeded()) return;
        settings.setSeeded();
        List<Long> ids = new ArrayList<>();
        for (String body : new String[]{Samples.CHORDPRO, Samples.PLAIN}) {
            SongRow r = Songs.fromText(body, "");
            ids.add(db.saveSong(r));
        }
        long sl = db.createSetlist("今日のセトリ");
        db.setSetlistSongs(sl, ids);
        settings.setCurrentSetlistId(sl);
    }

    private void render() {
        long slId = SetlistActivity.ensureCurrent(this, db, settings);
        boolean all = settings.showAllSongs();
        String slName = "セトリ";
        for (Db.SetlistInfo s : db.setlists()) if (s.id == slId) slName = s.name;
        setlistTab.setText(slName);
        allTab.setText("全曲(" + db.songCount() + ")");
        setlistTab.setBackground(Ui.rounded(this, all ? Ui.CARD : Ui.LINE, 10));
        allTab.setBackground(Ui.rounded(this, all ? Ui.LINE : Ui.CARD, 10));

        final List<SongRow> rows = all ? db.songs() : db.setlistSongs(slId);
        list.removeAllViews();
        final long[] ids = new long[rows.size()];
        for (int i = 0; i < rows.size(); i++) ids[i] = rows.get(i).id;
        for (int i = 0; i < rows.size(); i++) {
            final int idx = i;
            final SongRow r = rows.get(i);
            list.addView(songRow(all ? null : (i + 1) + ".", r, v -> openStage(ids, idx), v -> {
                songMenu(r, all, idx);
                return true;
            }));
        }
        if (rows.isEmpty()) {
            empty.setText(all ? "「＋ 曲を追加」で歌詞・コード譜を貼り付け" : "セトリに曲がありません。\n「セトリ編集」か「全曲」の長押しで追加");
        } else {
            empty.setText(all ? "タップでステージ表示/長押しでメニュー" : "合計 約 " + Durations.format(totalSec(rows)) + "/タップでステージ表示");
        }
    }

    static int totalSec(List<SongRow> rows) {
        int t = 0;
        for (SongRow r : rows) t += com.shotaarakawa.stagesheet.core.ScrollPlan.durationSec(ChordPro.parse(r.body));
        return t;
    }

    LinearLayout songRow(String number, SongRow r, android.view.View.OnClickListener click, android.view.View.OnLongClickListener longClick) {
        LinearLayout row = Ui.horizontal(this);
        row.setBackground(Ui.rounded(this, Ui.CARD, 10));
        int p = Ui.dp(this, 12);
        row.setPadding(p, p, p, p);
        if (number != null) {
            TextView n = Ui.bold(this, number, 18, Ui.ACCENT);
            n.setMinWidth(Ui.dp(this, 36));
            row.addView(n);
        }
        LinearLayout texts = Ui.vertical(this);
        TextView t = Ui.bold(this, r.title, 18, Ui.TEXT);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(t);
        String sub = Songs.subtitle(r);
        if (!sub.isEmpty()) texts.addView(Ui.text(this, sub, 13, Ui.MUTED));
        row.addView(texts, Ui.weight(1));
        row.setOnClickListener(click);
        row.setOnLongClickListener(longClick);
        row.setLayoutParams(Ui.margins(Ui.fill(this, 0), this, 0, 0, 0, 8));
        return row;
    }

    private void openStage(long[] ids, int index) {
        Intent i = new Intent(this, StageActivity.class);
        i.putExtra(StageActivity.EXTRA_IDS, ids);
        i.putExtra(StageActivity.EXTRA_INDEX, index);
        startActivity(i);
    }

    private void songMenu(SongRow r, boolean allMode, int index) {
        final long slId = settings.currentSetlistId();
        String[] items = {"編集", allMode ? "セトリの最後に追加" : "セトリから外す", "テキストで共有", "削除"};
        Ui.dialog(this).setTitle(r.title).setItems(items, (d, which) -> {
            switch (which) {
                case 0:
                    startActivity(new Intent(this, EditActivity.class).putExtra(EditActivity.EXTRA_ID, r.id));
                    break;
                case 1: {
                    List<Long> cur = new ArrayList<>();
                    for (SongRow s : db.setlistSongs(slId)) cur.add(s.id);
                    if (allMode) cur.add(r.id);
                    else if (index < cur.size()) cur.remove(index);
                    db.setSetlistSongs(slId, cur);
                    Toast.makeText(this, allMode ? "セトリに追加しました" : "セトリから外しました", Toast.LENGTH_SHORT).show();
                    render();
                    break;
                }
                case 2: {
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(Intent.EXTRA_SUBJECT, r.title);
                    send.putExtra(Intent.EXTRA_TEXT, r.body);
                    startActivity(Intent.createChooser(send, "共有"));
                    break;
                }
                default:
                    Ui.dialog(this).setTitle("「" + r.title + "」を削除しますか?")
                            .setMessage("セトリからも外れます。元に戻せません。")
                            .setPositiveButton("削除", (d2, w2) -> { db.deleteSong(r.id); render(); })
                            .setNegativeButton("やめる", null).show();
            }
        }).show();
    }

    private void addSong() {
        if (!Monetization.canAddSong(this, db.songCount())) {
            Monetization.showProDialog(this, "無料版で登録できるのは " + Monetization.FREE_SONG_LIMIT + " 曲までです。");
            return;
        }
        startActivity(new Intent(this, EditActivity.class));
    }

    private void showSettings() {
        LinearLayout box = Ui.dialogBox(this);
        CheckBox tap = new CheckBox(this);
        tap.setText("画面タップでめくる(下半分=次/上半分=前)");
        tap.setChecked(settings.tapToTurn());
        CheckBox vol = new CheckBox(this);
        vol.setText("音量ボタンでもめくる(下=次/上=前)");
        vol.setChecked(settings.volumeKeysTurnPages());
        box.addView(tap);
        box.addView(vol);
        TextView help = Ui.text(this, "Bluetooth ページめくりペダルは、キーボードとしてペアリングすればそのまま使えます"
                + "(PageDown/PageUp・矢印キー・スペースに対応。再生/一時停止キーで自動スクロール)。", 13, android.graphics.Color.DKGRAY);
        help.setPadding(0, Ui.dp(this, 8), 0, 0);
        box.addView(help);
        Ui.dialog(this).setTitle("設定").setView(box)
                .setPositiveButton("OK", (d, w) -> {
                    settings.setTapToTurn(tap.isChecked());
                    settings.setVolumeKeysTurnPages(vol.isChecked());
                })
                .setNegativeButton("キャンセル", null).show();
    }

    // ---- ファイルから読み込み(.txt / .cho / .chordpro、複数選択可) ----

    private void openFiles() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"text/*", "application/octet-stream"});
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, REQ_OPEN);
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req != REQ_OPEN || result != RESULT_OK || data == null) return;
        List<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) uris.add(data.getClipData().getItemAt(i).getUri());
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        int ok = 0, skipped = 0;
        for (Uri u : uris) {
            if (!Monetization.canAddSong(this, db.songCount())) { skipped++; continue; }
            try {
                String text = TextDecode.decode(readAll(u));
                if (text.trim().isEmpty() || text.length() > 200_000) { skipped++; continue; }
                db.saveSong(Songs.fromText(text, TextDecode.titleFromFileName(displayName(u))));
                ok++;
            } catch (IOException | SecurityException e) {
                skipped++;
            }
        }
        Toast.makeText(this, ok + " 曲を読み込みました" + (skipped > 0 ? "(" + skipped + " 件は読み込めませんでした)" : ""), Toast.LENGTH_LONG).show();
        settings.setShowAllSongs(true);
        render();
    }

    private byte[] readAll(Uri u) throws IOException {
        try (InputStream in = getContentResolver().openInputStream(u)) {
            if (in == null) throw new IOException("no stream");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > 1_000_000) throw new IOException("too large");
            }
            return out.toByteArray();
        }
    }

    private String displayName(Uri u) {
        try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (RuntimeException ignored) {
            // 名前が取れなくても本文の {title:} か1行目を使う
        }
        return "";
    }

    static List<Long> idsOf(List<SongRow> rows) {
        List<Long> out = new ArrayList<>();
        for (SongRow r : rows) out.add(r.id);
        return out;
    }
}
