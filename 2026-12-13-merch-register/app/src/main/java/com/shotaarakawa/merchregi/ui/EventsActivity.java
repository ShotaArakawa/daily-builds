package com.shotaarakawa.merchregi.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.shotaarakawa.merchregi.core.EventInfo;
import com.shotaarakawa.merchregi.core.Yen;
import com.shotaarakawa.merchregi.data.Db;
import com.shotaarakawa.merchregi.data.Settings;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** イベント(ライブ・即売会)ごとに売上を分ける。タップで「いま物販中」のイベントを切り替え。 */
public final class EventsActivity extends Activity {
    private Db db;
    private Settings settings;
    private LinearLayout list;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        db = Db.get(this);
        settings = new Settings(this);
        LinearLayout root = Ui.screen(this);
        LinearLayout header = Ui.horizontal(this);
        header.addView(Ui.bold(this, "イベント", 20, Ui.TEXT), Ui.weight(1));
        Button back = Ui.secondary(this, "レジへ");
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 88), Ui.dp(this, 44)));
        root.addView(header);
        root.addView(Ui.text(this, "タップで物販するイベントを切り替え、長押しで名前・日付を変更。商品と在庫は全イベント共通です。", 13, Ui.MUTED),
                Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 8));
        ScrollView scroll = new ScrollView(this);
        list = Ui.vertical(this);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        Button all = Ui.secondary(this, "全イベントの合計" + (Monetization.isPro(this) ? "" : "(Pro)"));
        all.setOnClickListener(v -> {
            if (!Monetization.isPro(this)) {
                Ui.dialog(this).setTitle("Pro 機能").setMessage("全イベントをまとめた集計・CSV は Pro(買い切り)で使えます。").setPositiveButton("OK", null).show();
                return;
            }
            Intent i = new Intent(this, SummaryActivity.class);
            i.putExtra(SummaryActivity.EXTRA_EVENT, SummaryActivity.ALL_EVENTS);
            startActivity(i);
        });
        root.addView(all, Ui.margins(Ui.fill(this, 48), this, 0, 8, 0, 0));
        Button add = Ui.primary(this, "+ 新しいイベント");
        add.setOnClickListener(v -> edit(null));
        root.addView(add, Ui.margins(Ui.fill(this, 56), this, 0, 8, 0, 0));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        list.removeAllViews();
        long current = settings.currentEventId();
        for (EventInfo e : db.events()) {
            LinearLayout row = Ui.horizontal(this);
            boolean on = e.id == current;
            row.setBackground(Ui.rounded(this, on ? Ui.LINE : Ui.CARD, 10));
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
            LinearLayout texts = Ui.vertical(this);
            texts.addView(Ui.bold(this, e.name, 16, Ui.TEXT));
            texts.addView(Ui.text(this, e.date + (on ? "  ・ 物販中" : ""), 13, on ? Ui.ACCENT : Ui.MUTED));
            row.addView(texts, Ui.weight(1));
            row.addView(Ui.bold(this, Yen.format(db.eventTotal(e.id)), 16, Ui.TEXT));
            row.setOnClickListener(v -> { settings.setCurrentEventId(e.id); finish(); });
            row.setOnLongClickListener(v -> { edit(e); return true; });
            list.addView(row, Ui.margins(Ui.fill(this, 0), this, 0, 0, 0, 6));
        }
    }

    private void edit(EventInfo existing) {
        LinearLayout box = Ui.dialogBox(this);
        EditText name = Ui.dialogInput(this, "イベント名(例: 下北沢ワンマン)", false);
        EditText date = Ui.dialogInput(this, "日付 2026-12-13", false);
        box.addView(name);
        box.addView(date);
        TextView hint = Ui.text(this, "", 12, 0xFF777777);
        box.addView(hint);
        if (existing != null) {
            name.setText(existing.name);
            date.setText(existing.date);
        } else {
            date.setText(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()));
            hint.setText("作ると、このイベントで物販を始めます。");
        }
        Ui.dialog(this)
                .setTitle(existing == null ? "新しいイベント" : "イベントを編集")
                .setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    long id = db.saveEvent(new EventInfo(existing == null ? 0 : existing.id,
                            name.getText().toString(), date.getText().toString().trim()));
                    if (existing == null) {
                        settings.setCurrentEventId(id);
                        finish();
                    } else {
                        render();
                    }
                })
                .setNegativeButton("キャンセル", null)
                .show();
    }
}
