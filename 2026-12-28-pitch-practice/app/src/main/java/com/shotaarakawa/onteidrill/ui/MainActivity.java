package com.shotaarakawa.onteidrill.ui;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.onteidrill.audio.GuidePlayer;
import com.shotaarakawa.onteidrill.audio.MicPitchSource;
import com.shotaarakawa.onteidrill.core.Exercise;
import com.shotaarakawa.onteidrill.core.Exercises;
import com.shotaarakawa.onteidrill.core.Format;
import com.shotaarakawa.onteidrill.core.GuideSynth;
import com.shotaarakawa.onteidrill.core.Notes;
import com.shotaarakawa.onteidrill.core.PatternParser;
import com.shotaarakawa.onteidrill.core.PitchResult;
import com.shotaarakawa.onteidrill.core.PitchSmoother;
import com.shotaarakawa.onteidrill.core.Plan;
import com.shotaarakawa.onteidrill.core.Scorer;
import com.shotaarakawa.onteidrill.core.Session;
import com.shotaarakawa.onteidrill.core.Stats;
import com.shotaarakawa.onteidrill.core.Timeline;
import com.shotaarakawa.onteidrill.core.VoiceRange;
import com.shotaarakawa.onteidrill.data.HistoryRepo;
import com.shotaarakawa.onteidrill.data.Prefs;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * 1 つの Activity で 3 画面: メニュー / 練習(お手本 → 自分で歌う → 採点)/ 音程モニター(自由に歌う)。
 * 画面はコードで組み立てる(XML レイアウトなし)。
 */
public final class MainActivity extends Activity implements MicPitchSource.Listener {
    private static final int REQ_MIC = 1;
    private static final int[] BPMS = {60, 80, 100, 120};

    private enum Screen { MENU, PRACTICE, MONITOR }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final MicPitchSource mic = new MicPitchSource(this);
    private final GuidePlayer guide = new GuidePlayer();
    private final PitchSmoother smoother = new PitchSmoother();

    private Prefs prefs;
    private HistoryRepo history;
    private Screen screen = Screen.MENU;
    /** マイク許可が取れたら始める処理 */
    private Runnable afterPermission;

    // 練習中の状態
    private Exercise exercise;
    private int root;
    private Timeline timeline;
    private Scorer scorer;
    private long t0 = -1;
    private int[] ladder;
    private int ladderPos;
    private int ladderSum;
    private boolean ladderOn;

    // 練習・モニター画面の部品
    private PitchRollView roll;
    private TextView readout;
    private TextView status;
    private TextView rootLabel;
    private Button startButton;
    private Button ladderButton;
    private LinearLayout resultBox;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (t0 < 0) return;
            long t = SystemClock.uptimeMillis() - t0;
            roll.setNow(t);
            if (screen == Screen.PRACTICE && timeline != null) {
                if (t < timeline.singStartMs) {
                    status.setText(timeline.mode == Timeline.Mode.CALL_RESPONSE ? "お手本を聴いて…" : "最初の音を聴いて…");
                    status.setTextColor(Ui.MUTED);
                } else {
                    status.setText("どうぞ!");
                    status.setTextColor(Ui.ACCENT);
                }
                if (t >= timeline.totalMs) {
                    finishRound();
                    return;
                }
            }
            main.postDelayed(this, 33);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        history = new HistoryRepo(this);
        showMenu();
    }

    @Override protected void onPause() {
        super.onPause();
        // 画面を離れたら止める(バックグラウンドでマイクを使わない)
        if (screen != Screen.MENU) stopAll(false);
    }

    @Override public void onBackPressed() {
        if (screen != Screen.MENU) {
            stopAll(false);
            showMenu();
        } else {
            super.onBackPressed();
        }
    }

    // ---------------------------------------------------------------- メニュー

    private void showMenu() {
        screen = Screen.MENU;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        boolean pro = Monetization.isPro(this);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(Ui.BG);
        LinearLayout root = Ui.screen(this);
        sv.addView(root);

        root.addView(Ui.bold(this, "音程ドリル", 26, Ui.TEXT));
        List<Session> all = history.all();
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        root.addView(Ui.text(this, Format.summary(Stats.countOn(all, today, zone), Stats.streak(all, today, zone)), 15, Ui.MUTED));
        HistoryChartView chart = new HistoryChartView(this);
        chart.setValues(Stats.dailyAverages(all, today, zone, Plan.historyDays(pro)));
        root.addView(chart, Ui.margins(Ui.fill(this, 44), this, 0, 8, 0, 0));
        root.addView(Ui.text(this, "直近 " + Plan.historyDays(pro) + " 日の平均点", 11, Ui.MUTED));
        root.addView(Ui.divider(this));

        // 声の高さ
        VoiceRange range = prefs.range();
        root.addView(Ui.bold(this, "声の高さ", 15, Ui.TEXT));
        LinearLayout chips = Ui.horizontal(this);
        for (VoiceRange r : VoiceRange.PRESETS) {
            Button chip = chip(r.label, r.id.equals(range.id));
            chip.setOnClickListener(v -> {
                prefs.setPreset(r.id);
                showMenu();
            });
            chips.addView(chip, Ui.margins(Ui.weight(1), this, 0, 4, 4, 4));
        }
        root.addView(chips);
        Button custom = chip("自分の音域を入力", "custom".equals(range.id));
        custom.setOnClickListener(v -> askCustomRange());
        root.addView(custom, Ui.margins(Ui.fill(this, 40), this, 0, 0, 0, 4));
        root.addView(Ui.text(this, range.describe(), 12, Ui.MUTED));
        root.addView(Ui.divider(this));

        // 設定
        LinearLayout row1 = Ui.horizontal(this);
        Button bpm = Ui.secondary(this, "テンポ " + prefs.bpm());
        bpm.setOnClickListener(v -> {
            int cur = prefs.bpm(), next = BPMS[0];
            for (int i = 0; i < BPMS.length; i++) if (BPMS[i] == cur) next = BPMS[(i + 1) % BPMS.length];
            prefs.setBpm(next);
            showMenu();
        });
        Button mode = Ui.secondary(this, prefs.mode() == Timeline.Mode.CALL_RESPONSE ? "お手本→自分" : "一緒に歌う");
        mode.setOnClickListener(v -> {
            prefs.setMode(prefs.mode() == Timeline.Mode.CALL_RESPONSE ? Timeline.Mode.TOGETHER : Timeline.Mode.CALL_RESPONSE);
            if (prefs.mode() == Timeline.Mode.TOGETHER) Toast.makeText(this, "一緒に歌うときはイヤホンを使ってください(お手本の音をマイクが拾うため)", Toast.LENGTH_LONG).show();
            showMenu();
        });
        row1.addView(bpm, Ui.margins(Ui.weight(1), this, 0, 4, 4, 4));
        row1.addView(mode, Ui.margins(Ui.weight(1), this, 4, 4, 0, 4));
        root.addView(row1);
        LinearLayout row2 = Ui.horizontal(this);
        Button strict = Ui.secondary(this, "判定 " + prefs.strictness().label);
        strict.setOnClickListener(v -> {
            Scorer.Strictness[] all2 = Scorer.Strictness.values();
            prefs.setStrictness(all2[(prefs.strictness().ordinal() + 1) % all2.length]);
            showMenu();
        });
        Button oct = Ui.secondary(this, prefs.octaveFree() ? "オクターブ違い OK" : "オクターブも判定");
        oct.setOnClickListener(v -> {
            prefs.setOctaveFree(!prefs.octaveFree());
            showMenu();
        });
        row2.addView(strict, Ui.margins(Ui.weight(1), this, 0, 4, 4, 4));
        row2.addView(oct, Ui.margins(Ui.weight(1), this, 4, 4, 0, 4));
        root.addView(row2);
        root.addView(Ui.divider(this));

        // メニュー
        root.addView(Ui.bold(this, "練習メニュー", 15, Ui.TEXT));
        for (Exercise ex : Exercises.all()) {
            int best = Stats.best(all, ex.id);
            root.addView(exerciseCard(ex, best, Plan.canUse(ex, pro)));
        }
        Exercise mine = PatternParser.toExercise(safePattern());
        View customCard = exerciseCard(mine, Stats.best(all, "custom"), Plan.canCustom(pro));
        customCard.setOnLongClickListener(v -> {
            askPattern();
            return true;
        });
        root.addView(customCard);
        Button edit = Ui.secondary(this, "自分のメニューの並びを変える");
        edit.setOnClickListener(v -> {
            if (Plan.canCustom(Monetization.isPro(this))) askPattern();
            else Monetization.showProDialog(this, "自分のメニュー作成は Pro 版の機能です。");
        });
        root.addView(edit, Ui.margins(Ui.fill(this, 44), this, 0, 4, 0, 8));
        root.addView(Ui.divider(this));

        Button monitor = Ui.secondary(this, "音程モニター(自由に歌って音程を見る)");
        monitor.setOnClickListener(v -> withMic(this::showMonitor));
        root.addView(monitor, Ui.margins(Ui.fill(this, 52), this, 0, 4, 0, 8));
        Button latency = Ui.secondary(this, "タイミング補正 " + prefs.latencyMs() + "ms");
        latency.setOnClickListener(v -> askLatency());
        root.addView(latency, Ui.margins(Ui.fill(this, 44), this, 0, 0, 0, 8));
        root.addView(Ui.text(this, "声は録音・保存しません。マイクの音はその場で音程の数字にするだけで、端末の外にも送りません。", 12, Ui.MUTED));
        setContentView(sv);
    }

    private int[] safePattern() {
        int[] p = PatternParser.parse(prefs.customPattern());
        return p != null ? p : new int[]{0, 2, 4, 2, 0};
    }

    private Button chip(String label, boolean selected) {
        Button b = Ui.button(this, label, selected ? Ui.ACCENT : Ui.CARD, selected ? Ui.ON_ACCENT : Ui.TEXT);
        b.setTextSize(13);
        return b;
    }

    private View exerciseCard(Exercise ex, int best, boolean usable) {
        LinearLayout card = Ui.vertical(this);
        card.setBackground(Ui.rounded(this, Ui.CARD, 12));
        int p = Ui.dp(this, 12);
        card.setPadding(p, p, p, p);
        LinearLayout head = Ui.horizontal(this);
        TextView name = Ui.bold(this, ex.name + (usable ? "" : "  🔒Pro"), 17, usable ? Ui.TEXT : Ui.MUTED);
        head.addView(name, Ui.weight(1));
        if (best >= 0) head.addView(Ui.text(this, "ベスト " + best, 13, PitchRollView.scoreColor(best)));
        card.addView(head);
        card.addView(Ui.text(this, ex.doremiPreview(), 14, Ui.ACCENT));
        card.addView(Ui.text(this, ex.description, 12, Ui.MUTED));
        card.setOnClickListener(v -> {
            if (!usable) {
                Monetization.showProDialog(this, "「" + ex.name + "」は Pro 版のメニューです。無料版ではロングトーン・5音スケール・ドミソが使えます。");
                return;
            }
            withMic(() -> showPractice(ex));
        });
        card.setLayoutParams(Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 0));
        return card;
    }

    private void askCustomRange() {
        LinearLayout box = Ui.dialogBox(this);
        VoiceRange cur = prefs.range();
        box.addView(Ui.text(this, "最低音と最高音(例: mid1G / hiC、G3 / C5)。音域チェッカーの結果をそのまま入れられます", 13, 0xFF444444));
        EditText low = Ui.dialogInput(this, "最低音 例: mid1G", false);
        EditText high = Ui.dialogInput(this, "最高音 例: hiC", false);
        low.setText(Notes.karaoke(cur.low));
        high.setText(Notes.karaoke(cur.high));
        box.addView(low);
        box.addView(high);
        Ui.dialog(this).setTitle("自分の音域").setView(box)
                .setPositiveButton("決定", (d, w) -> {
                    int a = Notes.parse(low.getText().toString()), b2 = Notes.parse(high.getText().toString());
                    if (a < 0 || b2 < 0) {
                        Toast.makeText(this, "音名が読めませんでした(例: mid1G、hiC、G3)", Toast.LENGTH_LONG).show();
                        return;
                    }
                    VoiceRange r = VoiceRange.custom(a, b2);
                    prefs.setCustom(r.low, r.high);
                    showMenu();
                })
                .setNegativeButton("やめる", null).show();
    }

    private void askPattern() {
        LinearLayout box = Ui.dialogBox(this);
        box.addView(Ui.text(this, "ドレミ(移動ド)か半音の数で。例: ドレミファソ / ド ミ ソ 高いド / 0 4 7 12", 13, 0xFF444444));
        EditText in = Ui.dialogInput(this, "ドレミレド", false);
        in.setText(prefs.customPattern());
        box.addView(in);
        Ui.dialog(this).setTitle("自分のメニュー").setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    String s = in.getText().toString();
                    if (PatternParser.parse(s) == null) {
                        Toast.makeText(this, "読めませんでした(24 音まで・低いソ〜2 オクターブ上まで)", Toast.LENGTH_LONG).show();
                        return;
                    }
                    prefs.setCustomPattern(s);
                    showMenu();
                })
                .setNegativeButton("やめる", null).show();
    }

    private void askLatency() {
        LinearLayout box = Ui.dialogBox(this);
        box.addView(Ui.text(this, "歌った線が目標の帯より右(遅れ)にずれて見えるときは大きく。Bluetooth イヤホンでは 150〜250ms くらい", 13, 0xFF444444));
        EditText in = Ui.dialogInput(this, "60", true);
        in.setText(String.valueOf(prefs.latencyMs()));
        box.addView(in);
        Ui.dialog(this).setTitle("タイミング補正(ms)").setView(box)
                .setPositiveButton("決定", (d, w) -> {
                    try {
                        prefs.setLatencyMs(Math.max(0, Math.min(400, Integer.parseInt(in.getText().toString().trim()))));
                    } catch (NumberFormatException ignored) {
                        // そのまま
                    }
                    showMenu();
                })
                .setNegativeButton("やめる", null).show();
    }

    // ---------------------------------------------------------------- 練習

    private void showPractice(Exercise ex) {
        screen = Screen.PRACTICE;
        exercise = ex;
        VoiceRange range = prefs.range();
        int last = prefs.lastRoot(ex.id, range.id);
        int[] bounds = range.rootBounds(ex);
        root = last >= bounds[0] && last <= bounds[1] ? last : range.suggestedRoot(ex);
        ladderOn = false;
        ladder = null;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout page = Ui.screen(this);
        LinearLayout top = Ui.horizontal(this);
        Button back = Ui.secondary(this, "← メニュー");
        back.setOnClickListener(v -> {
            stopAll(false);
            showMenu();
        });
        top.addView(back, Ui.margins(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40)), this, 0, 0, 8, 0));
        TextView title = Ui.bold(this, ex.name, 18, Ui.TEXT);
        top.addView(title, Ui.weight(1));
        page.addView(top);

        LinearLayout rootRow = Ui.horizontal(this);
        Button down = Ui.secondary(this, "▼ 半音");
        Button up = Ui.secondary(this, "▲ 半音");
        rootLabel = Ui.bold(this, "", 16, Ui.TEXT);
        rootLabel.setGravity(Gravity.CENTER);
        rootLabel.setOnClickListener(v -> playRootNote());
        down.setOnClickListener(v -> moveRoot(-1));
        up.setOnClickListener(v -> moveRoot(1));
        rootRow.addView(down, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 84), Ui.dp(this, 44)), this, 0, 6, 0, 6));
        rootRow.addView(rootLabel, Ui.weight(1));
        rootRow.addView(up, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 84), Ui.dp(this, 44)), this, 0, 6, 0, 6));
        page.addView(rootRow);

        roll = new PitchRollView(this);
        page.addView(roll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        readout = Ui.bold(this, "—", 22, Ui.TEXT);
        readout.setGravity(Gravity.CENTER);
        page.addView(readout, Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 0));
        status = Ui.text(this, "スタートを押すと、お手本が鳴ります", 15, Ui.MUTED);
        status.setGravity(Gravity.CENTER);
        page.addView(status);

        resultBox = Ui.vertical(this);
        resultBox.setVisibility(View.GONE);
        page.addView(resultBox);

        LinearLayout bottom = Ui.horizontal(this);
        ladderButton = Ui.secondary(this, "");
        ladderButton.setOnClickListener(v -> {
            if (!Plan.canLadder(Monetization.isPro(this))) {
                Monetization.showProDialog(this, "半音ずつ自動で上げ下げする練習は Pro 版の機能です。");
                return;
            }
            if (t0 >= 0) return;
            ladderOn = !ladderOn;
            updateLadderButton();
        });
        startButton = Ui.primary(this, "スタート");
        startButton.setOnClickListener(v -> {
            if (t0 >= 0) {
                stopAll(true);
            } else {
                startPractice();
            }
        });
        bottom.addView(ladderButton, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1), this, 0, 8, 6, 0));
        bottom.addView(startButton, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1.4f), this, 6, 8, 0, 0));
        page.addView(bottom);
        setContentView(page);
        updateRootLabel();
        updateLadderButton();
        prepareTimeline();
    }

    private void updateRootLabel() {
        rootLabel.setText(Format.root(root) + " 🔊");
    }

    private void updateLadderButton() {
        if (ladderOn && ladder != null && t0 >= 0) ladderButton.setText("半音ずつ " + (ladderPos + 1) + "/" + ladder.length);
        else ladderButton.setText(ladderOn ? "半音ずつ: オン" : "半音ずつ: オフ");
        ladderButton.setTextColor(ladderOn ? Ui.ACCENT : Ui.TEXT);
    }

    private void moveRoot(int delta) {
        if (t0 >= 0) return;
        int[] b = prefs.range().rootBounds(exercise);
        int next = root + delta;
        if (next < b[0] - 5 || next > b[1] + 5) {
            Toast.makeText(this, "これ以上は声の高さの設定から大きく外れます", Toast.LENGTH_SHORT).show();
            return;
        }
        root = next;
        prefs.setLastRoot(exercise.id, prefs.range().id, root);
        updateRootLabel();
        prepareTimeline();
        playRootNote();
    }

    private void playRootNote() {
        if (t0 >= 0) return;
        guide.play(GuideSynth.renderNote(root, 700, GuidePlayer.SAMPLE_RATE));
    }

    private void prepareTimeline() {
        timeline = Timeline.build(exercise, root, prefs.bpm(), prefs.mode());
        roll.setTimeline(timeline, prefs.strictness(), prefs.octaveFree());
        resultBox.setVisibility(View.GONE);
        readout.setVisibility(View.VISIBLE);
    }

    private void startPractice() {
        main.removeCallbacksAndMessages(null);
        if (ladderOn) {
            ladder = prefs.range().ladder(exercise, root, true);
            ladderPos = 0;
            ladderSum = 0;
        } else {
            ladder = null;
        }
        startRound();
    }

    private void startRound() {
        prepareTimeline();
        scorer = new Scorer(timeline, prefs.strictness(), prefs.octaveFree());
        smoother.reset();
        mic.start();
        long started = guide.play(GuideSynth.render(timeline, GuidePlayer.SAMPLE_RATE));
        t0 = started >= 0 ? started : SystemClock.uptimeMillis();
        startButton.setText("ストップ");
        updateLadderButton();
        main.removeCallbacks(tick);
        main.post(tick);
    }

    private void finishRound() {
        main.removeCallbacks(tick);
        mic.stop();
        guide.stop();
        t0 = -1;
        int total = scorer.total();
        history.add(new Session(System.currentTimeMillis(), exercise.id, root, total, scorer.meanCents()));
        List<Scorer.NoteResult> notes = scorer.notes();
        int[] s = new int[notes.size()];
        for (int i = 0; i < s.length; i++) s[i] = notes.get(i).score();
        roll.showResult(s);

        if (ladder != null && ladderOn) {
            ladderSum += total;
            if (ladderPos + 1 < ladder.length) {
                status.setText(total + " 点。次は " + (ladder[ladderPos + 1] > root ? "半音上" : "半音下") + "…");
                status.setTextColor(PitchRollView.scoreColor(total));
                ladderPos++;
                root = ladder[ladderPos];
                updateRootLabel();
                main.postDelayed(() -> {
                    if (screen == Screen.PRACTICE && ladder != null) startRound();
                }, 1600);
                return;
            }
            int avg = Math.round((float) ladderSum / ladder.length);
            root = ladder[0];
            updateRootLabel();
            showResult(avg, ladder.length + " 回の平均");
            ladder = null;
            return;
        }
        showResult(total, null);
    }

    private void showResult(int total, String note) {
        startButton.setText("もう一度");
        updateLadderButton();
        readout.setVisibility(View.GONE);
        status.setText(Scorer.grade(total));
        status.setTextColor(PitchRollView.scoreColor(total));
        resultBox.removeAllViews();
        resultBox.setVisibility(View.VISIBLE);
        LinearLayout head = Ui.horizontal(this);
        head.setGravity(Gravity.CENTER);
        TextView big = Ui.bold(this, total + " 点", 34, PitchRollView.scoreColor(total));
        head.addView(big);
        if (note != null) head.addView(Ui.text(this, "  " + note, 14, Ui.MUTED));
        resultBox.addView(head);
        for (String a : scorer.advice()) {
            TextView t = Ui.text(this, "・" + a, 13, Ui.TEXT);
            resultBox.addView(t, Ui.margins(Ui.fill(this, 0), this, 0, 2, 0, 0));
        }
        LinearLayout row = Ui.horizontal(this);
        Button upBtn = Ui.secondary(this, "▲ 半音上げて");
        upBtn.setOnClickListener(v -> {
            moveRoot(1);
            startPractice();
        });
        Button share = Ui.secondary(this, "シェア");
        share.setOnClickListener(v -> share(total));
        row.addView(upBtn, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1), this, 0, 6, 4, 0));
        row.addView(share, Ui.margins(new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1), this, 4, 6, 0, 0));
        resultBox.addView(row);
    }

    private void share(int total) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, Format.shareText(exercise.name, total, root));
        startActivity(Intent.createChooser(send, "シェア"));
    }

    // ---------------------------------------------------------------- 音程モニター

    private void showMonitor() {
        screen = Screen.MONITOR;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout page = Ui.screen(this);
        LinearLayout top = Ui.horizontal(this);
        Button back = Ui.secondary(this, "← メニュー");
        back.setOnClickListener(v -> {
            stopAll(false);
            showMenu();
        });
        top.addView(back, Ui.margins(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40)), this, 0, 0, 8, 0));
        top.addView(Ui.bold(this, "音程モニター", 18, Ui.TEXT), Ui.weight(1));
        page.addView(top);
        roll = new PitchRollView(this);
        roll.setTimeline(null, prefs.strictness(), false);
        page.addView(roll, Ui.margins(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1), this, 0, 8, 0, 0));
        readout = Ui.bold(this, "—", 26, Ui.TEXT);
        readout.setGravity(Gravity.CENTER);
        page.addView(readout, Ui.margins(Ui.fill(this, 0), this, 0, 8, 0, 0));
        status = Ui.text(this, "好きな曲を歌って、音程の線を見てみよう。カラオケ表記(mid2C など)も出ます", 13, Ui.MUTED);
        status.setGravity(Gravity.CENTER);
        page.addView(status);
        setContentView(page);
        smoother.reset();
        mic.start();
        t0 = SystemClock.uptimeMillis();
        main.removeCallbacks(tick);
        main.post(tick);
    }

    // ---------------------------------------------------------------- マイク

    @Override public void onPitch(PitchResult r, long uptimeMs) {
        if (t0 < 0 || roll == null) return;
        long t = uptimeMs - t0 - prefs.latencyMs();
        double m = smoother.push(r.voiced ? r.midi() : Double.NaN);
        roll.addPoint(t, m);
        if (scorer != null && screen == Screen.PRACTICE) scorer.add(t, m);
        if (readout != null) {
            readout.setText(screen == Screen.PRACTICE && timeline != null ? Format.sung(m, timeline.root) : Format.sung(m));
            readout.setTypeface(null, Typeface.BOLD);
        }
    }

    @Override public void onError() {
        stopAll(false);
        Toast.makeText(this, "マイクを使えませんでした。ほかのアプリがマイクを使っていないか確認してください", Toast.LENGTH_LONG).show();
    }

    private void stopAll(boolean userStopped) {
        main.removeCallbacksAndMessages(null);
        mic.stop();
        guide.stop();
        t0 = -1;
        ladder = null;
        if (startButton != null && screen == Screen.PRACTICE) {
            startButton.setText("スタート");
            updateLadderButton();
            if (userStopped) {
                status.setText("止めました");
                status.setTextColor(Ui.MUTED);
            }
        }
    }

    private void withMic(Runnable r) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            r.run();
            return;
        }
        afterPermission = r;
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code != REQ_MIC) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED && afterPermission != null) {
            afterPermission.run();
        } else {
            Toast.makeText(this, "音程を聴き取るためにマイクを使います(声は保存しません)", Toast.LENGTH_LONG).show();
        }
        afterPermission = null;
    }
}
