package com.shotaarakawa.tempolog.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.tempolog.R;
import com.shotaarakawa.tempolog.audio.MetronomeEngine;
import com.shotaarakawa.tempolog.core.ClickSynth;
import com.shotaarakawa.tempolog.core.MetronomeClock;
import com.shotaarakawa.tempolog.core.PracticeSession;
import com.shotaarakawa.tempolog.core.PracticeStats;
import com.shotaarakawa.tempolog.core.TapTempo;
import com.shotaarakawa.tempolog.core.TimeFormat;
import com.shotaarakawa.tempolog.data.PracticeDb;
import com.shotaarakawa.tempolog.data.Settings;

import java.time.LocalDate;
import java.time.ZoneId;

/** メトロノーム+練習タイマー。「練習スタート」でクリックと計測が同時に始まり、終了で自動記録。 */
public final class MainActivity extends Activity {

    private static final int MIN_SAVE_SEC = 10;
    private static final Integer[] BEATS = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12};
    private static final String[] SUBS = {"♩", "♪♪", "3", "♬♬"};

    private MetronomeEngine engine;
    private PracticeDb db;
    private Settings settings;
    private final TapTempo tapTempo = new TapTempo();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TextView bpmText, timerText, statToday, statStreak, statWeek;
    private SeekBar bpmSeek, volumeSeek;
    private Spinner beatsSpinner, subSpinner, soundSpinner;
    private Switch accentSwitch;
    private CheckBox clickOff;
    private AutoCompleteTextView itemInput;
    private Button startStop;
    private BeatView beatView;

    private int bpm;
    private boolean practicing;
    private long sessionStartWall;
    private long sessionStartElapsed;
    private int sessionMaxBpm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        SystemBars.pad(findViewById(R.id.root));
        engine = new MetronomeEngine();
        db = new PracticeDb(this);
        settings = new Settings(this);

        bpmText = findViewById(R.id.bpmText);
        timerText = findViewById(R.id.timerText);
        statToday = findViewById(R.id.statToday);
        statStreak = findViewById(R.id.statStreak);
        statWeek = findViewById(R.id.statWeek);
        bpmSeek = findViewById(R.id.bpmSeek);
        volumeSeek = findViewById(R.id.volumeSeek);
        beatsSpinner = findViewById(R.id.beatsSpinner);
        subSpinner = findViewById(R.id.subSpinner);
        soundSpinner = findViewById(R.id.soundSpinner);
        accentSwitch = findViewById(R.id.accentSwitch);
        clickOff = findViewById(R.id.clickOff);
        itemInput = findViewById(R.id.itemInput);
        startStop = findViewById(R.id.startStop);
        beatView = findViewById(R.id.beatView);

        setupControls();
        engine.setBeatCallback((type, beat) ->
                beatView.flash(beat, type == MetronomeClock.TickType.ACCENT));

        findViewById(R.id.historyButton).setOnClickListener(v ->
                startActivity(new Intent(this, HistoryActivity.class)));
        startStop.setOnClickListener(v -> {
            if (practicing) stopPractice(); else startPractice();
        });
    }

    private void setupControls() {
        ArrayAdapter<Integer> beatsAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, BEATS);
        beatsAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        beatsSpinner.setAdapter(beatsAdapter);
        ArrayAdapter<String> subAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, SUBS);
        subAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        subSpinner.setAdapter(subAdapter);
        ArrayAdapter<String> soundAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
                new String[]{getString(R.string.sound_beep), getString(R.string.sound_wood)});
        soundAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        soundSpinner.setAdapter(soundAdapter);

        // 前回の設定を復元
        setBpm(settings.bpm());
        beatsSpinner.setSelection(settings.beatsPerBar() - 1);
        subSpinner.setSelection(settings.subdivision() - 1);
        soundSpinner.setSelection(settings.sound());
        accentSwitch.setChecked(settings.accent());
        volumeSeek.setProgress(settings.volume());
        clickOff.setChecked(settings.clickOff());
        itemInput.setText(settings.lastItem());
        applyClockSettings();

        bpmSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (fromUser) setBpm(p + MetronomeClock.MIN_BPM);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        volumeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                engine.setVolume(p / 100f);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        findViewById(R.id.minus5).setOnClickListener(v -> setBpm(bpm - 5));
        findViewById(R.id.minus1).setOnClickListener(v -> setBpm(bpm - 1));
        findViewById(R.id.plus1).setOnClickListener(v -> setBpm(bpm + 1));
        findViewById(R.id.plus5).setOnClickListener(v -> setBpm(bpm + 5));
        findViewById(R.id.tap).setOnClickListener(v -> {
            int t = tapTempo.tap(SystemClock.uptimeMillis());
            if (t > 0) setBpm(t);
        });

        AdapterView.OnItemSelectedListener apply = new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { applyClockSettings(); }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        };
        beatsSpinner.setOnItemSelectedListener(apply);
        subSpinner.setOnItemSelectedListener(apply);
        soundSpinner.setOnItemSelectedListener(apply);
        accentSwitch.setOnCheckedChangeListener((b, c) -> applyClockSettings());
        clickOff.setOnCheckedChangeListener((b, off) -> {
            if (!practicing) return;
            if (off) {
                engine.stop();
                beatView.clear();
            } else {
                sessionMaxBpm = Math.max(sessionMaxBpm, bpm);
                engine.start();
            }
        });
    }

    private void setBpm(int value) {
        bpm = MetronomeClock.clampBpm(value);
        bpmText.setText(String.valueOf(bpm));
        bpmSeek.setProgress(bpm - MetronomeClock.MIN_BPM);
        engine.clock().setBpm(bpm);
        if (practicing && !clickOff.isChecked()) sessionMaxBpm = Math.max(sessionMaxBpm, bpm);
    }

    private void applyClockSettings() {
        MetronomeClock c = engine.clock();
        c.setBeatsPerBar(beatsSpinner.getSelectedItemPosition() + 1);
        c.setSubdivision(subSpinner.getSelectedItemPosition() + 1);
        c.setAccentFirstBeat(accentSwitch.isChecked());
        engine.setSound(soundSpinner.getSelectedItemPosition() == 1 ? ClickSynth.Sound.WOOD : ClickSynth.Sound.BEEP);
        engine.setVolume(volumeSeek.getProgress() / 100f);
        beatView.setBeats(c.getBeatsPerBar());
    }

    private void startPractice() {
        practicing = true;
        sessionStartWall = System.currentTimeMillis();
        sessionStartElapsed = SystemClock.elapsedRealtime();
        sessionMaxBpm = clickOff.isChecked() ? 0 : bpm;
        if (!clickOff.isChecked()) engine.start();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        startStop.setText(R.string.stop);
        handler.post(timerTick);
    }

    private void stopPractice() {
        if (!practicing) return;
        practicing = false;
        engine.stop();
        beatView.clear();
        handler.removeCallbacks(timerTick);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        startStop.setText(R.string.start);
        int sec = (int) ((SystemClock.elapsedRealtime() - sessionStartElapsed) / 1000);
        if (sec < MIN_SAVE_SEC) {
            Toast.makeText(this, R.string.too_short, Toast.LENGTH_SHORT).show();
        } else {
            String item = itemInput.getText().toString();
            db.insert(new PracticeSession(0, sessionStartWall, sec, sessionMaxBpm, item));
            Toast.makeText(this, getString(R.string.saved, TimeFormat.clock(sec)), Toast.LENGTH_SHORT).show();
        }
        timerText.setText(TimeFormat.clock(0));
        refreshStats();
    }

    private final Runnable timerTick = new Runnable() {
        @Override public void run() {
            long sec = (SystemClock.elapsedRealtime() - sessionStartElapsed) / 1000;
            timerText.setText(TimeFormat.clock(sec));
            handler.postDelayed(this, 250);
        }
    };

    private void refreshStats() {
        PracticeStats st = new PracticeStats(db.all(), ZoneId.systemDefault());
        LocalDate today = LocalDate.now();
        statToday.setText(TimeFormat.compact(st.secondsOn(today)));
        statStreak.setText(getString(R.string.streak_days, st.currentStreak(today)));
        statWeek.setText(TimeFormat.compact(st.secondsLastDays(today, 7)));
        ArrayAdapter<String> items = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, db.recentItems(20));
        itemInput.setAdapter(items);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStats();
        Monetization.bind(this, findViewById(R.id.adSlot), findViewById(R.id.adContainer),
                findViewById(R.id.removeAds), settings);
    }

    @Override
    protected void onPause() {
        super.onPause();
        // v0.1 はバックグラウンド再生なし(フォアグラウンドサービス不要で審査が楽)。離れたら記録して止める。
        stopPractice();
        settings.save(bpm, beatsSpinner.getSelectedItemPosition() + 1, subSpinner.getSelectedItemPosition() + 1,
                accentSwitch.isChecked(), soundSpinner.getSelectedItemPosition(), volumeSeek.getProgress(),
                clickOff.isChecked(), itemInput.getText().toString().trim());
    }

    @Override
    protected void onDestroy() {
        engine.stop();
        db.close();
        super.onDestroy();
    }
}
