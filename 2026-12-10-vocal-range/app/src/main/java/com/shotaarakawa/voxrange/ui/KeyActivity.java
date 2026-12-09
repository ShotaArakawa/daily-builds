package com.shotaarakawa.voxrange.ui;

import android.app.Activity;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.shotaarakawa.voxrange.R;
import com.shotaarakawa.voxrange.core.KeySuggester;
import com.shotaarakawa.voxrange.core.Notes;
import com.shotaarakawa.voxrange.data.Settings;

/**
 * カラオケのキー提案: 曲の最低音・最高音(「曲名 音域」で検索すると mid1G〜hiC のように載っている)を入れると、
 * 自分の音域に収まるキーと、-7〜+7 それぞれの歌いやすさを出す。
 */
public class KeyActivity extends Activity {
    private Settings settings;
    private EditText songLow, songHigh;
    private TextView myRange, resultTitle, resultDetail, error;
    private LinearLayout table;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_key);
        SystemBars.pad(findViewById(R.id.root));
        settings = new Settings(this);
        myRange = findViewById(R.id.my_range);
        songLow = findViewById(R.id.song_low);
        songHigh = findViewById(R.id.song_high);
        resultTitle = findViewById(R.id.result_title);
        resultDetail = findViewById(R.id.result_detail);
        error = findViewById(R.id.error);
        table = findViewById(R.id.key_table);

        songLow.setText(settings.songLowText());
        songHigh.setText(settings.songHighText());
        findViewById(R.id.song_low_minus).setOnClickListener(v -> step(songLow, -1));
        findViewById(R.id.song_low_plus).setOnClickListener(v -> step(songLow, +1));
        findViewById(R.id.song_high_minus).setOnClickListener(v -> step(songHigh, -1));
        findViewById(R.id.song_high_plus).setOnClickListener(v -> step(songHigh, +1));
        findViewById(R.id.calc).setOnClickListener(v -> {
            hideKeyboard(v);
            calculate();
        });
        findViewById(R.id.back).setOnClickListener(v -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (settings.hasMyRange()) {
            myRange.setText(Texts.range(this, settings.myLow(), settings.myHigh()));
            if (Notes.parse(songLow.getText().toString()) >= 0) calculate();
        } else {
            myRange.setText(R.string.measure_first);
        }
    }

    /** 半音ずつ上下。空欄なら自分の音域の端から始める。 */
    private void step(EditText field, int delta) {
        int m = Notes.parse(field.getText().toString());
        if (m < 0) m = settings.hasMyRange() ? (field == songLow ? settings.myLow() : settings.myHigh()) : 60;
        else m += delta;
        m = Math.max(21, Math.min(104, m));
        field.setText(Notes.karaoke(m));
    }

    private void calculate() {
        error.setVisibility(View.GONE);
        if (!settings.hasMyRange()) {
            showError(R.string.measure_first);
            return;
        }
        int lo = Notes.parse(songLow.getText().toString());
        int hi = Notes.parse(songHigh.getText().toString());
        if (lo < 0 || hi < 0) {
            showError(R.string.note_parse_error);
            return;
        }
        if (lo > hi) {
            int t = lo;
            lo = hi;
            hi = t;
        }
        settings.setSongText(Notes.karaoke(lo), Notes.karaoke(hi));
        songLow.setText(Notes.karaoke(lo));
        songHigh.setText(Notes.karaoke(hi));

        int myLo = settings.myLow(), myHi = settings.myHigh();
        KeySuggester.Option best = KeySuggester.best(myLo, myHi, lo, hi);
        resultTitle.setText(getString(R.string.result_title_format, Texts.suggestion(this, best)));
        resultTitle.setTextColor(Texts.fitColor(this, best.fit()));
        resultDetail.setText(getString(R.string.result_detail_format,
                Notes.karaoke(best.songLow), Notes.karaoke(best.songHigh),
                Texts.fit(this, best.fit()), best.roomLow, best.roomHigh));

        table.removeAllViews();
        LayoutInflater inf = LayoutInflater.from(this);
        for (KeySuggester.Option o : KeySuggester.table(myLo, myHi, lo, hi, best.octave)) {
            View row = inf.inflate(R.layout.item_key_row, table, false);
            ((TextView) row.findViewById(R.id.key_label)).setText(Texts.key(this, o.keyShift));
            ((TextView) row.findViewById(R.id.key_range)).setText(
                    Notes.karaoke(o.songLow) + " – " + Notes.karaoke(o.songHigh));
            TextView fit = row.findViewById(R.id.key_fit);
            fit.setText(Texts.fit(this, o.fit()));
            fit.setTextColor(Texts.fitColor(this, o.fit()));
            if (o.keyShift == best.keyShift) row.setBackgroundResource(R.drawable.bg_card);
            table.addView(row);
        }
    }

    private void showError(int res) {
        error.setText(res);
        error.setVisibility(View.VISIBLE);
        resultTitle.setText("");
        resultDetail.setText("");
        table.removeAllViews();
    }

    private void hideKeyboard(View v) {
        InputMethodManager imm = getSystemService(InputMethodManager.class);
        if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }
}
