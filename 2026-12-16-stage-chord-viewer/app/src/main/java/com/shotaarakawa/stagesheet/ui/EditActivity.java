package com.shotaarakawa.stagesheet.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import com.shotaarakawa.stagesheet.data.Db;
import com.shotaarakawa.stagesheet.data.SongRow;

/**
 * 曲の追加・編集。ChordPro でも「コード行+歌詞行」のテキストでもそのまま貼れる。
 * 他のアプリの「共有」から届いたテキスト(ACTION_SEND)もここで受け取る。
 */
public final class EditActivity extends Activity {
    public static final String EXTRA_ID = "id";

    private Db db;
    private SongRow row;
    private EditText title, artist, body;
    private String original = "";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        db = Db.get(this);
        long id = getIntent().getLongExtra(EXTRA_ID, 0);
        row = id > 0 ? db.song(id) : null;
        boolean isNew = row == null;
        if (isNew) {
            if (!Monetization.canAddSong(this, db.songCount())) {
                Toast.makeText(this, "無料版で登録できるのは " + Monetization.FREE_SONG_LIMIT + " 曲までです", Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            row = new SongRow();
        }

        LinearLayout root = Ui.screen(this);
        LinearLayout head = Ui.horizontal(this);
        head.addView(Ui.bold(this, isNew ? "曲を追加" : "曲を編集", 20, Ui.TEXT), Ui.weight(1));
        Button help = Ui.secondary(this, "書き方");
        help.setOnClickListener(v -> showHelp());
        head.addView(help);
        root.addView(head);

        ScrollView sv = new ScrollView(this);
        LinearLayout form = Ui.vertical(this);
        title = Ui.input(this, "曲名(空なら {title:} か1行目)", false);
        artist = Ui.input(this, "アーティスト(任意)", false);
        body = Ui.input(this, "ここに歌詞・コード譜を貼り付け\n\n例)\n[G]窓をあけたら [D]朝の匂い\n\nまたは\nC       G\n夕焼けの帰り道", false);
        body.setSingleLine(false);
        body.setMinLines(14);
        body.setGravity(Gravity.TOP | Gravity.START);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextSize(15);
        body.setHorizontallyScrolling(false);
        body.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        form.addView(title);
        form.addView(artist);

        LinearLayout inserts = Ui.horizontal(this);
        inserts.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        addInsert(inserts, "[ ]", "[]", 1);
        addInsert(inserts, "【見出し】", "【サビ】\n", 0);
        addInsert(inserts, "{key}", "{key: }\n", 2);
        addInsert(inserts, "{tempo}", "{tempo: }\n", 2);
        addInsert(inserts, "{duration}", "{duration: 3:30}\n", 0);
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.addView(inserts);
        form.addView(hs);
        form.addView(body);
        sv.addView(form);
        root.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout actions = Ui.horizontal(this);
        actions.setPadding(0, Ui.dp(this, 8), 0, 0);
        Button cancel = Ui.secondary(this, "やめる");
        cancel.setOnClickListener(v -> onBackPressed());
        Button save = Ui.primary(this, "保存");
        save.setOnClickListener(v -> save(false));
        Button show = Ui.secondary(this, "保存して表示");
        show.setOnClickListener(v -> save(true));
        actions.addView(cancel, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1), this, 0, 0, 4, 0));
        actions.addView(show, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1.3f), this, 4, 0, 4, 0));
        actions.addView(save, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1), this, 4, 0, 0, 0));
        root.addView(actions);
        setContentView(root);

        if (!isNew) {
            title.setText(row.title);
            artist.setText(row.artist);
            body.setText(row.body);
        } else if (state == null && Intent.ACTION_SEND.equals(getIntent().getAction())) {
            CharSequence text = getIntent().getCharSequenceExtra(Intent.EXTRA_TEXT);
            String subject = getIntent().getStringExtra(Intent.EXTRA_SUBJECT);
            if (text != null) body.setText(text.toString());
            if (subject != null) title.setText(subject);
        }
        original = snapshot();
    }

    private void addInsert(LinearLayout parent, String label, final String text, final int cursorBack) {
        Button b = Ui.secondary(this, label);
        b.setTextSize(13);
        b.setOnClickListener(v -> {
            int start = Math.max(0, body.getSelectionStart());
            int end = Math.max(start, body.getSelectionEnd());
            body.getText().replace(start, end, text);
            body.setSelection(start + text.length() - cursorBack);
            body.requestFocus();
        });
        parent.addView(b, Ui.margins(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40)), this, 0, 0, 6, 0));
    }

    private String snapshot() {
        return title.getText() + "\u0000" + artist.getText() + "\u0000" + body.getText();
    }

    private void save(boolean thenShow) {
        String text = body.getText().toString();
        if (text.trim().isEmpty()) {
            Toast.makeText(this, "歌詞・コード譜を入力してください", Toast.LENGTH_SHORT).show();
            return;
        }
        SongRow parsed = Songs.fromText(text, title.getText().toString().trim());
        row.body = text;
        String typed = title.getText().toString().trim();
        row.title = typed.isEmpty() ? parsed.title : typed;
        String typedArtist = artist.getText().toString().trim();
        row.artist = typedArtist.isEmpty() ? parsed.artist : typedArtist;
        long id = db.saveSong(row);
        original = snapshot();
        if (thenShow) {
            Intent i = new Intent(this, StageActivity.class);
            i.putExtra(StageActivity.EXTRA_IDS, new long[]{id});
            startActivity(i);
        } else {
            Toast.makeText(this, "保存しました", Toast.LENGTH_SHORT).show();
        }
        if (Intent.ACTION_SEND.equals(getIntent().getAction()) && !thenShow) {
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        }
        finish();
    }

    @Override public void onBackPressed() {
        if (title == null || snapshot().equals(original)) { super.onBackPressed(); return; }
        Ui.dialog(this).setTitle("保存せずに戻りますか?")
                .setPositiveButton("戻る", (d, w) -> finish())
                .setNegativeButton("編集を続ける", null).show();
    }

    private void showHelp() {
        String msg = "■ ChordPro 形式\n"
                + "[C]歌詞 … コードを歌詞のその文字の直前に [ ] で書く\n"
                + "{title: 曲名} {artist: 名前}\n"
                + "{key: G} {tempo: 120} {duration: 3:45} {capo: 2}\n"
                + "{soc} … {eoc} サビ(左に線)\n"
                + "{c: コメント}  【Aメロ】 見出し\n\n"
                + "■ コード行+歌詞行\n"
                + "コードだけの行の下に歌詞の行を書けば、位置を合わせて自動で変換します"
                + "(全角1文字=半角2文字分として合わせます)。\n\n"
                + "■ 自動スクロールの速さ\n"
                + "{duration:} があればその長さで最後まで流れます。なければ {tempo:} と行数から見積もり、"
                + "どちらもなければ 3 分。ステージ画面の − / + で調整でき、曲ごとに覚えます。\n\n"
                + "■ キー\n"
                + "{key:} は書いたコード(カポをつけたときのフォーム)のキー。なければ最初のコードから推定します。";
        Ui.dialog(this).setTitle("書き方").setMessage(msg).setPositiveButton("閉じる", null).show();
    }
}
