package com.shotaarakawa.merchregi.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.merchregi.core.Cart;
import com.shotaarakawa.merchregi.core.Change;
import com.shotaarakawa.merchregi.core.EventInfo;
import com.shotaarakawa.merchregi.core.Item;
import com.shotaarakawa.merchregi.core.Sale;
import com.shotaarakawa.merchregi.core.Yen;
import com.shotaarakawa.merchregi.data.Db;
import com.shotaarakawa.merchregi.data.Settings;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** レジ画面: 商品ボタンをタップ → 合計 → 受取額 → おつり → 確定。 */
public final class MainActivity extends Activity {
    private static final int COLUMNS = 3;

    private Db db;
    private Settings settings;
    private final Cart cart = new Cart();
    private List<Item> items;
    private EventInfo event;
    private Sale.Method method = Sale.Method.CASH;
    private Sale lastSale;

    private TextView eventLabel;
    private LinearLayout grid;
    private LinearLayout cartList;
    private TextView totalText;
    private TextView discountText;
    private Button cashButton;
    private Button cashlessButton;
    private Button checkoutButton;
    private LinearLayout lastBar;
    private TextView lastText;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        db = Db.get(this);
        settings = new Settings(this);
        // 物販中に画面が消えないように
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(build());
    }

    @Override protected void onResume() {
        super.onResume();
        event = ensureEvent();
        eventLabel.setText(event.label() + "  ▾");
        reload();
    }

    /** 最初の起動やイベント未選択のときは「今日の物販」を作って選ぶ。 */
    private EventInfo ensureEvent() {
        EventInfo e = db.event(settings.currentEventId());
        if (e != null) return e;
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        long id = db.saveEvent(new EventInfo(0, "今日の物販", today));
        settings.setCurrentEventId(id);
        return db.event(id);
    }

    private void reload() {
        items = db.items();
        cart.refresh(items);
        renderGrid();
        renderCart();
    }

    // ---------- 画面の組み立て ----------

    private View build() {
        LinearLayout root = Ui.screen(this);

        LinearLayout header = Ui.horizontal(this);
        eventLabel = Ui.bold(this, "", 16, Ui.TEXT);
        eventLabel.setOnClickListener(v -> startActivity(new Intent(this, EventsActivity.class)));
        eventLabel.setSingleLine(true);
        header.addView(eventLabel, Ui.weight(1));
        Button itemsBtn = Ui.secondary(this, "商品");
        itemsBtn.setOnClickListener(v -> startActivity(new Intent(this, ItemsActivity.class)));
        header.addView(itemsBtn, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 44)), this, 6, 0, 0, 0));
        Button salesBtn = Ui.secondary(this, "売上");
        salesBtn.setOnClickListener(v -> openSummary());
        header.addView(salesBtn, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 44)), this, 6, 0, 0, 0));
        root.addView(header, Ui.fill(this, 0));

        ScrollView gridScroll = new ScrollView(this);
        grid = Ui.vertical(this);
        gridScroll.addView(grid);
        root.addView(gridScroll, Ui.margins(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f), this, 0, 10, 0, 6));

        // 直前の会計(取り消し用)
        lastBar = Ui.horizontal(this);
        lastBar.setBackground(Ui.rounded(this, Ui.CARD, 8));
        lastBar.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        lastText = Ui.text(this, "", 13, Ui.OK);
        lastBar.addView(lastText, Ui.weight(1));
        Button undo = Ui.button(this, "取り消す", Ui.LINE, Ui.TEXT);
        undo.setTextSize(13);
        undo.setOnClickListener(v -> confirmVoidLast());
        lastBar.addView(undo, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 36)));
        lastBar.setVisibility(View.GONE);
        root.addView(lastBar, Ui.margins(Ui.fill(this, 0), this, 0, 0, 0, 6));

        ScrollView cartScroll = new ScrollView(this);
        cartList = Ui.vertical(this);
        cartScroll.addView(cartList);
        cartScroll.setBackground(Ui.rounded(this, Ui.CARD, 10));
        cartScroll.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        root.addView(cartScroll, Ui.fill(this, 120));

        LinearLayout totalRow = Ui.horizontal(this);
        LinearLayout totals = Ui.vertical(this);
        totalText = Ui.bold(this, "", 30, Ui.TEXT);
        discountText = Ui.text(this, "", 13, Ui.MUTED);
        totals.addView(totalText);
        totals.addView(discountText);
        totalRow.addView(totals, Ui.weight(1));
        Button discount = Ui.secondary(this, "値引き");
        discount.setOnClickListener(v -> askDiscount());
        totalRow.addView(discount, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 44)), this, 6, 0, 0, 0));
        Button clear = Ui.secondary(this, "クリア");
        clear.setOnClickListener(v -> { cart.clear(); renderGrid(); renderCart(); });
        totalRow.addView(clear, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 44)), this, 6, 0, 0, 0));
        root.addView(totalRow, Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 6));

        LinearLayout methodRow = Ui.horizontal(this);
        cashButton = Ui.secondary(this, "現金");
        cashButton.setOnClickListener(v -> { method = Sale.Method.CASH; renderMethod(); });
        cashlessButton = Ui.secondary(this, "キャッシュレス");
        cashlessButton.setOnClickListener(v -> { method = Sale.Method.CASHLESS; renderMethod(); });
        methodRow.addView(cashButton, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f), this, 0, 0, 3, 0));
        methodRow.addView(cashlessButton, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f), this, 3, 0, 0, 0));
        root.addView(methodRow, Ui.fill(this, 0));

        checkoutButton = Ui.primary(this, "会計する");
        checkoutButton.setOnClickListener(v -> checkout());
        root.addView(checkoutButton, Ui.margins(Ui.fill(this, 60), this, 0, 8, 0, 0));
        renderMethod();
        return root;
    }

    private void renderGrid() {
        grid.removeAllViews();
        if (items.isEmpty()) {
            TextView empty = Ui.text(this, "まずは物販の商品を登録しましょう\n(Tシャツ・CD・缶バッジ など)", 15, Ui.MUTED);
            empty.setGravity(Gravity.CENTER);
            grid.addView(empty, Ui.margins(Ui.fill(this, 0), this, 0, 40, 0, 12));
            Button add = Ui.primary(this, "商品を登録する");
            add.setOnClickListener(v -> startActivity(new Intent(this, ItemsActivity.class)));
            grid.addView(add, Ui.fill(this, 56));
            return;
        }
        int low = settings.lowStockThreshold();
        LinearLayout row = null;
        for (int i = 0; i < items.size(); i++) {
            if (i % COLUMNS == 0) {
                row = Ui.horizontal(this);
                grid.addView(row, Ui.margins(Ui.fill(this, 0), this, 0, 0, 0, 6));
            }
            row.addView(itemButton(items.get(i), low), Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 92), 1f), this, 3, 0, 3, 0));
        }
        // 最後の行の空きを埋めて幅を揃える
        int rest = (COLUMNS - items.size() % COLUMNS) % COLUMNS;
        for (int i = 0; i < rest; i++) row.addView(new View(this), Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 92), 1f), this, 3, 0, 3, 0));
    }

    private View itemButton(Item it, int lowThreshold) {
        int inCart = cart.qtyOf(it.id);
        boolean soldOut = it.tracksStock() && it.stock - inCart <= 0;
        StringBuilder label = new StringBuilder(it.name).append('\n').append(Yen.format(it.price));
        if (it.tracksStock()) {
            int left = it.stock - inCart;
            label.append('\n').append(left <= 0 ? "完売" : "残" + left);
        }
        Button b = Ui.button(this, label, Ui.ITEM_COLORS[it.color], Ui.TEXT);
        b.setTextSize(14);
        if (inCart > 0) b.setText(label.append("  ×").append(inCart));
        if (soldOut) b.setAlpha(0.45f);
        if (it.tracksStock() && !soldOut && it.stock - inCart <= lowThreshold) b.setTextColor(Ui.ACCENT);
        b.setOnClickListener(v -> {
            if (cart.add(it) == Cart.AddResult.OUT_OF_STOCK) toast(it.name + " は在庫がありません");
            hideLast();
            renderGrid();
            renderCart();
        });
        b.setOnLongClickListener(v -> { cart.removeOne(it.id); renderGrid(); renderCart(); return true; });
        return b;
    }

    private void renderCart() {
        cartList.removeAllViews();
        if (cart.isEmpty()) {
            cartList.addView(Ui.text(this, "商品をタップしてかごに入れる(長押しで1つ減らす)", 13, Ui.MUTED));
        }
        for (Cart.Line l : cart.lines()) {
            LinearLayout r = Ui.horizontal(this);
            r.addView(Ui.text(this, l.item.name + " ×" + l.qty, 15, Ui.TEXT), Ui.weight(1));
            r.addView(Ui.text(this, Yen.format(l.amount()), 15, Ui.TEXT));
            Button minus = Ui.button(this, "−", Ui.LINE, Ui.TEXT);
            long id = l.item.id;
            minus.setOnClickListener(v -> { cart.removeOne(id); renderGrid(); renderCart(); });
            r.addView(minus, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 32)), this, 8, 2, 0, 2));
            cartList.addView(r);
        }
        totalText.setText(Yen.format(cart.total()) + (cart.isEmpty() ? "" : "  (" + cart.itemCount() + "点)"));
        discountText.setText(cart.discount() > 0 ? "小計 " + Yen.format(cart.subtotal()) + " − 値引き " + Yen.format(cart.discount()) : "合計");
        checkoutButton.setEnabled(!cart.isEmpty());
        checkoutButton.setAlpha(cart.isEmpty() ? 0.5f : 1f);
    }

    private void renderMethod() {
        boolean cash = method == Sale.Method.CASH;
        cashButton.setBackground(Ui.rounded(this, cash ? Ui.ACCENT : Ui.CARD, 10));
        cashButton.setTextColor(cash ? Ui.ON_ACCENT : Ui.TEXT);
        cashlessButton.setBackground(Ui.rounded(this, cash ? Ui.CARD : Ui.ACCENT, 10));
        cashlessButton.setTextColor(cash ? Ui.TEXT : Ui.ON_ACCENT);
    }

    // ---------- 操作 ----------

    private void askDiscount() {
        if (cart.isEmpty()) { toast("先に商品を入れてください"); return; }
        EditText in = Ui.dialogInput(this, "値引き額(円)例: 500", true);
        if (cart.discount() > 0) in.setText(Long.toString(cart.discount()));
        Ui.dialog(this)
                .setTitle("値引き(セット割など)")
                .setView(pad(in))
                .setPositiveButton("OK", (d, w) -> {
                    long v = Yen.parse(in.getText().toString());
                    cart.setDiscount(Math.max(0, v));
                    renderCart();
                })
                .setNeutralButton("値引きなし", (d, w) -> { cart.setDiscount(0); renderCart(); })
                .setNegativeButton("キャンセル", null)
                .show();
    }

    private void checkout() {
        if (cart.isEmpty()) return;
        long total = cart.total();
        if (method == Sale.Method.CASHLESS) {
            Ui.dialog(this)
                    .setTitle("キャッシュレス " + Yen.format(total))
                    .setMessage("決済アプリでの支払いが完了したら記録します。")
                    .setPositiveButton("支払い完了・記録", (d, w) -> commit(total))
                    .setNegativeButton("戻る", null)
                    .show();
            return;
        }
        LinearLayout box = Ui.dialogBox(this);
        TextView change = Ui.bold(this, "", 26, 0xFF000000);
        TextView detail = Ui.text(this, "", 13, 0xFF555555);
        EditText received = Ui.dialogInput(this, "受け取った金額", true);
        LinearLayout quick = Ui.horizontal(this);
        for (long amount : Change.quickAmounts(total)) {
            Button q = Ui.button(this, amount == total ? "ちょうど" : Yen.format(amount), Ui.LINE, Ui.TEXT);
            q.setTextSize(13);
            q.setOnClickListener(v -> received.setText(Long.toString(amount)));
            quick.addView(q, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f), this, 2, 0, 2, 0));
        }
        box.addView(quick);
        box.addView(received);
        box.addView(change);
        box.addView(detail);

        AlertDialog dialog = Ui.dialog(this)
                .setTitle("現金 " + Yen.format(total))
                .setView(box)
                .setPositiveButton("確定", null)
                .setNegativeButton("戻る", null)
                .create();
        Runnable update = () -> {
            long r = Yen.parse(received.getText().toString());
            Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (r < 0) { change.setText("おつり —"); detail.setText(""); if (ok != null) ok.setEnabled(false); return; }
            long c = Change.of(total, r);
            if (c < 0) {
                change.setText("あと " + Yen.format(-c));
                detail.setText("");
            } else {
                change.setText("おつり " + Yen.format(c));
                detail.setText(Change.describe(c));
            }
            if (ok != null) ok.setEnabled(c >= 0);
        };
        received.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { update.run(); }
        });
        dialog.setOnShowListener(d -> {
            update.run();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                long r = Yen.parse(received.getText().toString());
                if (r < total) return;
                dialog.dismiss();
                commit(r);
            });
        });
        dialog.show();
    }

    private void commit(long received) {
        Sale s = db.recordSale(Sale.fromCart(cart, event.id, System.currentTimeMillis(), method, received));
        lastSale = s;
        cart.clear();
        reload();
        String msg = "#" + s.id + " " + Yen.format(s.total()) + " を記録"
                + (s.method == Sale.Method.CASH && s.change() > 0 ? "(おつり " + Yen.format(s.change()) + ")" : "");
        lastText.setText(msg);
        lastBar.setVisibility(View.VISIBLE);
    }

    private void confirmVoidLast() {
        if (lastSale == null) return;
        Sale s = lastSale;
        Ui.dialog(this)
                .setTitle("直前の会計を取り消す")
                .setMessage(Yen.format(s.total()) + "(" + s.itemCount() + "点)を取り消して、在庫を戻します。")
                .setPositiveButton("取り消す", (d, w) -> {
                    db.voidSale(s);
                    lastSale = null;
                    hideLast();
                    reload();
                    toast("取り消しました");
                })
                .setNegativeButton("やめる", null)
                .show();
    }

    private void hideLast() { lastBar.setVisibility(View.GONE); }

    private void openSummary() {
        Intent i = new Intent(this, SummaryActivity.class);
        i.putExtra(SummaryActivity.EXTRA_EVENT, event.id);
        startActivity(i);
    }

    private View pad(View v) {
        LinearLayout box = Ui.dialogBox(this);
        box.addView(v);
        return box;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
