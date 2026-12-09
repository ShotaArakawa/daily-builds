package com.shotaarakawa.voxrange.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.shotaarakawa.voxrange.R;
import com.shotaarakawa.voxrange.core.Notes;
import com.shotaarakawa.voxrange.core.RangeRecord;
import com.shotaarakawa.voxrange.data.RangeDb;
import com.shotaarakawa.voxrange.data.Settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

/** 測定履歴: 自己ベスト、最高音の伸び、グラフ(Pro)、一覧(新しい順)。 */
public class HistoryActivity extends Activity {
    private Settings settings;
    private RangeDb db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);
        SystemBars.pad(findViewById(R.id.root));
        settings = new Settings(this);
        db = new RangeDb(this);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.clear).setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage(R.string.clear_confirm)
                .setPositiveButton(R.string.clear, (d, w) -> {
                    db.deleteAll();
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show());
        findViewById(R.id.unlock).setOnClickListener(v ->
                Monetization.startPurchase(this, settings, this::refresh));
        refresh();
    }

    private void refresh() {
        List<RangeRecord> all = db.loadAll();
        TextView best = findViewById(R.id.best);
        TextView gain = findViewById(R.id.gain);
        RangeRecord pb = RangeRecord.personalBest(all);
        if (pb == null) {
            best.setText(R.string.no_history);
            gain.setText("");
        } else {
            best.setText(Texts.range(this, pb.low, pb.high));
            gain.setText(getString(R.string.gain_format, all.size(), RangeRecord.highGain(all)));
        }

        boolean pro = Monetization.isProUnlocked(settings);
        HistoryChartView chart = findViewById(R.id.chart);
        chart.setVisibility(pro && !all.isEmpty() ? View.VISIBLE : View.GONE);
        chart.setRecords(all);
        findViewById(R.id.unlock).setVisibility(pro ? View.GONE : View.VISIBLE);

        LinearLayout list = findViewById(R.id.list);
        list.removeAllViews();
        LayoutInflater inf = LayoutInflater.from(this);
        java.text.DateFormat df = DateFormat.getMediumDateFormat(this);
        java.text.DateFormat tf = DateFormat.getTimeFormat(this);
        List<RangeRecord> newestFirst = new ArrayList<>(all);
        Collections.reverse(newestFirst);
        for (RangeRecord r : newestFirst) {
            View row = inf.inflate(R.layout.item_history, list, false);
            Date d = new Date(r.timeMillis);
            ((TextView) row.findViewById(R.id.h_date)).setText(df.format(d) + " " + tf.format(d));
            ((TextView) row.findViewById(R.id.h_range)).setText(Notes.karaoke(r.low) + " – " + Notes.karaoke(r.high));
            int[] s = Notes.span(r.low, r.high);
            ((TextView) row.findViewById(R.id.h_span)).setText(getString(R.string.span_format, s[0], s[1]));
            list.addView(row);
        }
    }

    @Override
    protected void onDestroy() {
        db.close();
        super.onDestroy();
    }
}
