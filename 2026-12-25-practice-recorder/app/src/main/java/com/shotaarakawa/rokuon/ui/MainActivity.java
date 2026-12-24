package com.shotaarakawa.rokuon.ui;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.rokuon.audio.ClickPlayer;
import com.shotaarakawa.rokuon.audio.Player;
import com.shotaarakawa.rokuon.audio.Recorder;
import com.shotaarakawa.rokuon.core.CountIn;
import com.shotaarakawa.rokuon.core.Format;
import com.shotaarakawa.rokuon.core.Level;
import com.shotaarakawa.rokuon.core.Plan;
import com.shotaarakawa.rokuon.core.Stats;
import com.shotaarakawa.rokuon.core.Take;
import com.shotaarakawa.rokuon.core.TakeList;
import com.shotaarakawa.rokuon.core.Wav;
import com.shotaarakawa.rokuon.core.Waveform;
import com.shotaarakawa.rokuon.data.Prefs;
import com.shotaarakawa.rokuon.data.TakeRepo;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 1 画面アプリ: 上に大きな録音ボタンとレベルメーター、下に日付ごとのテイク一覧、テイクを選ぶと再生パネル。
 * 「押す → 弾く/歌う → 止める」だけで、無音カット済みのテイクが曲名・番号付きで並ぶ。
 */
public final class MainActivity extends Activity {
    private static final int REQ_MIC = 1;
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("H:mm");

    private Prefs prefs;
    private TakeRepo repo;
    private final Recorder recorder = new Recorder();
    private final ClickPlayer clicks = new ClickPlayer();
    private final Player player = new Player();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    // 録音まわり
    private TextView stats, elapsed, advice;
    private Button songBtn, recBtn, countBtn;
    private LevelMeterView meter;
    private boolean counting;
    private long lastLevelMs;
    private File recordingFile;
    private LocalDateTime recordingAt;
    private String recordingSong;

    // 一覧
    private LinearLayout listBox;
    private Button filterBtn;
    /** 0 = すべて / 1 = ★のみ / 2 = この曲だけ */
    private int filter;

    // 再生パネル
    private LinearLayout panel;
    private TextView panelTitle, panelInfo, abLabel;
    private WaveformView wave;
    private Button playBtn, compareBtn;
    private final Button[] starBtns = new Button[3];
    private Take selected, compareWith;
    private boolean onB;
    private float[] peaksA, peaksB;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (player.duration() > 0) wave.setProgress(player.position() / (float) player.duration());
            playBtn.setText(player.isPlaying() ? "一時停止" : "▶ 再生");
            if (player.isPlaying()) main.postDelayed(this, 50);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        repo = new TakeRepo(this);
        setContentView(build());
        player.setListener(() -> { player.seek(0); tick(); });
        refresh();
    }

    // ================= 画面の組み立て =================

    private View build() {
        LinearLayout root = Ui.screen(this);

        LinearLayout top = Ui.horizontal(this);
        TextView title = Ui.bold(this, "練習ロクオン", 24, Ui.TEXT);
        top.addView(title, Ui.weight(1));
        Button settings = Ui.secondary(this, "設定");
        settings.setOnClickListener(v -> showSettings());
        top.addView(settings);
        root.addView(top);

        stats = Ui.text(this, "", 14, Ui.MUTED);
        root.addView(stats, Ui.margins(Ui.fill(this, 0), this, 0, 4, 0, 8));

        songBtn = Ui.secondary(this, "");
        songBtn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        songBtn.setOnClickListener(v -> showSongDialog());
        root.addView(songBtn, Ui.fill(this, 48));

        meter = new LevelMeterView(this);
        root.addView(meter, Ui.margins(Ui.fill(this, 22), this, 0, 12, 0, 4));
        advice = Ui.text(this, "録音レベル: 押すと表示", 13, Ui.MUTED);
        root.addView(advice);

        LinearLayout recRow = Ui.horizontal(this);
        recRow.setGravity(Gravity.CENTER_VERTICAL);
        recBtn = new Button(this);
        recBtn.setAllCaps(false);
        recBtn.setTextSize(18);
        recBtn.setTextColor(Ui.TEXT);
        recBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        recBtn.setStateListAnimator(null);
        recBtn.setOnClickListener(v -> onRecClick());
        int size = Ui.dp(this, 112);
        recRow.addView(recBtn, new LinearLayout.LayoutParams(size, size));
        LinearLayout recSide = Ui.vertical(this);
        elapsed = Ui.bold(this, "0:00.0", 34, Ui.TEXT);
        recSide.addView(elapsed);
        countBtn = Ui.secondary(this, "");
        countBtn.setOnClickListener(v -> cycleCountIn());
        recSide.addView(countBtn, Ui.margins(Ui.fill(this, 44), this, 0, 6, 0, 0));
        LinearLayout.LayoutParams sideLp = Ui.weight(1);
        sideLp.setMargins(Ui.dp(this, 16), 0, 0, 0);
        recRow.addView(recSide, sideLp);
        root.addView(recRow, Ui.margins(Ui.fill(this, 0), this, 0, 10, 0, 10));

        LinearLayout listHead = Ui.horizontal(this);
        listHead.addView(Ui.bold(this, "テイク", 18, Ui.TEXT), Ui.weight(1));
        filterBtn = Ui.secondary(this, "");
        filterBtn.setOnClickListener(v -> { filter = (filter + 1) % 3; refresh(); });
        listHead.addView(filterBtn);
        root.addView(listHead);

        ScrollView scroll = new ScrollView(this);
        listBox = Ui.vertical(this);
        scroll.addView(listBox);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        root.addView(buildPanel());
        FrameLayout frame = new FrameLayout(this);
        frame.addView(root);
        updateRecButton();
        return frame;
    }

    private View buildPanel() {
        panel = Ui.vertical(this);
        panel.setBackground(Ui.rounded(this, Ui.LINE, 16));
        int p = Ui.dp(this, 12);
        panel.setPadding(p, p, p, p);
        panel.setVisibility(View.GONE);

        LinearLayout head = Ui.horizontal(this);
        panelTitle = Ui.bold(this, "", 18, Ui.TEXT);
        panelTitle.setSingleLine(true);
        head.addView(panelTitle, Ui.weight(1));
        Button close = Ui.secondary(this, "×");
        close.setOnClickListener(v -> closePanel());
        head.addView(close, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 40)));
        panel.addView(head);
        panelInfo = Ui.text(this, "", 13, Ui.MUTED);
        panel.addView(panelInfo);

        wave = new WaveformView(this);
        wave.setSeekListener(f -> { player.seek((int) (f * player.duration())); tick(); });
        panel.addView(wave, Ui.margins(Ui.fill(this, 64), this, 0, 8, 0, 4));
        abLabel = Ui.text(this, "", 13, Ui.ACCENT);
        abLabel.setVisibility(View.GONE);
        panel.addView(abLabel);

        LinearLayout ctl = Ui.horizontal(this);
        Button back = Ui.secondary(this, "−5秒");
        back.setOnClickListener(v -> { player.skip(-5000); tick(); });
        ctl.addView(back, Ui.margins(Ui.weight(1), this, 0, 6, 4, 0));
        playBtn = Ui.primary(this, "▶ 再生");
        playBtn.setOnClickListener(v -> { player.toggle(); tick(); });
        ctl.addView(playBtn, Ui.margins(Ui.weight(1.4f), this, 4, 6, 4, 0));
        compareBtn = Ui.secondary(this, "A/B");
        compareBtn.setOnClickListener(v -> toggleCompare());
        ctl.addView(compareBtn, Ui.margins(Ui.weight(1), this, 4, 6, 0, 0));
        panel.addView(ctl, Ui.fill(this, 0));

        LinearLayout row = Ui.horizontal(this);
        for (int i = 0; i < 3; i++) {
            final int n = i + 1;
            starBtns[i] = Ui.secondary(this, "☆");
            starBtns[i].setTextSize(20);
            starBtns[i].setOnClickListener(v -> {
                if (selected == null) return;
                selected.tapStar(n);
                repo.save();
                updatePanel();
                refresh();
            });
            row.addView(starBtns[i], Ui.margins(Ui.weight(1), this, 0, 8, 4, 0));
        }
        Button edit = Ui.secondary(this, "名前・メモ");
        edit.setOnClickListener(v -> showEditDialog());
        row.addView(edit, Ui.margins(Ui.weight(2.2f), this, 4, 8, 4, 0));
        Button share = Ui.secondary(this, "共有");
        share.setOnClickListener(v -> share());
        row.addView(share, Ui.margins(Ui.weight(1.4f), this, 4, 8, 4, 0));
        Button del = Ui.button(this, "削除", Ui.CARD, Ui.DANGER);
        del.setOnClickListener(v -> confirmDelete(selected));
        row.addView(del, Ui.margins(Ui.weight(1.4f), this, 4, 8, 0, 0));
        panel.addView(row);
        return panel;
    }

    // ================= 表示の更新 =================

    private void refresh() {
        TakeList list = repo.list();
        LocalDate today = LocalDate.now();
        stats.setText(Stats.summary(list.all(), today));
        String song = prefs.song();
        songBtn.setText(song.isEmpty() ? "曲: (なし) ― タップで曲名を付ける" : "曲: " + song);
        int beats = prefs.countInBeats();
        countBtn.setText(beats == 0 ? "カウント: なし" : "カウント: " + beats + "拍・" + prefs.countInBpm() + "BPM");
        filterBtn.setText(filter == 0 ? "すべて ▼" : filter == 1 ? "★のみ ▼" : "この曲だけ ▼");

        listBox.removeAllViews();
        List<Take> shown = list.filter(filter == 2 ? (song.isEmpty() ? null : song) : null, filter == 1);
        if (shown.isEmpty()) {
            TextView empty = Ui.text(this, list.size() == 0
                    ? "まだテイクがありません。\n赤いボタンを押して、弾く/歌う → もう一度押して止める。\n頭と終わりの無音は自動で切ります。"
                    : "この条件のテイクはありません", 15, Ui.MUTED);
            empty.setPadding(0, Ui.dp(this, 16), 0, 0);
            listBox.addView(empty);
            return;
        }
        for (Map.Entry<LocalDate, List<Take>> e : TakeList.byDay(shown).entrySet()) {
            long total = 0;
            for (Take t : e.getValue()) total += t.durationMs;
            TextView h = Ui.bold(this, Format.dayHeader(e.getKey(), today) + "  " + e.getValue().size() + " テイク・"
                    + Format.minutes(total), 14, Ui.MUTED);
            h.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 4));
            listBox.addView(h);
            for (Take t : e.getValue()) listBox.addView(row(t));
        }
    }

    private View row(Take t) {
        LinearLayout r = Ui.horizontal(this);
        r.setBackground(Ui.rounded(this, t == selected ? Ui.LINE : Ui.CARD, 12));
        int p = Ui.dp(this, 10);
        r.setPadding(p, p, p, p);
        LinearLayout texts = Ui.vertical(this);
        TextView name = Ui.bold(this, t.title, 16, Ui.TEXT);
        name.setSingleLine(true);
        texts.addView(name);
        String info = Format.duration(t.durationMs) + " ・ " + t.createdAt.format(HM)
                + (t.stars > 0 ? " ・ " + t.starsLabel() : "")
                + (t.memo.isEmpty() ? "" : " ・ " + t.memo.split("\n")[0]);
        TextView sub = Ui.text(this, info, 13, t.stars > 0 ? Ui.ACCENT : Ui.MUTED);
        sub.setSingleLine(true);
        texts.addView(sub);
        r.addView(texts, Ui.weight(1));
        Button play = Ui.secondary(this, "▶");
        play.setOnClickListener(v -> { select(t); player.toggle(); tick(); });
        r.addView(play, new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 44)));
        r.setOnClickListener(v -> select(t));
        r.setOnLongClickListener(v -> { confirmDelete(t); return true; });
        LinearLayout.LayoutParams lp = Ui.fill(this, 0);
        lp.setMargins(0, 0, 0, Ui.dp(this, 6));
        r.setLayoutParams(lp);
        return r;
    }

    private void updateRecButton() {
        boolean rec = recorder.isRunning();
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(rec || counting ? Ui.CARD : Ui.REC);
        g.setStroke(Ui.dp(this, 4), Ui.REC);
        recBtn.setBackground(g);
        recBtn.setText(rec ? "■ 止める" : counting ? "やめる" : "● 録音");
        recBtn.setTextColor(rec || counting ? Ui.REC : Ui.TEXT);
        countBtn.setEnabled(!rec && !counting);
        songBtn.setEnabled(!rec && !counting);
    }

    // ================= 録音 =================

    private void onRecClick() {
        if (recorder.isRunning()) { recorder.stop(); return; }
        if (counting) { cancelCountIn(); return; }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        beginRecord();
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code != REQ_MIC) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) beginRecord();
        else Ui.dialog(this).setTitle("マイクが必要です")
                .setMessage("練習を録音するためにマイクを使います。録音はこの端末の中だけに保存され、どこにも送信しません。\n\n「設定 → アプリ → 練習ロクオン → 権限」からマイクを許可できます。")
                .setPositiveButton("OK", null).show();
    }

    private void beginRecord() {
        boolean pro = Monetization.isPro(this);
        if (!Plan.canAddTake(repo.list().size(), pro)) {
            Monetization.showProDialog(this, "無料版で残せるテイクは " + Plan.FREE_TAKES + " 個までです。いらないテイクを長押しで削除するか、Pro 版で無制限にできます。");
            return;
        }
        player.pause();
        int beats = prefs.countInBeats();
        if (beats <= 0) { startRecorder(); return; }
        counting = true;
        updateRecButton();
        int bpm = prefs.countInBpm();
        long beatMs = CountIn.beatMs(bpm);
        clicks.play(bpm, beats);
        for (int i = 0; i < beats; i++) {
            final int left = beats - i;
            main.postDelayed(() -> { if (counting) elapsed.setText("カウント " + left); }, beatMs * i);
        }
        main.postDelayed(countInDone, beatMs * beats);
    }

    private final Runnable countInDone = () -> {
        if (!counting) return;
        counting = false;
        startRecorder();
    };

    private void cancelCountIn() {
        counting = false;
        main.removeCallbacksAndMessages(null);
        clicks.stop();
        elapsed.setText("0:00.0");
        updateRecButton();
    }

    private void startRecorder() {
        recordingAt = LocalDateTime.now().withNano(0);
        recordingSong = prefs.song();
        recordingFile = new File(repo.dir(), Format.fileName(recordingAt));
        meter.reset();
        lastLevelMs = 0;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        recorder.start(recordingFile, Recorder.audioSource(am), Plan.maxRecordMs(Monetization.isPro(this)), new Recorder.Listener() {
            @Override public void onLevel(double peakDb, boolean clipped, long ms) {
                meter.push(peakDb, clipped, Math.max(1, ms - lastLevelMs));
                lastLevelMs = ms;
                elapsed.setText(Format.elapsed(ms));
                advice.setText("録音レベル: " + Level.advice(meter.holdDb(), meter.clipLit()));
                advice.setTextColor(meter.clipLit() ? Ui.REC : meter.holdDb() < -30 ? Ui.ACCENT : Ui.OK);
            }

            @Override public void onStopped(File file, long ms, boolean reachedLimit) {
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                updateRecButton();
                if (reachedLimit) Toast.makeText(MainActivity.this, "1 テイクの上限(" + Format.minutes(ms) + ")に達したので保存しました", Toast.LENGTH_LONG).show();
                save(file);
            }

            @Override public void onError(String message) {
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                updateRecButton();
                Ui.dialog(MainActivity.this).setTitle("録音できませんでした").setMessage(message).setPositiveButton("OK", null).show();
            }
        });
        updateRecButton();
    }

    private void save(File file) {
        elapsed.setText("保存中…");
        TakeList list = repo.list();
        int n = list.nextNumber(recordingAt.toLocalDate(), recordingSong);
        Take draft = new Take(file.getName(), Format.defaultTitle(recordingSong, recordingAt, n), recordingSong, recordingAt, 0, 0, "");
        boolean trim = prefs.autoTrim();
        io.execute(() -> {
            Take t;
            String err = null;
            try { t = repo.finish(file, draft, trim); } catch (IOException e) { t = null; err = e.getMessage(); }
            Take done = t;
            String error = err;
            main.post(() -> {
                elapsed.setText(done == null ? "0:00.0" : Format.elapsed(done.durationMs));
                if (error != null) Toast.makeText(this, "保存に失敗: " + error, Toast.LENGTH_LONG).show();
                else if (done == null) Toast.makeText(this, "短すぎる(または無音)ので保存しませんでした", Toast.LENGTH_SHORT).show();
                refresh();
                if (done != null) select(done);
            });
        });
    }

    private void cycleCountIn() {
        int[] opts = {0, 4, 8, 2};
        int cur = prefs.countInBeats(), next = 0;
        for (int i = 0; i < opts.length; i++) if (opts[i] == cur) next = opts[(i + 1) % opts.length];
        prefs.setCountInBeats(next);
        refresh();
    }

    // ================= 再生パネル =================

    private void select(Take t) {
        if (recorder.isRunning() || counting) return;
        selected = t;
        onB = false;
        TakeList list = repo.list();
        compareWith = t.song.isEmpty() ? null : list.previousOfSameSong(t);
        peaksA = null;
        peaksB = null;
        try {
            player.open(repo.fileOf(t));
        } catch (IOException e) {
            Toast.makeText(this, "再生できません: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        panel.setVisibility(View.VISIBLE);
        wave.setPeaks(null);
        wave.setProgress(0);
        loadPeaks(t, true);
        if (compareWith != null) loadPeaks(compareWith, false);
        updatePanel();
        refresh();
    }

    private void loadPeaks(Take t, boolean a) {
        File f = repo.fileOf(t);
        wave.post(() -> {
            int cols = wave.columns();
            io.execute(() -> {
                float[] p;
                try { p = Waveform.normalized(Waveform.peaks(Wav.readMono16(f), cols)); } catch (IOException e) { p = new float[0]; }
                float[] done = p;
                main.post(() -> {
                    if (selected == null) return;
                    if (a && t == selected) peaksA = done;
                    else if (!a && t == compareWith) peaksB = done;
                    wave.setPeaks(onB ? peaksB : peaksA);
                });
            });
        });
    }

    private void updatePanel() {
        if (selected == null) return;
        Take cur = onB && compareWith != null ? compareWith : selected;
        panelTitle.setText(cur.title);
        panelInfo.setText(Format.dayHeader(cur.day(), LocalDate.now()) + " " + cur.createdAt.format(HM) + " ・ "
                + Format.duration(cur.durationMs) + (cur.song.isEmpty() ? "" : " ・ 曲: " + cur.song));
        for (int i = 0; i < 3; i++) {
            boolean on = i < selected.stars;
            starBtns[i].setText(on ? "★" : "☆");
            starBtns[i].setTextColor(on ? Ui.ACCENT : Ui.MUTED);
        }
        compareBtn.setEnabled(compareWith != null);
        compareBtn.setText(compareWith == null ? "A/B" : onB ? "A に戻す" : "前と比較");
        abLabel.setVisibility(compareWith == null ? View.GONE : View.VISIBLE);
        if (compareWith != null)
            abLabel.setText(onB ? "B: " + compareWith.title + " を再生中(同じ位置)" : "A: このテイク(「前と比較」で " + compareWith.title + " へ)");
        tick();
    }

    private void toggleCompare() {
        if (selected == null || compareWith == null) return;
        if (!Plan.canCompare(Monetization.isPro(this))) {
            Monetization.showProDialog(this, "同じ曲の前のテイクと、同じ位置のまま切り替えて聴き比べる機能は Pro 版です。");
            return;
        }
        onB = !onB;
        try {
            player.switchTo(repo.fileOf(onB ? compareWith : selected));
        } catch (IOException e) {
            onB = !onB;
            Toast.makeText(this, "切り替えられません: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
        wave.setPeaks(onB ? peaksB : peaksA);
        updatePanel();
    }

    private void tick() {
        main.removeCallbacks(ticker);
        ticker.run();
    }

    private void closePanel() {
        player.release();
        selected = null;
        compareWith = null;
        panel.setVisibility(View.GONE);
        refresh();
    }

    private void share() {
        if (selected == null) return;
        Take t = onB && compareWith != null ? compareWith : selected;
        Uri uri = ShareProvider.uriFor(t.file, Format.shareName(t.title));
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("audio/wav");
        send.putExtra(Intent.EXTRA_STREAM, uri);
        send.putExtra(Intent.EXTRA_TEXT, t.title + "(" + Format.duration(t.durationMs) + ")");
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(send, "テイクを送る"));
    }

    private void showEditDialog() {
        if (selected == null) return;
        Take t = selected;
        LinearLayout box = Ui.dialogBox(this);
        EditText name = Ui.dialogInput(this, "名前", false);
        name.setText(t.title);
        box.addView(name);
        EditText song = Ui.dialogInput(this, "曲名(同じ曲のテイクで聴き比べできます)", false);
        song.setText(t.song);
        box.addView(song);
        EditText memo = Ui.dialogInput(this, "メモ(例: サビのピッチ甘い)", false);
        memo.setSingleLine(false);
        memo.setMinLines(2);
        memo.setText(t.memo);
        box.addView(memo);
        Ui.dialog(this).setTitle("テイクの名前・メモ").setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (!n.isEmpty()) t.title = n;
                    t.song = song.getText().toString().trim();
                    t.memo = memo.getText().toString().trim();
                    repo.save();
                    select(t);
                })
                .setNegativeButton("キャンセル", null).show();
    }

    private void confirmDelete(Take t) {
        if (t == null || recorder.isRunning()) return;
        Ui.dialog(this).setTitle("「" + t.title + "」を削除しますか?").setMessage("音声ファイルも消えます。元に戻せません。")
                .setPositiveButton("削除", (d, w) -> {
                    if (t == selected || t == compareWith) closePanel();
                    repo.delete(t);
                    refresh();
                })
                .setNegativeButton("キャンセル", null).show();
    }

    // ================= ダイアログ =================

    private void showSongDialog() {
        LinearLayout box = Ui.dialogBox(this);
        EditText in = Ui.dialogInput(this, "いま練習している曲(例: マリーゴールド)", false);
        in.setText(prefs.song());
        box.addView(in);
        android.app.AlertDialog[] dlg = new android.app.AlertDialog[1];
        List<String> songs = repo.list().songs();
        if (!songs.isEmpty()) {
            TextView h = Ui.text(this, "最近の曲", 13, android.graphics.Color.GRAY);
            h.setPadding(0, Ui.dp(this, 8), 0, 0);
            box.addView(h);
            for (int i = 0; i < Math.min(6, songs.size()); i++) {
                String s = songs.get(i);
                Button b = Ui.button(this, s, android.graphics.Color.parseColor("#ECEEF2"), android.graphics.Color.BLACK);
                b.setOnClickListener(v -> { prefs.setSong(s); refresh(); if (dlg[0] != null) dlg[0].dismiss(); });
                box.addView(b, Ui.margins(Ui.fill(this, 44), this, 0, 4, 0, 0));
            }
        }
        dlg[0] = Ui.dialog(this).setTitle("曲名").setView(box)
                .setPositiveButton("決定", (d, w) -> { prefs.setSong(in.getText().toString()); refresh(); })
                .setNeutralButton("曲名なし", (d, w) -> { prefs.setSong(""); refresh(); })
                .setNegativeButton("キャンセル", null).show();
    }

    private void showSettings() {
        LinearLayout box = Ui.dialogBox(this);
        CheckBox trim = new CheckBox(this);
        trim.setText("頭と終わりの無音を自動で切る");
        trim.setTextColor(android.graphics.Color.BLACK);
        trim.setChecked(prefs.autoTrim());
        box.addView(trim);
        TextView l = Ui.text(this, "カウントのテンポ(BPM・" + CountIn.MIN_BPM + "〜" + CountIn.MAX_BPM + ")", 14, android.graphics.Color.DKGRAY);
        l.setPadding(0, Ui.dp(this, 12), 0, 0);
        box.addView(l);
        EditText bpm = Ui.dialogInput(this, "100", true);
        bpm.setText(String.valueOf(prefs.countInBpm()));
        box.addView(bpm);
        TextView about = Ui.text(this, "録音は 44.1kHz/16bit の WAV で、この端末の中だけに保存します(通信しません)。"
                + "アプリを消すとテイクも消えるので、残したいものは「共有」でドライブ等に送ってください。\n\n"
                + (Monetization.BILLING_ENABLED ? "" : "いまは全機能を無料で使えます。"), 13, android.graphics.Color.DKGRAY);
        about.setPadding(0, Ui.dp(this, 12), 0, 0);
        box.addView(about);
        Ui.dialog(this).setTitle("設定").setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    prefs.setAutoTrim(trim.isChecked());
                    try { prefs.setCountInBpm(CountIn.clampBpm(Integer.parseInt(bpm.getText().toString().trim()))); }
                    catch (NumberFormatException ignored) { }
                    refresh();
                })
                .setNegativeButton("キャンセル", null).show();
    }

    // ================= ライフサイクル =================

    @Override protected void onStop() {
        super.onStop();
        // 画面を離れたら録音を止めて保存する(バックグラウンド録音は v0.2 で前面サービスにする)
        if (counting) cancelCountIn();
        if (recorder.isRunning()) recorder.stop();
        player.pause();
        tick();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        recorder.stop();
        clicks.stop();
        player.release();
        io.shutdown();
    }
}
