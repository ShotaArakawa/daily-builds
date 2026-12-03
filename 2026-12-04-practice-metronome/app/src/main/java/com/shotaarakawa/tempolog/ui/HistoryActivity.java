package com.shotaarakawa.tempolog.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.tempolog.R;
import com.shotaarakawa.tempolog.core.PracticeSession;
import com.shotaarakawa.tempolog.core.PracticeStats;
import com.shotaarakawa.tempolog.core.TimeFormat;
import com.shotaarakawa.tempolog.data.PracticeDb;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/** 連続日数・7日間グラフ・項目ごとのテンポの伸び・記録一覧(長押しで削除)・CSV 書き出し。 */
public final class HistoryActivity extends Activity {

    private static final int REQ_EXPORT = 1;
    private static final int MAX_LIST = 100;

    private PracticeDb db;
    private final ZoneId zone = ZoneId.systemDefault();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);
        SystemBars.pad(findViewById(R.id.root));
        db = new PracticeDb(this);
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.exportCsv).setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("text/csv")
                    .putExtra(Intent.EXTRA_TITLE, "tempolog-" + LocalDate.now() + ".csv");
            startActivityForResult(i, REQ_EXPORT);
        });
        render();
    }

    private void render() {
        List<PracticeSession> all = db.all();
        PracticeStats st = new PracticeStats(all, zone);
        LocalDate today = LocalDate.now(zone);

        ((TextView) findViewById(R.id.streakBig)).setText(getString(R.string.streak_days, st.currentStreak(today)));
        ((TextView) findViewById(R.id.summary)).setText(
                getString(R.string.today) + " " + TimeFormat.compact(st.secondsOn(today))
                        + "  ·  " + getString(R.string.best_streak) + " " + getString(R.string.streak_days, st.longestStreak())
                        + "  ·  " + getString(R.string.total) + " " + TimeFormat.compact(st.totalSeconds()));

        String[] labels = new String[7];
        for (int i = 0; i < 7; i++) {
            labels[i] = today.minusDays(6 - i).getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.getDefault());
        }
        ((BarChartView) findViewById(R.id.chart)).setData(st.dailySeconds(today, 7), labels);

        LinearLayout progress = findViewById(R.id.progressList);
        progress.removeAllViews();
        for (PracticeStats.ItemProgress p : st.itemProgress()) {
            String line = p.bestBpm > 0
                    ? getString(R.string.item_progress_line, p.item, p.firstBpm, p.bestBpm,
                        p.growthPercent(), TimeFormat.compact(p.totalSec), p.sessions)
                    : getString(R.string.item_progress_line_no_tempo, p.item,
                        TimeFormat.compact(p.totalSec), p.sessions);
            progress.addView(row(line));
        }

        LinearLayout list = findViewById(R.id.sessionList);
        list.removeAllViews();
        if (all.isEmpty()) {
            list.addView(row(getString(R.string.no_sessions)));
            return;
        }
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("M/d HH:mm", Locale.getDefault());
        for (int i = 0; i < Math.min(MAX_LIST, all.size()); i++) {
            PracticeSession s = all.get(i);
            String when = Instant.ofEpochMilli(s.startEpochMs).atZone(zone).format(fmt);
            TextView tv = row(getString(R.string.session_line, when, TimeFormat.clock(s.durationSec),
                    s.bpm > 0 ? String.valueOf(s.bpm) : "–", s.item));
            tv.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setTitle(R.string.delete_title)
                        .setPositiveButton(R.string.delete, (d, w) -> { db.delete(s.id); render(); })
                        .setNegativeButton(R.string.cancel, null)
                        .show();
                return true;
            });
            list.addView(tv);
        }
    }

    private TextView row(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(getColor(R.color.text));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        int pad = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 10, getResources().getDisplayMetrics());
        tv.setPadding(0, pad, 0, pad);
        return tv;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_EXPORT || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        StringBuilder sb = new StringBuilder("﻿date,start,duration_min,bpm,item\n"); // BOM 付きで Excel でも文字化けしない
        DateTimeFormatter d = DateTimeFormatter.ISO_LOCAL_DATE, t = DateTimeFormatter.ofPattern("HH:mm");
        for (PracticeSession s : db.all()) {
            java.time.ZonedDateTime at = Instant.ofEpochMilli(s.startEpochMs).atZone(zone);
            sb.append(at.format(d)).append(',').append(at.format(t)).append(',')
                    .append(String.format(Locale.ROOT, "%.1f", s.durationSec / 60.0)).append(',')
                    .append(s.bpm).append(',').append(TimeFormat.csv(s.item)).append('\n');
        }
        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            if (os == null) throw new java.io.IOException("no stream");
            os.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            Toast.makeText(this, R.string.exported, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, R.string.export_failed, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        db.close();
        super.onDestroy();
    }
}
