package com.shotaarakawa.eardrill.ui;

import android.app.Activity;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.shotaarakawa.eardrill.R;
import com.shotaarakawa.eardrill.core.Course;
import com.shotaarakawa.eardrill.core.Item;
import com.shotaarakawa.eardrill.core.ItemScore;
import com.shotaarakawa.eardrill.core.TrainingStats;
import com.shotaarakawa.eardrill.data.AnswerDb;

import java.time.LocalDate;

/** 記録: 連続日数・累計と、項目ごとの正答率(苦手が一目でわかる)。 */
public class StatsActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stats);
        SystemBars.pad(findViewById(R.id.root));
        findViewById(R.id.back).setOnClickListener(v -> finish());

        TrainingStats stats = new TrainingStats(new AnswerDb(this).loadAll());
        long today = LocalDate.now().toEpochDay();
        ((TextView) findViewById(R.id.streak)).setText(String.valueOf(stats.streak(today)));
        ((TextView) findViewById(R.id.best)).setText(String.valueOf(stats.bestStreak()));
        ((TextView) findViewById(R.id.total)).setText(String.valueOf(stats.totalAnswers()));

        boolean ja = Texts.japanese(this);
        LinearLayout list = findViewById(R.id.item_list);
        LayoutInflater inf = LayoutInflater.from(this);
        for (Course c : Course.values()) {
            TextView header = (TextView) inf.inflate(R.layout.item_section, list, false);
            header.setText(Texts.title(this, c));
            list.addView(header);
            Item weakest = stats.weakest(c);
            for (Item it : c.items()) {
                View row = inf.inflate(R.layout.item_stat, list, false);
                ItemScore s = stats.score(c, it);
                ((TextView) row.findViewById(R.id.label)).setText(
                        it == weakest ? getString(R.string.weak_mark, it.label(ja)) : it.label(ja));
                ((TextView) row.findViewById(R.id.value)).setText(
                        s.attempts == 0 ? getString(R.string.not_tried)
                                : getString(R.string.stat_value, Texts.percent(s.accuracy()), s.attempts));
                ProgressBar bar = row.findViewById(R.id.bar);
                bar.setProgress(s.attempts == 0 ? 0 : (int) Math.round(s.accuracy() * 100));
                list.addView(row);
            }
        }
    }
}
