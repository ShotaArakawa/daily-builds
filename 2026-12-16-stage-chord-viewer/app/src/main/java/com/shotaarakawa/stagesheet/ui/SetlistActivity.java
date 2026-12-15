package com.shotaarakawa.stagesheet.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.shotaarakawa.stagesheet.core.ChordPro;
import com.shotaarakawa.stagesheet.core.Durations;
import com.shotaarakawa.stagesheet.core.ScrollPlan;
import com.shotaarakawa.stagesheet.core.SetlistImport;
import com.shotaarakawa.stagesheet.data.Db;
import com.shotaarakawa.stagesheet.data.Settings;
import com.shotaarakawa.stagesheet.data.SongRow;

import java.util.ArrayList;
import java.util.List;

/** セトリの並べ替え・曲の追加・テキスト(Setori の共有文など)からの一括並べ・セトリの切り替え。 */
public final class SetlistActivity extends Activity {
    private Db db;
    private Settings settings;
    private long setlistId;
    private final List<SongRow> songs = new ArrayList<>();
    private LinearLayout list;
    private TextView nameView, totalView;

    /** いまのセトリの id。なければ「今日のセトリ」を作る */
    static long ensureCurrent(Context c, Db db, Settings settings) {
        long id = settings.currentSetlistId();
        List<Db.SetlistInfo> all = db.setlists();
        for (Db.SetlistInfo s : all) if (s.id == id) return id;
        id = all.isEmpty() ? db.createSetlist("今日のセトリ") : all.get(0).id;
        settings.setCurrentSetlistId(id);
        return id;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        db = Db.get(this);
        settings = new Settings(this);

        LinearLayout root = Ui.screen(this);
        LinearLayout head = Ui.horizontal(this);
        nameView = Ui.bold(this, "", 22, Ui.TEXT);
        nameView.setOnClickListener(v -> rename());
        head.addView(nameView, Ui.weight(1));
        Button switchList = Ui.secondary(this, "切り替え");
        switchList.setOnClickListener(v -> chooseSetlist());
        head.addView(switchList);
        root.addView(head);
        totalView = Ui.text(this, "", 14, Ui.MUTED);
        totalView.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 8));
        root.addView(totalView);

        ScrollView sv = new ScrollView(this);
        list = Ui.vertical(this);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout a1 = Ui.horizontal(this);
        a1.setPadding(0, Ui.dp(this, 8), 0, 0);
        Button add = Ui.primary(this, "＋ 曲を選ぶ");
        add.setOnClickListener(v -> pickSongs());
        Button paste = Ui.secondary(this, "テキストから並べる");
        paste.setOnClickListener(v -> importText());
        a1.addView(add, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1), this, 0, 0, 4, 0));
        a1.addView(paste, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1), this, 4, 0, 0, 0));
        root.addView(a1);
        LinearLayout a2 = Ui.horizontal(this);
        a2.setPadding(0, Ui.dp(this, 8), 0, 0);
        Button share = Ui.secondary(this, "共有");
        share.setOnClickListener(v -> share());
        Button clear = Ui.secondary(this, "空にする");
        clear.setOnClickListener(v -> Ui.dialog(this).setTitle("セトリを空にしますか?")
                .setMessage("曲そのものは消えません。")
                .setPositiveButton("空にする", (d, w) -> { songs.clear(); persist(); })
                .setNegativeButton("やめる", null).show());
        a2.addView(share, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1), this, 0, 0, 4, 0));
        a2.addView(clear, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1), this, 4, 0, 0, 0));
        root.addView(a2);
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        setlistId = ensureCurrent(this, db, settings);
        songs.clear();
        songs.addAll(db.setlistSongs(setlistId));
        render();
    }

    private String currentName() {
        for (Db.SetlistInfo s : db.setlists()) if (s.id == setlistId) return s.name;
        return "セトリ";
    }

    private void render() {
        nameView.setText(currentName() + " ✎");
        int total = 0;
        for (SongRow r : songs) total += ScrollPlan.durationSec(ChordPro.parse(r.body));
        totalView.setText(songs.size() + " 曲・合計 約 " + (songs.isEmpty() ? "0:00" : Durations.format(total))
                + "(長さ未入力の曲は 3 分で計算)");
        list.removeAllViews();
        for (int i = 0; i < songs.size(); i++) {
            final int idx = i;
            SongRow r = songs.get(i);
            LinearLayout row = Ui.horizontal(this);
            row.setBackground(Ui.rounded(this, Ui.CARD, 10));
            int p = Ui.dp(this, 8);
            row.setPadding(Ui.dp(this, 12), p, p, p);
            TextView n = Ui.bold(this, (i + 1) + ".", 17, Ui.ACCENT);
            n.setMinWidth(Ui.dp(this, 34));
            row.addView(n);
            TextView t = Ui.bold(this, r.title, 17, Ui.TEXT);
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(t, Ui.weight(1));
            row.addView(iconButton("↑", () -> move(idx, -1)));
            row.addView(iconButton("↓", () -> move(idx, 1)));
            row.addView(iconButton("✕", () -> { songs.remove(idx); persist(); }));
            row.setLayoutParams(Ui.margins(Ui.fill(this, 0), this, 0, 0, 0, 6));
            list.addView(row);
        }
        if (songs.isEmpty()) {
            TextView e = Ui.text(this, "「＋ 曲を選ぶ」で追加するか、\nSetori などのセトリ文を「テキストから並べる」に貼り付け", 15, Ui.MUTED);
            e.setGravity(Gravity.CENTER_HORIZONTAL);
            e.setPadding(0, Ui.dp(this, 24), 0, 0);
            list.addView(e);
        }
    }

    private Button iconButton(String label, Runnable r) {
        Button b = Ui.secondary(this, label);
        b.setBackground(Ui.rounded(this, Ui.LINE, 8));
        b.setMinWidth(0);
        b.setMinimumWidth(Ui.dp(this, 42));
        b.setOnClickListener(v -> r.run());
        b.setLayoutParams(Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 40)), this, 4, 0, 0, 0));
        return b;
    }

    private void move(int i, int dir) {
        int j = i + dir;
        if (j < 0 || j >= songs.size()) return;
        SongRow tmp = songs.get(i);
        songs.set(i, songs.get(j));
        songs.set(j, tmp);
        persist();
    }

    private void persist() {
        db.setSetlistSongs(setlistId, MainActivity.idsOf(songs));
        render();
    }

    private void pickSongs() {
        final List<SongRow> all = db.songs();
        if (all.isEmpty()) {
            Ui.dialog(this).setMessage("まだ曲がありません。一覧の「＋ 曲を追加」から登録してください。").setPositiveButton("OK", null).show();
            return;
        }
        String[] names = new String[all.size()];
        final boolean[] checked = new boolean[all.size()];
        for (int i = 0; i < all.size(); i++) names[i] = all.get(i).title;
        Ui.dialog(this).setTitle("セトリの最後に追加")
                .setMultiChoiceItems(names, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("追加", (d, w) -> {
                    for (int i = 0; i < all.size(); i++) if (checked[i]) songs.add(all.get(i));
                    persist();
                })
                .setNegativeButton("キャンセル", null).show();
    }

    /** 「1. 曲名」「M1 曲名」「0:45 1. 曲名」などのテキストから登録済みの曲を探して並べる */
    private void importText() {
        LinearLayout box = Ui.dialogBox(this);
        final EditText in = Ui.dialogInput(this, "1. 朝の歌\n2. ブルー\n3. 夜明け", false);
        in.setSingleLine(false);
        in.setMinLines(6);
        in.setGravity(Gravity.TOP | Gravity.START);
        box.addView(in);
        TextView note = Ui.text(this, "Setori の共有テキスト・YouTube のチャプター・メモ帳の曲名リストに対応。いまのセトリは置き換わります。", 13, android.graphics.Color.DKGRAY);
        box.addView(note);
        Ui.dialog(this).setTitle("テキストから並べる").setView(box)
                .setPositiveButton("並べる", (d, w) -> applyImport(in.getText().toString()))
                .setNegativeButton("キャンセル", null).show();
    }

    private void applyImport(String text) {
        List<SongRow> all = db.songs();
        List<SetlistImport.Entry> entries = new ArrayList<>();
        for (SongRow r : all) entries.add(new SetlistImport.Entry(r.id, r.title));
        SetlistImport.Result res = SetlistImport.match(SetlistImport.titles(text), entries);
        if (res.ids.isEmpty()) {
            Ui.dialog(this).setTitle("登録済みの曲が見つかりませんでした")
                    .setMessage(res.missing.isEmpty() ? "曲名が読み取れませんでした。" : "見つからない曲:\n・" + String.join("\n・", res.missing))
                    .setPositiveButton("OK", null).show();
            return;
        }
        db.setSetlistSongs(setlistId, res.ids);
        load();
        String msg = res.ids.size() + " 曲を並べました。";
        if (!res.missing.isEmpty()) msg += "\n\n見つからない曲(先に登録してください):\n・" + String.join("\n・", res.missing);
        Ui.dialog(this).setTitle("セトリを並べました").setMessage(msg).setPositiveButton("OK", null).show();
    }

    private void rename() {
        LinearLayout box = Ui.dialogBox(this);
        final EditText in = Ui.dialogInput(this, "セトリの名前", false);
        in.setText(currentName());
        box.addView(in);
        Ui.dialog(this).setTitle("名前を変える").setView(box)
                .setPositiveButton("OK", (d, w) -> {
                    String n = in.getText().toString().trim();
                    if (!n.isEmpty()) db.renameSetlist(setlistId, n);
                    render();
                })
                .setNegativeButton("キャンセル", null).show();
    }

    private void chooseSetlist() {
        final List<Db.SetlistInfo> all = db.setlists();
        List<String> labels = new ArrayList<>();
        for (Db.SetlistInfo s : all) labels.add((s.id == setlistId ? "● " : "") + s.name + "(" + s.count + " 曲)");
        labels.add("＋ 新しいセトリ");
        if (all.size() > 1) labels.add("このセトリを削除");
        Ui.dialog(this).setTitle("セトリ").setItems(labels.toArray(new String[0]), (d, which) -> {
            if (which < all.size()) {
                settings.setCurrentSetlistId(all.get(which).id);
                load();
            } else if (which == all.size()) {
                if (!Monetization.canAddSetlist(this, all.size())) {
                    Monetization.showProDialog(this, "無料版のセトリは " + Monetization.FREE_SETLIST_LIMIT + " つまでです。");
                    return;
                }
                long id = db.createSetlist("セトリ " + (all.size() + 1));
                settings.setCurrentSetlistId(id);
                load();
                rename();
            } else {
                Ui.dialog(this).setTitle("「" + currentName() + "」を削除しますか?").setMessage("曲そのものは消えません。")
                        .setPositiveButton("削除", (d2, w2) -> {
                            db.deleteSetlist(setlistId);
                            settings.setCurrentSetlistId(0);
                            load();
                        })
                        .setNegativeButton("やめる", null).show();
            }
        }).show();
    }

    private void share() {
        StringBuilder b = new StringBuilder(currentName()).append('\n');
        for (int i = 0; i < songs.size(); i++) b.append(i + 1).append(". ").append(songs.get(i).title).append('\n');
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, b.toString().trim());
        startActivity(Intent.createChooser(send, "セトリを共有"));
    }
}
