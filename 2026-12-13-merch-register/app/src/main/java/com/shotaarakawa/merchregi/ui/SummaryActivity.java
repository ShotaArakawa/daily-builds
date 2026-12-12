package com.shotaarakawa.merchregi.ui;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.merchregi.core.Csv;
import com.shotaarakawa.merchregi.core.EventInfo;
import com.shotaarakawa.merchregi.core.Inventory;
import com.shotaarakawa.merchregi.core.Item;
import com.shotaarakawa.merchregi.core.Sale;
import com.shotaarakawa.merchregi.core.Summary;
import com.shotaarakawa.merchregi.core.Yen;
import com.shotaarakawa.merchregi.data.Db;
import com.shotaarakawa.merchregi.data.Settings;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** 売上の集計・在庫・会計の一覧(取消)・CSV 保存・テキスト共有。 */
public final class SummaryActivity extends Activity {
    static final String EXTRA_EVENT = "event";
    static final long ALL_EVENTS = -1;
    private static final int REQ_SALES_CSV = 1;
    private static final int REQ_SUMMARY_CSV = 2;

    private Db db;
    private long eventId;
    private String title;
    private List<Sale> sales;
    private Summary summary;
    private LinearLayout body;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        db = Db.get(this);
        eventId = getIntent().getLongExtra(EXTRA_EVENT, ALL_EVENTS);
        EventInfo ev = eventId > 0 ? db.event(eventId) : null;
        title = ev != null ? ev.label() : "全イベント";

        LinearLayout root = Ui.screen(this);
        LinearLayout header = Ui.horizontal(this);
        TextView t = Ui.bold(this, title, 18, Ui.TEXT);
        t.setSingleLine(true);
        header.addView(t, Ui.weight(1));
        Button back = Ui.secondary(this, "戻る");
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 44)));
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        body = Ui.vertical(this);
        scroll.addView(body);
        root.addView(scroll, Ui.margins(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f), this, 0, 8, 0, 0));

        LinearLayout actions = Ui.horizontal(this);
        Button share = Ui.primary(this, "LINE等で共有");
        share.setTextSize(15);
        share.setOnClickListener(v -> shareText());
        actions.addView(share, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f), this, 0, 0, 3, 0));
        Button csv = Ui.secondary(this, "CSV 保存");
        csv.setOnClickListener(v -> Ui.dialog(this)
                .setTitle("CSV を保存")
                .setItems(new String[]{"会計の明細(1行=1商品)", "商品別の集計"}, (d, which) ->
                        createDocument(which == 0 ? "sales" : "summary", which == 0 ? REQ_SALES_CSV : REQ_SUMMARY_CSV))
                .show());
        actions.addView(csv, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1f), this, 3, 0, 0, 0));
        root.addView(actions, Ui.margins(Ui.fill(this, 0), this, 0, 8, 0, 0));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        sales = db.sales(eventId);
        summary = Summary.of(sales, TimeZone.getDefault());
        body.removeAllViews();

        body.addView(Ui.text(this, "売上合計", 13, Ui.MUTED));
        body.addView(Ui.bold(this, Yen.format(summary.total), 36, Ui.ACCENT));
        body.addView(Ui.text(this, summary.saleCount + " 会計 ・ " + summary.itemCount + " 点 ・ 客単価 " + Yen.format(summary.average())
                + (summary.peakHour() >= 0 ? " ・ ピーク " + summary.peakHour() + "時台" : ""), 14, Ui.TEXT));
        body.addView(Ui.text(this, "現金 " + Yen.format(summary.cash) + " ・ キャッシュレス " + Yen.format(summary.cashless)
                + (summary.discount > 0 ? " ・ 値引き " + Yen.format(summary.discount) : ""), 14, Ui.MUTED));
        body.addView(Ui.text(this, "※ 現金の数え合わせ: 釣り銭の準備金 + 現金 " + Yen.format(summary.cash) + " が手元にあればOK", 12, Ui.MUTED),
                Ui.margins(Ui.fill(this, 0), this, 0, 4, 0, 0));

        section("商品別");
        if (summary.items.isEmpty()) body.addView(Ui.text(this, "まだ売上がありません", 14, Ui.MUTED));
        for (Summary.ItemRow r : summary.items) row(r.name, "×" + r.qty, Yen.format(r.amount), Ui.TEXT);

        section("在庫");
        int low = new Settings(this).lowStockThreshold();
        for (Item it : db.items()) {
            if (!it.tracksStock()) continue;
            row(it.name, "", it.stock == 0 ? "完売" : "残 " + it.stock,
                    it.stock == 0 ? Ui.DANGER : Inventory.isLow(it, low) ? Ui.ACCENT : Ui.TEXT);
        }

        section("会計(長押しで取消)");
        SimpleDateFormat hm = new SimpleDateFormat(eventId > 0 ? "HH:mm" : "MM/dd HH:mm", Locale.US);
        for (Sale s : sales) {
            StringBuilder what = new StringBuilder();
            for (Sale.Line l : s.lines) {
                if (what.length() > 0) what.append("、");
                what.append(l.name).append('×').append(l.qty);
            }
            LinearLayout r = Ui.vertical(this);
            r.setBackground(Ui.rounded(this, Ui.CARD, 8));
            r.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
            int color = s.voided ? Ui.MUTED : Ui.TEXT;
            r.addView(Ui.bold(this, "#" + s.id + "  " + hm.format(new Date(s.timeMillis)) + "  " + Yen.format(s.total())
                    + "  " + (s.method == Sale.Method.CASH ? "現金" : "キャッシュレス") + (s.voided ? "  (取消)" : ""), 14, color));
            r.addView(Ui.text(this, what + (s.discount > 0 ? "  値引き " + Yen.format(s.discount) : ""), 13, Ui.MUTED));
            if (!s.voided) r.setOnLongClickListener(v -> { confirmVoid(s); return true; });
            body.addView(r, Ui.margins(Ui.fill(this, 0), this, 0, 0, 0, 4));
        }
    }

    private void section(String s) {
        body.addView(Ui.divider(this));
        body.addView(Ui.bold(this, s, 15, Ui.MUTED), Ui.margins(Ui.fill(this, 0), this, 0, 2, 0, 4));
    }

    private void row(String name, String mid, String right, int color) {
        LinearLayout r = Ui.horizontal(this);
        r.addView(Ui.text(this, name, 15, color), Ui.weight(1));
        if (!mid.isEmpty()) r.addView(Ui.text(this, mid, 15, Ui.MUTED), Ui.margins(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT), this, 0, 0, 12, 0));
        r.addView(Ui.text(this, right, 15, color));
        body.addView(r, Ui.margins(Ui.fill(this, 0), this, 0, 2, 0, 2));
    }

    private void confirmVoid(Sale s) {
        Ui.dialog(this)
                .setTitle("会計 #" + s.id + " を取り消す")
                .setMessage(Yen.format(s.total()) + "(" + s.itemCount() + "点)を売上から外し、在庫を戻します。記録は「取消」として残ります。")
                .setPositiveButton("取り消す", (d, w) -> { db.voidSale(s); render(); })
                .setNegativeButton("やめる", null)
                .show();
    }

    private void shareText() {
        List<String> low = new ArrayList<>();
        int th = new Settings(this).lowStockThreshold();
        for (Item it : db.items()) if (Inventory.isLow(it, th)) low.add(it.name + "(残" + it.stock + ")");
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, Csv.shareText(summary, title, low));
        startActivity(Intent.createChooser(send, "売上を共有"));
    }

    /** 保存先をユーザーに選んでもらう(Storage Access Framework。ストレージ権限は不要) */
    private void createDocument(String kind, int req) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/csv");
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date());
        i.putExtra(Intent.EXTRA_TITLE, "merchregi-" + kind + "-" + stamp + ".csv");
        startActivityForResult(i, req);
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        String csv;
        if (req == REQ_SALES_CSV) {
            Map<Long, EventInfo> events = new HashMap<>();
            for (EventInfo e : db.events()) events.put(e.id, e);
            List<Sale> oldestFirst = new ArrayList<>(sales);
            java.util.Collections.reverse(oldestFirst);
            csv = Csv.sales(oldestFirst, events, TimeZone.getDefault());
        } else if (req == REQ_SUMMARY_CSV) {
            csv = Csv.summary(summary, title);
        } else {
            return;
        }
        Uri uri = data.getData();
        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new java.io.IOException("no stream");
            out.write(csv.getBytes(StandardCharsets.UTF_8));
            Toast.makeText(this, "CSV を保存しました", Toast.LENGTH_SHORT).show();
        } catch (java.io.IOException e) {
            Toast.makeText(this, "保存できませんでした: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
