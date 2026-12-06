package com.shotaarakawa.eardrill.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.shotaarakawa.eardrill.R;
import com.shotaarakawa.eardrill.core.Course;
import com.shotaarakawa.eardrill.core.TrainingStats;
import com.shotaarakawa.eardrill.data.AnswerDb;
import com.shotaarakawa.eardrill.data.Settings;

import java.time.LocalDate;

/** ホーム: 連続日数・今日の進み具合・コース一覧。 */
public class MainActivity extends Activity {
    private Settings settings;
    private AnswerDb db;
    private LinearLayout courseList;
    private TextView streakView, todayView, accuracyView;
    private Button startButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        SystemBars.pad(findViewById(R.id.root));
        settings = new Settings(this);
        db = new AnswerDb(this);
        courseList = findViewById(R.id.course_list);
        streakView = findViewById(R.id.streak);
        todayView = findViewById(R.id.today);
        accuracyView = findViewById(R.id.accuracy);
        startButton = findViewById(R.id.start);
        startButton.setOnClickListener(v -> startDrill(settings.lastCourse()));
        findViewById(R.id.open_stats).setOnClickListener(v ->
                startActivity(new Intent(this, StatsActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        long today = LocalDate.now().toEpochDay();
        TrainingStats stats = new TrainingStats(db.loadAll());
        streakView.setText(String.valueOf(stats.streak(today)));
        int done = Math.min(stats.answeredOn(today), TrainingStats.DAILY_GOAL);
        todayView.setText(getString(R.string.today_progress, done, TrainingStats.DAILY_GOAL));
        accuracyView.setText(Texts.percent(stats.accuracyInLastDays(today, 7)));
        Course last = settings.lastCourse();
        if (!Monetization.isUnlocked(last, settings)) last = Course.INTERVAL_INTRO;
        startButton.setText(getString(stats.goalMet(today) ? R.string.start_again : R.string.start_today,
                Texts.title(this, last)));

        courseList.removeAllViews();
        LayoutInflater inf = LayoutInflater.from(this);
        for (Course c : Course.values()) {
            View row = inf.inflate(R.layout.item_course, courseList, false);
            ((TextView) row.findViewById(R.id.course_title)).setText(Texts.title(this, c));
            ((TextView) row.findViewById(R.id.course_desc)).setText(Texts.description(this, c));
            ((TextView) row.findViewById(R.id.course_score)).setText(courseAccuracy(stats, c));
            TextView badge = row.findViewById(R.id.course_badge);
            boolean unlocked = Monetization.isUnlocked(c, settings);
            badge.setVisibility(c.pro ? View.VISIBLE : View.GONE);
            badge.setText(unlocked ? R.string.badge_advanced : R.string.badge_locked);
            row.setOnClickListener(v -> {
                if (Monetization.isUnlocked(c, settings)) startDrill(c);
                else Monetization.startPurchase(this, settings, this::refresh);
            });
            courseList.addView(row);
        }
        Monetization.bindAd(findViewById(R.id.ad_slot), (ViewGroup) findViewById(R.id.ad_container), settings);
    }

    private String courseAccuracy(TrainingStats stats, Course c) {
        double acc = stats.accuracy(c);
        return acc < 0 ? getString(R.string.not_tried) : Texts.percent(acc);
    }

    private void startDrill(Course c) {
        settings.setLastCourse(c);
        startActivity(new Intent(this, DrillActivity.class).putExtra(DrillActivity.EXTRA_COURSE, c.id));
    }
}
