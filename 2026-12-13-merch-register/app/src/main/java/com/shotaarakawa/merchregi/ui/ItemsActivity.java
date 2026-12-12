package com.shotaarakawa.merchregi.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.merchregi.core.Item;
import com.shotaarakawa.merchregi.core.Yen;
import com.shotaarakawa.merchregi.data.Db;

import java.util.List;

/** 商品の登録・編集・並べ替え・在庫の補充。 */
public final class ItemsActivity extends Activity {
    private Db db;
    private LinearLayout list;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        db = Db.get(this);
        LinearLayout root = Ui.screen(this);
        LinearLayout header = Ui.horizontal(this);
        header.addView(Ui.bold(this, "商品", 20, Ui.TEXT), Ui.weight(1));
        Button back = Ui.secondary(this, "レジへ");
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 88), Ui.dp(this, 44)));
        root.addView(header);
        root.addView(Ui.text(this, "在庫を空欄にすると数えません(受注・DLカードなど)。売れると自動で減り、取消すと戻ります。", 13, Ui.MUTED),
                Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 8));
        ScrollView scroll = new ScrollView(this);
        list = Ui.vertical(this);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        Button add = Ui.primary(this, "+ 商品を追加");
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
        List<Item> items = db.items();
        if (items.isEmpty()) list.addView(Ui.text(this, "例: Tシャツ ¥3,000 在庫20 / CD ¥1,500 在庫30 / 缶バッジ ¥300", 14, Ui.MUTED));
        for (Item it : items) {
            LinearLayout row = Ui.horizontal(this);
            row.setBackground(Ui.rounded(this, Ui.CARD, 10));
            row.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8));
            View swatch = new View(this);
            swatch.setBackground(Ui.rounded(this, Ui.ITEM_COLORS[it.color], 4));
            row.addView(swatch, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 10), Ui.dp(this, 36)), this, 0, 0, 10, 0));
            LinearLayout texts = Ui.vertical(this);
            texts.addView(Ui.bold(this, it.name, 16, Ui.TEXT));
            texts.addView(Ui.text(this, Yen.format(it.price) + "  ・  " + (it.tracksStock() ? "在庫 " + it.stock : "在庫を数えない"), 13,
                    it.tracksStock() && it.stock == 0 ? Ui.DANGER : Ui.MUTED));
            row.addView(texts, Ui.weight(1));
            row.addView(small("↑", v -> { db.moveItem(it.id, -1); render(); }));
            row.addView(small("↓", v -> { db.moveItem(it.id, +1); render(); }));
            row.addView(small("編集", v -> edit(it)));
            list.addView(row, Ui.margins(Ui.fill(this, 0), this, 0, 0, 0, 6));
        }
    }

    private Button small(String label, View.OnClickListener l) {
        Button b = Ui.button(this, label, Ui.LINE, Ui.TEXT);
        b.setTextSize(13);
        b.setOnClickListener(l);
        b.setLayoutParams(Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, label.length() > 1 ? 56 : 40), Ui.dp(this, 38)), this, 4, 0, 0, 0));
        return b;
    }

    private void edit(Item existing) {
        LinearLayout box = Ui.dialogBox(this);
        EditText name = Ui.dialogInput(this, "商品名(例: Tシャツ M)", false);
        EditText price = Ui.dialogInput(this, "価格(円)", true);
        EditText stock = Ui.dialogInput(this, "在庫数(空欄 = 数えない)", true);
        box.addView(name);
        box.addView(price);
        box.addView(stock);
        TextView colorLabel = Ui.text(this, "ボタンの色", 13, 0xFF555555);
        box.addView(colorLabel, Ui.margins(Ui.fill(this, 0), this, 4, 8, 0, 4));
        final int[] color = {existing != null ? existing.color : db.items().size() % Item.COLOR_COUNT};
        LinearLayout colors = Ui.horizontal(this);
        Button[] swatches = new Button[Item.COLOR_COUNT];
        for (int i = 0; i < Item.COLOR_COUNT; i++) {
            int idx = i;
            Button s = Ui.button(this, "", Ui.ITEM_COLORS[i], Ui.TEXT);
            s.setOnClickListener(v -> {
                color[0] = idx;
                for (int k = 0; k < swatches.length; k++) swatches[k].setText(k == idx ? "✓" : "");
            });
            swatches[i] = s;
            colors.addView(s, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f), this, 2, 0, 2, 0));
        }
        swatches[color[0]].setText("✓");
        box.addView(colors);
        if (existing != null) {
            name.setText(existing.name);
            price.setText(Long.toString(existing.price));
            if (existing.tracksStock()) stock.setText(Integer.toString(existing.stock));
        }
        AlertDialog.Builder b = Ui.dialog(this)
                .setTitle(existing == null ? "商品を追加" : "商品を編集")
                .setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    String n = name.getText().toString().trim();
                    long p = Yen.parse(price.getText().toString());
                    String st = stock.getText().toString().trim();
                    long s = st.isEmpty() ? Item.UNLIMITED : Yen.parse(st);
                    if (n.isEmpty() || p < 0 || (!st.isEmpty() && (s < 0 || s > 99999))) {
                        Toast.makeText(this, "商品名・価格・在庫を確認してください", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    db.saveItem(new Item(existing == null ? 0 : existing.id, n, p, (int) s, color[0]));
                    render();
                })
                .setNegativeButton("キャンセル", null);
        if (existing != null) {
            b.setNeutralButton("削除", (d, w) -> Ui.dialog(this)
                    .setTitle(existing.name + " を削除")
                    .setMessage("レジのボタンから消えます。これまでの売上の記録は残ります。")
                    .setPositiveButton("削除", (d2, w2) -> { db.archiveItem(existing.id); render(); })
                    .setNegativeButton("やめる", null)
                    .show());
        }
        b.show();
    }
}
