package com.shotaarakawa.voxrange.ui;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.voxrange.R;
import com.shotaarakawa.voxrange.audio.MicPitchSource;
import com.shotaarakawa.voxrange.core.Notes;
import com.shotaarakawa.voxrange.core.PitchResult;
import com.shotaarakawa.voxrange.core.RangeRecord;
import com.shotaarakawa.voxrange.core.RangeTracker;
import com.shotaarakawa.voxrange.core.ShareText;
import com.shotaarakawa.voxrange.core.VoiceGuide;
import com.shotaarakawa.voxrange.data.RangeDb;
import com.shotaarakawa.voxrange.data.Settings;

import java.io.IOException;

/** 測定画面: 声を出すと音名がリアルタイムに出て、0.2 秒伸ばせた音だけが最低音/最高音に記録される。 */
public class MainActivity extends Activity implements MicPitchSource.Listener {
    private static final int REQ_MIC = 1;
    /** これ未満の幅は測定が不十分として保存しない。 */
    private static final int MIN_SAVE_WIDTH = 3;

    private Settings settings;
    private RangeDb db;
    private final RangeTracker tracker = RangeTracker.standard();
    private MicPitchSource mic;

    private TextView noteBig, noteDetail, lowValue, highValue, spanValue, voiceType, hint;
    private ProgressBar holdBar;
    private RangeBarView rangeBar;
    private Button toggle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        SystemBars.pad(findViewById(R.id.root));
        settings = new Settings(this);
        db = new RangeDb(this);
        mic = new MicPitchSource(this);

        noteBig = findViewById(R.id.note_big);
        noteDetail = findViewById(R.id.note_detail);
        lowValue = findViewById(R.id.low_value);
        highValue = findViewById(R.id.high_value);
        spanValue = findViewById(R.id.span_value);
        voiceType = findViewById(R.id.voice_type);
        hint = findViewById(R.id.hint);
        holdBar = findViewById(R.id.hold_bar);
        rangeBar = findViewById(R.id.range_bar);
        toggle = findViewById(R.id.toggle);

        toggle.setOnClickListener(v -> {
            if (mic.isRunning()) stopMeasuring();
            else startMeasuringWithPermission();
        });
        findViewById(R.id.reset).setOnClickListener(v -> {
            tracker.reset();
            showRange();
        });
        findViewById(R.id.share).setOnClickListener(v -> share());
        findViewById(R.id.open_key).setOnClickListener(v -> startActivity(new Intent(this, KeyActivity.class)));
        findViewById(R.id.open_history).setOnClickListener(v -> startActivity(new Intent(this, HistoryActivity.class)));
        showIdle();
        showRange();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Monetization.bindAd(findViewById(R.id.ad_slot), (ViewGroup) findViewById(R.id.ad_container), settings);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mic.isRunning()) stopMeasuring();
    }

    private void startMeasuringWithPermission() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startMeasuring();
        } else {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_MIC) return;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) startMeasuring();
        else hint.setText(R.string.mic_denied);
    }

    private void startMeasuring() {
        tracker.reset();
        showRange();
        mic.start();
        toggle.setText(R.string.stop);
        hint.setText(R.string.hint_measuring);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void stopMeasuring() {
        mic.stop();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        toggle.setText(R.string.start);
        showIdle();
        if (tracker.hasRange() && tracker.highest() - tracker.lowest() >= MIN_SAVE_WIDTH) {
            db.add(new RangeRecord(System.currentTimeMillis(), tracker.lowest(), tracker.highest()));
            settings.setMyRange(tracker.lowest(), tracker.highest());
            hint.setText(R.string.saved);
        } else if (tracker.hasRange()) {
            hint.setText(R.string.too_narrow);
        }
    }

    @Override
    public void onPitch(PitchResult r) {
        int confirmed = tracker.feed(r);
        double live = tracker.liveMidi();
        if (Double.isNaN(live)) {
            noteBig.setText(R.string.dash);
            noteDetail.setText(R.string.listening);
        } else {
            int n = (int) Math.round(live);
            noteBig.setText(Notes.karaoke(n));
            noteDetail.setText(getString(R.string.note_detail_format,
                    Notes.scientific(n), r.hz, (int) Math.round(Notes.centsOff(live))));
        }
        holdBar.setProgress((int) Math.round(tracker.holdProgress() * 100));
        rangeBar.setLive(live);
        if (confirmed != RangeTracker.NONE) showRange();
    }

    @Override
    public void onError() {
        toggle.setText(R.string.start);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hint.setText(R.string.mic_error);
    }

    private void showIdle() {
        noteBig.setText(R.string.dash);
        noteDetail.setText(R.string.idle_detail);
        holdBar.setProgress(0);
        rangeBar.setLive(Double.NaN);
        hint.setText(R.string.hint_idle);
    }

    /** 測定中/直後はその回の音域、まだ何も無ければ前回保存した音域を出す。 */
    private void showRange() {
        int low, high;
        if (tracker.hasRange()) {
            low = tracker.lowest();
            high = tracker.highest();
        } else if (settings.hasMyRange()) {
            low = settings.myLow();
            high = settings.myHigh();
        } else {
            lowValue.setText(R.string.dash);
            highValue.setText(R.string.dash);
            spanValue.setText("");
            voiceType.setText("");
            rangeBar.setRange(-1, -1);
            return;
        }
        lowValue.setText(Notes.label(low));
        highValue.setText(Notes.label(high));
        int[] s = Notes.span(low, high);
        spanValue.setText(getString(R.string.span_format, s[0], s[1]));
        VoiceGuide.Type t = VoiceGuide.closest(low, high);
        voiceType.setText(t == null ? "" : getString(R.string.voice_type_format, Texts.voiceType(this, t)));
        rangeBar.setRange(low, high);
    }

    private void share() {
        int low, high;
        if (tracker.hasRange() && tracker.highest() - tracker.lowest() >= MIN_SAVE_WIDTH) {
            low = tracker.lowest();
            high = tracker.highest();
        } else if (settings.hasMyRange()) {
            low = settings.myLow();
            high = settings.myHigh();
        } else {
            Toast.makeText(this, R.string.measure_first, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            CardRenderer.writePng(this, low, high);
        } catch (IOException e) {
            Toast.makeText(this, R.string.share_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        boolean ja = "ja".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, ShareImageProvider.URI)
                .putExtra(Intent.EXTRA_TEXT, ja ? ShareText.rangeJa(low, high) : ShareText.rangeEn(low, high))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newRawUri("", ShareImageProvider.URI));
        startActivity(Intent.createChooser(send, getString(R.string.share)));
    }

    @Override
    protected void onDestroy() {
        mic.stop();
        db.close();
        super.onDestroy();
    }
}
