package com.shotaarakawa.mimicopi.ui;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.mimicopi.audio.PeakLoader;
import com.shotaarakawa.mimicopi.audio.Player;
import com.shotaarakawa.mimicopi.core.Bookmark;
import com.shotaarakawa.mimicopi.core.KeyName;
import com.shotaarakawa.mimicopi.core.Loop;
import com.shotaarakawa.mimicopi.core.Plan;
import com.shotaarakawa.mimicopi.core.Recents;
import com.shotaarakawa.mimicopi.core.Seek;
import com.shotaarakawa.mimicopi.core.SongState;
import com.shotaarakawa.mimicopi.core.SpeedTrainer;
import com.shotaarakawa.mimicopi.core.Tempo;
import com.shotaarakawa.mimicopi.core.TimeFormat;
import com.shotaarakawa.mimicopi.data.Settings;
import com.shotaarakawa.mimicopi.data.Store;

import java.util.List;
import java.util.Locale;

/** 再生画面。上は波形と大きな再生ボタン(固定)、下に速度・キー・ループ・ブックマーク(スクロール)。 */
public final class PlayerActivity extends Activity implements Player.Listener {
    static final String EXTRA_TITLE = "title";
    private static final long TICK_MS = 33;
    /** A に戻した直後は位置がまだ古い値を返す端末があるので、二重ジャンプを防ぐ */
    private static final long JUMP_GUARD_MS = 250;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Player player;
    private Store store;
    private Settings settings;
    private String uriString;
    private Uri uri;
    private String title;
    private SongState st;
    private PeakLoader peakLoader;

    private SpeedTrainer trainer;
    private int loopCount;
    private long lastJumpAt;
    private boolean waitingGap;
    private boolean zoom;

    private WaveformView wave;
    private TextView timeText, sectionText, loopInfo, speedText, keyText, trainerInfo;
    private Button playBtn, backBtn, aBtn, bBtn, loopBtn, zoomBtn;
    private CheckBox trainerBox;
    private LinearLayout bookmarkList;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            onTick();
            if (player != null && player.isPlaying()) handler.postDelayed(this, TICK_MS);
        }
    };

    private final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            // イヤホンが抜けたら止める(スピーカーから急に鳴らさない)
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(i.getAction())) pausePlayback();
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        settings = new Settings(this);
        uri = incomingUri(getIntent());
        if (uri == null) { finish(); return; }
        uriString = uri.toString();
        title = getIntent().getStringExtra(EXTRA_TITLE);
        if (title == null || title.isEmpty()) title = Recents.titleFromFileName(queryName(uri));
        st = store.load(uriString);

        buildUi();
        refreshAll();

        player = new Player(this, this);
        player.setOnFocusLost(this::refreshPlayButton);
        player.open(uri);

        float[] cached = store.loadPeaks(uriString);
        if (cached != null) {
            wave.setPeaks(cached);
        } else {
            peakLoader = new PeakLoader();
            peakLoader.start(this, uri, new PeakLoader.Callback() {
                @Override public void onPeaks(float[] bins) {
                    wave.setPeaks(bins);
                    store.savePeaks(uriString, bins);
                }

                @Override public void onFailed() {
                    wave.setMessage("この形式は波形を表示できません(再生はできます)");
                }
            });
        }
        registerReceiver(noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
    }

    // ---------------- 画面 ----------------

    private void buildUi() {
        LinearLayout root = Ui.vertical(this);
        root.setBackgroundColor(Ui.BG);

        // ---- 上: 固定エリア ----
        LinearLayout top = Ui.vertical(this);
        int p = Ui.dp(this, 12);
        top.setPadding(p, p, p, Ui.dp(this, 6));

        LinearLayout titleRow = Ui.horizontal(this);
        Button close = Ui.secondary(this, "←");
        close.setOnClickListener(v -> finish());
        close.setContentDescription("曲一覧に戻る");
        titleRow.addView(close, new LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 44)));
        TextView t = Ui.bold(this, title, 17, Ui.TEXT);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(Ui.dp(this, 10), 0, 0, 0);
        titleRow.addView(t, Ui.weight(1));
        Button info = Ui.secondary(this, "キー/BPM");
        info.setTextSize(13);
        info.setOnClickListener(v -> editSongInfo());
        titleRow.addView(info, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44)));
        top.addView(titleRow);

        wave = new WaveformView(this);
        wave.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        wave.setOnSeek((ms, finished) -> {
            timeText.setText(timeLabel(ms));
            if (finished) seekTo(ms);
        });
        top.addView(wave, Ui.margins(Ui.fill(this, 120), this, 0, 10, 0, 4));

        LinearLayout timeRow = Ui.horizontal(this);
        timeText = Ui.bold(this, "0:00.0", 20, Ui.TEXT);
        timeRow.addView(timeText, Ui.weight(1));
        sectionText = Ui.text(this, "", 14, Ui.LOOP);
        sectionText.setPadding(0, 0, Ui.dp(this, 8), 0);
        timeRow.addView(sectionText);
        zoomBtn = Ui.secondary(this, "区間を拡大");
        zoomBtn.setTextSize(13);
        zoomBtn.setOnClickListener(v -> {
            zoom = !zoom && wave.canZoom();
            wave.setZoom(zoom);
            refreshLoop();
        });
        timeRow.addView(zoomBtn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40)));
        top.addView(timeRow);

        // 再生操作: 頭へ / ◀ n秒(大) / 再生(大) / 5秒 ▶
        LinearLayout transport = Ui.horizontal(this);
        Button home = Ui.secondary(this, "|◀");
        home.setTextSize(18);
        home.setContentDescription("ループの頭(または曲の頭)へ");
        home.setOnClickListener(v -> seekTo(st.loop.enabled ? st.loop.a : 0));
        transport.addView(home, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 64), 0.8f), this, 0, 8, 4, 0));
        backBtn = Ui.button(this, "", Ui.LOOP, Ui.BG);
        backBtn.setTextSize(20);
        backBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        backBtn.setOnClickListener(v -> jumpBy(-Seek.backAmountMs(settings.backSeconds(), st.speed, settings.scaleBackWithSpeed())));
        transport.addView(backBtn, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 64), 1.5f), this, 4, 8, 4, 0));
        playBtn = Ui.primary(this, "▶ 再生");
        playBtn.setTextSize(22);
        playBtn.setOnClickListener(v -> togglePlay());
        transport.addView(playBtn, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 64), 1.5f), this, 4, 8, 4, 0));
        Button fwd = Ui.secondary(this, "5秒▶");
        fwd.setOnClickListener(v -> jumpBy(5_000));
        transport.addView(fwd, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 64), 0.9f), this, 4, 8, 0, 0));
        top.addView(transport);
        root.addView(top);

        // ---- 下: スクロール ----
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = Ui.vertical(this);
        body.setPadding(p, 0, p, Ui.dp(this, 24));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // A-B ループ
        body.addView(sectionTitle("A-B ループ"));
        LinearLayout abRow = Ui.horizontal(this);
        aBtn = Ui.secondary(this, "A");
        aBtn.setOnClickListener(v -> setA());
        abRow.addView(aBtn, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1), this, 0, 0, 4, 0));
        bBtn = Ui.secondary(this, "B");
        bBtn.setOnClickListener(v -> setB());
        abRow.addView(bBtn, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1), this, 4, 0, 4, 0));
        loopBtn = Ui.secondary(this, "ループ");
        loopBtn.setOnClickListener(v -> toggleLoop());
        loopBtn.setOnLongClickListener(v -> { clearLoop(); return true; });
        abRow.addView(loopBtn, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1), this, 4, 0, 0, 0));
        body.addView(abRow);

        LinearLayout nudge = Ui.horizontal(this);
        nudge.addView(small("A −0.1", v -> nudgeA(-Loop.NUDGE_MS)), Ui.weight(1));
        nudge.addView(small("A +0.1", v -> nudgeA(Loop.NUDGE_MS)), Ui.weight(1));
        nudge.addView(small("B −0.1", v -> nudgeB(-Loop.NUDGE_MS)), Ui.weight(1));
        nudge.addView(small("B +0.1", v -> nudgeB(Loop.NUDGE_MS)), Ui.weight(1));
        body.addView(nudge, Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 0));
        loopInfo = Ui.text(this, "", 13, Ui.MUTED);
        body.addView(loopInfo, Ui.margins(Ui.fill(this, 0), this, 2, 6, 0, 0));

        // 速度
        body.addView(sectionTitle("速度(音程はそのまま)"));
        LinearLayout speedRow = Ui.horizontal(this);
        speedRow.addView(small("−", v -> changeSpeed(-1)), new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 52)));
        speedText = Ui.bold(this, "", 22, Ui.TEXT);
        speedText.setGravity(Gravity.CENTER);
        speedRow.addView(speedText, Ui.weight(1));
        speedRow.addView(small("+", v -> changeSpeed(1)), new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 52)));
        body.addView(speedRow);
        LinearLayout presets = Ui.horizontal(this);
        for (float sp : Tempo.PRESETS) {
            presets.addView(small(Tempo.speedLabel(sp), v -> setSpeed(sp)), Ui.weight(1));
        }
        body.addView(presets, Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 0));

        LinearLayout trainerRow = Ui.horizontal(this);
        trainerBox = new CheckBox(this);
        trainerBox.setText("だんだん速く");
        trainerBox.setTextColor(Ui.TEXT);
        trainerBox.setTextSize(15);
        trainerBox.setOnClickListener(v -> setTrainerEnabled(trainerBox.isChecked()));
        trainerRow.addView(trainerBox, Ui.weight(1));
        trainerRow.addView(small("設定", v -> editTrainer()), new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 44)));
        body.addView(trainerRow, Ui.margins(Ui.fill(this, 0), this, 0, 8, 0, 0));
        trainerInfo = Ui.text(this, "", 13, Ui.MUTED);
        body.addView(trainerInfo);

        // キー
        body.addView(sectionTitle("キー(速さはそのまま)"));
        LinearLayout keyRow = Ui.horizontal(this);
        keyRow.addView(small("♭ −1", v -> changeKey(-1, 0)), new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 52)));
        keyText = Ui.bold(this, "", 20, Ui.TEXT);
        keyText.setGravity(Gravity.CENTER);
        keyRow.addView(keyText, Ui.weight(1));
        keyRow.addView(small("♯ +1", v -> changeKey(1, 0)), new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 52)));
        body.addView(keyRow);
        LinearLayout fine = Ui.horizontal(this);
        fine.addView(small("−5¢", v -> changeKey(0, -5)), Ui.weight(1));
        fine.addView(small("原曲キー", v -> resetKey()), Ui.weight(1.4f));
        fine.addView(small("+5¢", v -> changeKey(0, 5)), Ui.weight(1));
        body.addView(fine, Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 0));

        // ブックマーク
        body.addView(sectionTitle("区間ブックマーク"));
        bookmarkList = Ui.vertical(this);
        body.addView(bookmarkList);
        Button add = Ui.secondary(this, "+ いまのループ(または位置)を保存");
        add.setOnClickListener(v -> addBookmark());
        body.addView(add, Ui.margins(Ui.fill(this, 48), this, 0, 6, 0, 0));

        TextView help = Ui.text(this, "ヒント: 波形をタップ/なぞると移動。ループボタンの長押しで A-B を消去。"
                + "Bluetooth キーボード・ペダル: スペース=再生/停止、←/PageUp=戻す、→/PageDown=進む、A/B キー=A/B。", 12, Ui.MUTED);
        body.addView(help, Ui.margins(Ui.fill(this, 0), this, 0, 16, 0, 0));

        setContentView(root);
    }

    private TextView sectionTitle(String s) {
        TextView t = Ui.bold(this, s, 15, Ui.MUTED);
        t.setLayoutParams(Ui.margins(Ui.fill(this, 0), this, 0, 18, 0, 6));
        return t;
    }

    private Button small(String s, View.OnClickListener l) {
        Button b = Ui.secondary(this, s);
        b.setTextSize(14);
        b.setOnClickListener(l);
        b.setLayoutParams(Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1), this, 2, 0, 2, 0));
        return b;
    }

    private void refreshAll() {
        backBtn.setText(String.format(Locale.ROOT, "◀ %d秒", settings.backSeconds()));
        refreshLoop();
        refreshSpeed();
        refreshKey();
        refreshBookmarks();
        refreshTrainer();
        refreshPlayButton();
    }

    private void refreshPlayButton() {
        boolean playing = player != null && (player.isPlaying() || waitingGap);
        playBtn.setText(playing ? "II 停止" : "▶ 再生");
        playBtn.setContentDescription(playing ? "一時停止" : "再生");
        if (playing) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void refreshLoop() {
        Loop l = st.loop;
        aBtn.setText(l.hasA() ? "A " + TimeFormat.withTenths(l.a) : "A をここに");
        bBtn.setText(l.hasB() ? "B " + TimeFormat.withTenths(l.b) : "B をここに");
        loopBtn.setText(l.enabled ? "ループ ON" : "ループ OFF");
        loopBtn.setBackground(Ui.rounded(this, l.enabled ? Ui.LOOP : Ui.CARD, 10));
        loopBtn.setTextColor(l.enabled ? Ui.BG : Ui.TEXT);
        if (!l.isComplete() && zoom) { zoom = false; wave.setZoom(false); }
        zoomBtn.setText(zoom ? "全体を表示" : "区間を拡大");
        zoomBtn.setEnabled(l.isComplete());
        zoomBtn.setAlpha(l.isComplete() ? 1f : 0.4f);
        String s;
        if (l.isComplete()) {
            s = "区間 " + TimeFormat.withTenths(l.length());
            if (l.enabled && loopCount > 0) s += " ・ " + loopCount + " 回くり返し";
            int gap = settings.loopGapMs();
            if (gap > 0) s += " ・ 頭で " + (gap / 1000.0) + " 秒休む";
        } else if (l.hasA()) {
            s = "B を押すとループが始まります";
        } else {
            s = "A(始まり)と B(終わり)を再生しながら押すと、その間をくり返します";
        }
        loopInfo.setText(s);
        wave.setLoop(l);
    }

    private void refreshSpeed() {
        String s = Tempo.speedLabel(st.speed);
        if (st.originalBpm > 0) s += String.format(Locale.ROOT, "  ♩=%s", trim(Tempo.bpmAt(st.originalBpm, st.speed)));
        speedText.setText(s);
    }

    private void refreshKey() {
        String s = Tempo.keyLabel(st.semitones, st.cents);
        String k = KeyName.shifted(st.originalKey, st.semitones);
        if (k != null) s += "  (" + k + ")";
        keyText.setText(s);
    }

    private void refreshTrainer() {
        trainerBox.setChecked(trainer != null);
        if (trainer == null) {
            trainerInfo.setText(String.format(Locale.ROOT, "ループ %d 周ごとに %d%% ずつ上げて %d%% まで(開始 %d%%)",
                    settings.trainerLoops(), settings.trainerStepPct(), settings.trainerTargetPct(), settings.trainerStartPct()));
        } else if (trainer.reachedTarget()) {
            trainerInfo.setText("目標の " + Tempo.speedLabel(trainer.target) + " に到達!");
        } else {
            trainerInfo.setText("いま " + Tempo.speedLabel(trainer.currentSpeed()) + " ・ 目標 "
                    + Tempo.speedLabel(trainer.target) + " まであと " + trainer.loopsRemaining() + " 周");
        }
    }

    private void refreshBookmarks() {
        bookmarkList.removeAllViews();
        List<Bookmark> list = st.bookmarks();
        if (list.isEmpty()) {
            bookmarkList.addView(Ui.text(this, "「サビ」「ソロ」など練習したい区間を保存しておくと、ワンタップでループできます。", 13, Ui.MUTED));
        }
        for (int i = 0; i < list.size(); i++) {
            final int index = i;
            Bookmark bm = list.get(i);
            Button row = Ui.secondary(this, (bm.isRange() ? "● " : "○ ") + bm.label());
            row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
            row.setOnClickListener(v -> applyBookmark(bm));
            row.setOnLongClickListener(v -> { editBookmark(index); return true; });
            bookmarkList.addView(row, Ui.margins(Ui.fill(this, 48), this, 0, 3, 0, 3));
        }
        wave.setBookmarks(list);
    }

    private void onTick() {
        if (player == null || !player.isPrepared()) return;
        long pos = player.position();
        if (player.isPlaying() && st.loop.shouldJump(pos)
                && SystemClock.uptimeMillis() - lastJumpAt > JUMP_GUARD_MS) {
            onLoopWrap();
            pos = st.loop.a;
        }
        updatePosition(pos);
    }

    private void updatePosition(long pos) {
        wave.setPosition(pos);
        timeText.setText(timeLabel(pos));
        int bi = st.bookmarkAt(pos);
        sectionText.setText(bi >= 0 ? st.bookmarks().get(bi).name : "");
    }

    private String timeLabel(long pos) {
        long d = player == null ? 0 : player.duration();
        return TimeFormat.withTenths(pos) + (d > 0 ? " / " + TimeFormat.minSec(d) : "");
    }

    // ---------------- 再生操作 ----------------

    private void togglePlay() {
        if (player == null || !player.isPrepared()) return;
        if (player.isPlaying() || waitingGap) pausePlayback();
        else startPlayback();
    }

    private void startPlayback() {
        long pos = player.position();
        long start = st.loop.clampStart(pos);
        if (start != pos) player.seekTo(start);
        if (player.duration() > 0 && pos >= player.duration() - 50 && !st.loop.enabled) player.seekTo(0);
        applyParams();
        player.play();
        handler.removeCallbacks(tick);
        handler.post(tick);
        refreshPlayButton();
    }

    private void pausePlayback() {
        waitingGap = false;
        handler.removeCallbacks(resumeAfterGap);
        if (player != null) player.pause();
        handler.removeCallbacks(tick);
        onTick();
        refreshPlayButton();
        saveState();
    }

    private final Runnable resumeAfterGap = () -> {
        waitingGap = false;
        startPlayback();
    };

    private void onLoopWrap() {
        lastJumpAt = SystemClock.uptimeMillis();
        loopCount++;
        if (trainer != null) {
            float before = st.speed;
            st.speed = trainer.onLoopCompleted();
            if (st.speed != before) {
                applyParams();
                refreshSpeed();
                Toast.makeText(this, "速度 " + Tempo.speedLabel(st.speed), Toast.LENGTH_SHORT).show();
            }
            refreshTrainer();
        }
        int gap = settings.loopGapMs();
        if (gap > 0) {
            player.pause();
            player.seekTo(st.loop.a);
            waitingGap = true;
            handler.removeCallbacks(tick);
            handler.postDelayed(resumeAfterGap, gap);
        } else {
            player.seekTo(st.loop.a);
        }
        refreshLoop();
    }

    private void seekTo(long ms) {
        if (player == null || !player.isPrepared()) return;
        player.seekTo(ms);
        lastJumpAt = SystemClock.uptimeMillis();
        updatePosition(ms);
    }

    private void jumpBy(long delta) {
        if (player == null || !player.isPrepared()) return;
        seekTo(Seek.by(player.position(), delta, player.duration(), st.loop));
    }

    private void applyParams() {
        if (player != null) player.setParams(st.speed, Tempo.pitchFactor(st.semitones, st.cents));
    }

    // ---------------- ループ ----------------

    private void setA() {
        if (player == null || !player.isPrepared()) return;
        st.loop = st.loop.setA(player.position());
        loopCount = 0;
        refreshLoop();
        saveState();
    }

    private void setB() {
        if (player == null || !player.isPrepared()) return;
        Loop l = st.loop.setB(player.position(), player.duration());
        if (l == null) {
            Toast.makeText(this, "B は A より後ろで押してください", Toast.LENGTH_SHORT).show();
            return;
        }
        st.loop = l;
        loopCount = 0;
        if (trainer != null) trainer.reset();
        seekTo(l.a);
        refreshLoop();
        refreshTrainer();
        saveState();
    }

    private void toggleLoop() {
        if (!st.loop.isComplete()) {
            Toast.makeText(this, "先に A と B を押して区間を決めてください", Toast.LENGTH_SHORT).show();
            return;
        }
        st.loop = st.loop.toggle();
        loopCount = 0;
        if (!st.loop.enabled && trainer != null) setTrainerEnabled(false);
        refreshLoop();
        saveState();
    }

    private void clearLoop() {
        st.loop = Loop.NONE;
        loopCount = 0;
        if (trainer != null) setTrainerEnabled(false);
        refreshLoop();
        saveState();
        Toast.makeText(this, "A-B を消しました", Toast.LENGTH_SHORT).show();
    }

    private void nudgeA(long d) {
        st.loop = st.loop.nudgeA(d);
        refreshLoop();
        saveState();
    }

    private void nudgeB(long d) {
        st.loop = st.loop.nudgeB(d, player == null ? 0 : player.duration());
        refreshLoop();
        saveState();
    }

    // ---------------- 速度・キー ----------------

    private void changeSpeed(int steps) { setSpeed(Tempo.stepSpeed(st.speed, steps)); }

    private void setSpeed(float s) {
        if (trainer != null) setTrainerEnabled(false); // 手で変えたら「だんだん速く」は止める
        st.speed = Tempo.clampSpeed(s);
        applyParams();
        refreshSpeed();
        saveState();
    }

    private void changeKey(int semis, int cents) {
        if (cents != 0 && !Plan.canFineTune(Monetization.isPro(this))) {
            Monetization.showProDialog(this, "セント単位の微調整は Pro 版の機能です。");
            return;
        }
        st.semitones = Tempo.clampSemitones(st.semitones + semis);
        st.cents = Tempo.clampCents(st.cents + cents);
        applyParams();
        refreshKey();
        saveState();
    }

    private void resetKey() {
        st.semitones = 0;
        st.cents = 0;
        applyParams();
        refreshKey();
        saveState();
    }

    private void setTrainerEnabled(boolean on) {
        if (on) {
            if (!st.loop.isComplete()) {
                Toast.makeText(this, "先に A-B ループを作ってください(ループ 1 周ごとに速くなります)", Toast.LENGTH_LONG).show();
                trainerBox.setChecked(false);
                return;
            }
            trainer = new SpeedTrainer(settings.trainerStartPct() / 100f, settings.trainerTargetPct() / 100f,
                    settings.trainerStepPct() / 100f, settings.trainerLoops());
            if (!st.loop.enabled) st.loop = st.loop.toggle();
            st.speed = trainer.currentSpeed();
            loopCount = 0;
            applyParams();
            refreshSpeed();
            refreshLoop();
        } else {
            trainer = null;
        }
        refreshTrainer();
    }

    private void editTrainer() {
        LinearLayout box = Ui.dialogBox(this);
        EditText start = numberField(box, "開始の速度(%)", settings.trainerStartPct());
        EditText target = numberField(box, "目標の速度(%)", settings.trainerTargetPct());
        EditText step = numberField(box, "1回に上げる量(%)", settings.trainerStepPct());
        EditText loops = numberField(box, "何周ごとに上げるか", settings.trainerLoops());
        Ui.dialog(this).setTitle("だんだん速く").setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    int s = clampInt(start, 25, 150, 70), tg = clampInt(target, 25, 150, 100);
                    int sp = clampInt(step, 5, 50, 5), lp = clampInt(loops, 1, 20, 2);
                    settings.setTrainer(s, tg, sp, lp);
                    if (trainer != null) setTrainerEnabled(true);
                    else refreshTrainer();
                })
                .setNegativeButton("キャンセル", null).show();
    }

    private EditText numberField(LinearLayout box, String label, int value) {
        box.addView(Ui.text(this, label, 13, android.graphics.Color.DKGRAY));
        EditText e = Ui.dialogInput(this, label, true);
        e.setText(String.valueOf(value));
        box.addView(e);
        return e;
    }

    private static int clampInt(EditText e, int lo, int hi, int def) {
        try {
            return Math.max(lo, Math.min(hi, Integer.parseInt(e.getText().toString().trim())));
        } catch (NumberFormatException ex) {
            return def;
        }
    }

    private void editSongInfo() {
        LinearLayout box = Ui.dialogBox(this);
        box.addView(Ui.text(this, "原曲キー(例: C, E♭, F#m)", 13, android.graphics.Color.DKGRAY));
        EditText key = Ui.dialogInput(this, "例: E♭", false);
        key.setText(st.originalKey);
        box.addView(key);
        box.addView(Ui.text(this, "原曲 BPM(わかれば)", 13, android.graphics.Color.DKGRAY));
        EditText bpm = Ui.dialogInput(this, "例: 128", false);
        bpm.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (st.originalBpm > 0) bpm.setText(trim(st.originalBpm));
        box.addView(bpm);
        box.addView(Ui.text(this, "BPM がわからないときは姉妹サービス KeyTempo(keytempo.pages.dev)で調べられます。", 12, android.graphics.Color.GRAY));
        Ui.dialog(this).setTitle("曲の情報").setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    String k = key.getText().toString().trim();
                    if (!k.isEmpty() && KeyName.rootIndex(k) < 0) {
                        Toast.makeText(this, "キーは C / E♭ / F#m のように入力してください", Toast.LENGTH_LONG).show();
                    } else {
                        st.originalKey = k;
                    }
                    try {
                        String b = bpm.getText().toString().trim();
                        st.originalBpm = b.isEmpty() ? 0 : Math.max(0, Math.min(400, Float.parseFloat(b)));
                    } catch (NumberFormatException ignored) {
                        // そのまま
                    }
                    refreshSpeed();
                    refreshKey();
                    saveState();
                })
                .setNegativeButton("キャンセル", null).show();
    }

    // ---------------- ブックマーク ----------------

    private void addBookmark() {
        if (player == null || !player.isPrepared()) return;
        if (!Plan.canAddBookmark(Monetization.isPro(this), st.bookmarks().size())) {
            Monetization.showProDialog(this, "無料版のブックマークは 1 曲 " + Plan.FREE_BOOKMARKS_PER_SONG + " 個までです。");
            return;
        }
        final long start, end;
        if (st.loop.isComplete()) { start = st.loop.a; end = st.loop.b; }
        else { start = player.position(); end = Loop.UNSET; }
        LinearLayout box = Ui.dialogBox(this);
        EditText name = Ui.dialogInput(this, "名前", false);
        name.setText(Bookmark.suggestName(st.bookmarks().size()));
        name.selectAll();
        box.addView(name);
        LinearLayout chips = Ui.horizontal(this);
        for (String s : new String[]{"Aメロ", "Bメロ", "サビ", "ソロ"}) {
            Button c = Ui.button(this, s, Ui.LINE, Ui.TEXT);
            c.setTextSize(12);
            c.setOnClickListener(v -> name.setText(s));
            chips.addView(c, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 36), 1), this, 2, 6, 2, 0));
        }
        box.addView(chips);
        String range = TimeFormat.withTenths(start) + (end >= 0 ? "〜" + TimeFormat.withTenths(end) : "(位置だけ)");
        Ui.dialog(this).setTitle("ブックマーク " + range).setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    st.addBookmark(new Bookmark(name.getText().toString(), start, end));
                    refreshBookmarks();
                    saveState();
                })
                .setNegativeButton("キャンセル", null).show();
    }

    private void applyBookmark(Bookmark bm) {
        if (bm.isRange()) {
            st.loop = bm.toLoop();
            loopCount = 0;
            if (trainer != null) trainer.reset();
            refreshLoop();
            refreshTrainer();
            seekTo(bm.start);
        } else {
            seekTo(bm.start);
        }
        saveState();
    }

    private void editBookmark(int index) {
        Bookmark bm = st.bookmarks().get(index);
        LinearLayout box = Ui.dialogBox(this);
        EditText name = Ui.dialogInput(this, "名前", false);
        name.setText(bm.name);
        box.addView(name);
        Ui.dialog(this).setTitle(bm.label()).setView(box)
                .setPositiveButton("名前を保存", (d, w) -> {
                    st.replaceBookmark(index, bm.renamed(name.getText().toString()));
                    refreshBookmarks();
                    saveState();
                })
                .setNeutralButton("削除", (d, w) -> {
                    st.removeBookmark(index);
                    refreshBookmarks();
                    saveState();
                })
                .setNegativeButton("キャンセル", null).show();
    }

    // ---------------- Player.Listener ----------------

    @Override public void onPrepared(long durationMs) {
        wave.setDuration(durationMs);
        // 前回の位置から(ループ中ならその頭から)
        long start = st.loop.enabled ? st.loop.a : Math.min(st.position, Math.max(0, durationMs - 1000));
        player.seekTo(start);
        updatePosition(start);
        applyParams();
        Recents r = store.recents();
        r.touch(new Recents.Item(uriString, title, durationMs));
        store.saveRecents(r);
    }

    @Override public void onCompleted() {
        if (st.loop.enabled) {
            // B が曲の最後のとき
            onLoopWrap();
            if (!waitingGap) startPlayback();
            return;
        }
        handler.removeCallbacks(tick);
        updatePosition(player.duration());
        refreshPlayButton();
    }

    @Override public void onError(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        refreshPlayButton();
    }

    // ---------------- キー入力(Bluetooth キーボード・ページめくりペダル) ----------------

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_SPACE:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_HEADSETHOOK:
                togglePlay();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY:
                if (player != null && !player.isPlaying()) startPlayback();
                return true;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                pausePlayback();
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_PAGE_UP:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                jumpBy(-Seek.backAmountMs(settings.backSeconds(), st.speed, settings.scaleBackWithSpeed()));
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_PAGE_DOWN:
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                jumpBy(5_000);
                return true;
            case KeyEvent.KEYCODE_A:
                setA();
                return true;
            case KeyEvent.KEYCODE_B:
                setB();
                return true;
            case KeyEvent.KEYCODE_L:
                toggleLoop();
                return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
    }

    // ---------------- ライフサイクル ----------------

    @Override protected void onResume() {
        super.onResume();
        if (backBtn != null) backBtn.setText(String.format(Locale.ROOT, "◀ %d秒", settings.backSeconds()));
    }

    @Override protected void onPause() {
        super.onPause();
        saveState();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        if (peakLoader != null) peakLoader.cancel();
        if (player != null) {
            saveState();
            player.release();
            try { unregisterReceiver(noisy); } catch (IllegalArgumentException ignored) { /* 未登録 */ }
        }
    }

    private void saveState() {
        if (player != null && player.isPrepared()) st.position = player.position();
        if (st != null && uriString != null) store.save(uriString, st);
    }

    /** 「アプリで開く」(VIEW)はデータに、「共有」(SEND)は EXTRA_STREAM に URI が入っている */
    @SuppressWarnings("deprecation")
    private static Uri incomingUri(Intent i) {
        if (i == null) return null;
        if (i.getData() != null) return i.getData();
        if (Intent.ACTION_SEND.equals(i.getAction())) {
            Object o = i.getParcelableExtra(Intent.EXTRA_STREAM);
            if (o instanceof Uri) return (Uri) o;
        }
        return null;
    }

    private String queryName(Uri u) {
        try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (RuntimeException ignored) {
            // 名前が取れなくても再生はできる
        }
        String last = u.getLastPathSegment();
        return last == null ? "" : last;
    }

    private static String trim(float f) {
        if (f == Math.rint(f)) return String.valueOf((int) f);
        return String.format(Locale.ROOT, "%.1f", f);
    }
}
