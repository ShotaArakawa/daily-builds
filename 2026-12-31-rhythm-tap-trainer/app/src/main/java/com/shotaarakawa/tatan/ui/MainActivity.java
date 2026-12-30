package com.shotaarakawa.tatan.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.tatan.audio.ClickEngine;
import com.shotaarakawa.tatan.core.Calibration;
import com.shotaarakawa.tatan.core.Format;
import com.shotaarakawa.tatan.core.Ladder;
import com.shotaarakawa.tatan.core.Plan;
import com.shotaarakawa.tatan.core.Rhythm;
import com.shotaarakawa.tatan.core.RhythmParser;
import com.shotaarakawa.tatan.core.Rhythms;
import com.shotaarakawa.tatan.core.Scorer;
import com.shotaarakawa.tatan.core.Session;
import com.shotaarakawa.tatan.core.Stats;
import com.shotaarakawa.tatan.core.Timeline;
import com.shotaarakawa.tatan.data.HistoryRepo;
import com.shotaarakawa.tatan.data.Prefs;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 画面は 1 つの Activity で切り替える: メニュー / 叩く / 結果 / タイミング調整 / 記録。
 * 叩く画面の下半分がタップ面。Bluetooth のページめくりペダル・キーボード(どのキーでも)でも叩ける。
 */
public final class MainActivity extends Activity {
    private enum Screen { MENU, PLAY, RESULT, CALIBRATE, HISTORY }

    private Prefs prefs;
    private HistoryRepo history;
    private ClickEngine engine;
    private Screen screen = Screen.MENU;

    // 練習中の状態
    private Timeline timeline;
    private Rhythm current;
    private boolean calibrating;
    private final List<Double> rawTaps = new ArrayList<>();
    private RhythmView rhythmView;
    private TextView status;
    private View pad;
    private int lastLoop = -1;
    private final Runnable ticker = this::tick;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        history = new HistoryRepo(this);
        engine = new ClickEngine((AudioManager) getSystemService(Context.AUDIO_SERVICE));
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        showMenu();
    }

    @Override protected void onPause() {
        super.onPause();
        if (screen == Screen.PLAY || screen == Screen.CALIBRATE) {
            engine.stop();
            if (screen == Screen.PLAY) showMenu();
            else showCalibrate();
        }
    }

    @Override public void onBackPressed() {
        if (screen == Screen.MENU) {
            super.onBackPressed();
            return;
        }
        engine.stop();
        showMenu();
    }

    private boolean pro() { return Monetization.isPro(this); }

    private Rhythm selectedRhythm() {
        String id = prefs.rhythmId();
        if ("custom".equals(id)) {
            try {
                return RhythmParser.parse(prefs.customRhythm());
            } catch (IllegalArgumentException e) {
                return Rhythms.quarter();
            }
        }
        Rhythm r = Rhythms.byId(id);
        if (r == null || !Plan.canUse(r, pro())) r = Rhythms.quarter();
        return r;
    }

    private boolean gapMode() { return "gap".equals(prefs.mode()); }

    // ================= メニュー =================
    private void showMenu() {
        screen = Screen.MENU;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout root = Ui.screen(this);
        List<Session> all = history.load();
        LocalDate today = LocalDate.now();

        LinearLayout head = Ui.horizontal(this);
        TextView title = Ui.bold(this, "リズム感ドリル", 24, Ui.TEXT);
        head.addView(title, Ui.weight(1));
        head.addView(Ui.text(this, "今日 " + Stats.todayCount(all, today) + " 回 / " + Stats.streak(all, today) + "日連続", 13, Ui.MUTED));
        root.addView(head);
        root.addView(Ui.text(this, "クリックに合わせて画面を叩くと、ずれを ms で表示", 13, Ui.MUTED));

        // モード
        LinearLayout modes = Ui.horizontal(this);
        Button drill = gapMode() ? Ui.secondary(this, "見て叩く") : Ui.primary(this, "見て叩く");
        Button gap = gapMode() ? Ui.primary(this, "テンポキープ") : Ui.secondary(this, "テンポキープ");
        drill.setOnClickListener(v -> { prefs.setMode("drill"); showMenu(); });
        gap.setOnClickListener(v -> { prefs.setMode("gap"); showMenu(); });
        modes.addView(drill, Ui.margins(Ui.weight(1), this, 0, 10, 4, 0));
        modes.addView(gap, Ui.margins(Ui.weight(1), this, 4, 10, 0, 0));
        root.addView(modes);
        root.addView(Ui.text(this, gapMode()
                ? "クリックが途中で消えます。消えている間もテンポを保てるか(走る・もたる)を測ります"
                : "譜面を見ながらクリックに合わせて叩きます。表・裏・3 連のどこでずれるかが分かります", 13, Ui.MUTED));

        // リズム
        Rhythm r = selectedRhythm();
        LinearLayout card = Ui.vertical(this);
        card.setBackground(Ui.rounded(this, Ui.CARD, 12));
        int p = Ui.dp(this, 12);
        card.setPadding(p, p, p, p);
        LinearLayout row = Ui.horizontal(this);
        row.addView(Ui.bold(this, r.name, 20, Ui.TEXT), Ui.weight(1));
        row.addView(Ui.text(this, Format.level(r.level), 13, Ui.AMBER));
        card.addView(row);
        card.addView(Ui.text(this, r.hint, 13, Ui.MUTED));
        RhythmView preview = new RhythmView(this);
        preview.setRhythm(r, 60000.0 / prefs.bpm(r.id));
        card.addView(preview, Ui.fill(this, 70 * r.bars));
        String mode = gapMode() ? "gap" : "drill";
        int best = Stats.bestPassedBpm(all, r.id, mode);
        card.addView(Ui.text(this, best > 0 ? "合格した最高 BPM: " + best : "タップしてリズムを選ぶ", 13, Ui.MUTED));
        card.setOnClickListener(v -> pickRhythm());
        root.addView(card, Ui.margins(Ui.fill(this, 0), this, 0, 12, 0, 8));

        // BPM
        LinearLayout bpmRow = Ui.horizontal(this);
        final int bpm = prefs.bpm(r.id);
        int[] steps = {-5, -1, 1, 5};
        for (int i = 0; i < 2; i++) bpmRow.addView(stepButton(r, bpm, steps[i]), Ui.margins(Ui.weight(1), this, 2, 0, 2, 0));
        TextView bpmText = Ui.bold(this, "BPM " + bpm, 22, Ui.TEXT);
        bpmText.setGravity(Gravity.CENTER);
        bpmRow.addView(bpmText, Ui.weight(1.6f));
        for (int i = 2; i < 4; i++) bpmRow.addView(stepButton(r, bpm, steps[i]), Ui.margins(Ui.weight(1), this, 2, 0, 2, 0));
        root.addView(bpmRow);

        // オプション
        LinearLayout opts = Ui.horizontal(this);
        if (gapMode()) {
            Button g = Ui.secondary(this, "あり " + prefs.gapOn() + " → なし " + prefs.gapOff() + " 小節");
            g.setOnClickListener(v -> {
                if (!Plan.canChooseGap(pro())) {
                    Monetization.showProDialog(this, "小節数を選ぶのは Pro 版です(無料版は 2 → 2 小節)。");
                    return;
                }
                int[][] choices = {{2, 2}, {2, 4}, {4, 4}, {1, 3}, {4, 8}};
                int k = 0;
                for (int i = 0; i < choices.length; i++) if (choices[i][0] == prefs.gapOn() && choices[i][1] == prefs.gapOff()) k = i;
                int[] n = choices[(k + 1) % choices.length];
                prefs.setGap(n[0], n[1]);
                showMenu();
            });
            opts.addView(g, Ui.margins(Ui.weight(1.4f), this, 0, 8, 4, 0));
        } else {
            Button guide = Ui.secondary(this, prefs.guideFirst() ? "お手本: 先に聴く" : "お手本: なし");
            guide.setOnClickListener(v -> { prefs.setGuideFirst(!prefs.guideFirst()); showMenu(); });
            opts.addView(guide, Ui.margins(Ui.weight(1.2f), this, 0, 8, 4, 0));
            Button loops = Ui.secondary(this, prefs.loops() + " 周");
            loops.setOnClickListener(v -> {
                int l = prefs.loops();
                prefs.setLoops(l == 2 ? 4 : l == 4 ? 8 : 2);
                showMenu();
            });
            opts.addView(loops, Ui.margins(Ui.weight(0.7f), this, 4, 8, 4, 0));
        }
        Button strict = Ui.secondary(this, "判定: " + prefs.strictness().label);
        strict.setOnClickListener(v -> {
            Scorer.Strictness[] all2 = Scorer.Strictness.values();
            prefs.setStrictness(all2[(prefs.strictness().ordinal() + 1) % all2.length]);
            showMenu();
        });
        opts.addView(strict, Ui.margins(Ui.weight(1), this, 4, 8, 0, 0));
        root.addView(opts);

        Button auto = Ui.secondary(this, "合格したら自動で +5 BPM: " + (prefs.autoLadder() && pro() ? "オン" : "オフ"));
        auto.setOnClickListener(v -> {
            if (!Plan.canAutoLadder(pro())) {
                Monetization.showProDialog(this, "合格したら自動でテンポを上げるのは Pro 版です。");
                return;
            }
            prefs.setAutoLadder(!prefs.autoLadder());
            showMenu();
        });
        root.addView(auto, Ui.margins(Ui.fill(this, 0), this, 0, 8, 0, 0));

        Button start = Ui.primary(this, "はじめる(" + Format.duration(buildTimeline(r).durationSec()) + ")");
        start.setOnClickListener(v -> startPlay(r, false));
        root.addView(start, Ui.margins(Ui.fill(this, 64), this, 0, 12, 0, 8));

        if (!prefs.calibrated()) {
            TextView warn = Ui.text(this, "はじめに「タイミング調整」をすると、端末ごとの遅れを差し引いて正確に測れます", 13, Ui.AMBER);
            root.addView(warn);
        }
        LinearLayout foot = Ui.horizontal(this);
        Button cal = Ui.secondary(this, "タイミング調整(" + Format.ms(prefs.latencyMs()) + ")");
        cal.setOnClickListener(v -> showCalibrate());
        Button hist = Ui.secondary(this, "記録");
        hist.setOnClickListener(v -> showHistory());
        foot.addView(cal, Ui.margins(Ui.weight(1.6f), this, 0, 8, 4, 0));
        foot.addView(hist, Ui.margins(Ui.weight(1), this, 4, 8, 0, 0));
        root.addView(foot);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
    }

    private Button stepButton(Rhythm r, int bpm, int step) {
        Button b = Ui.secondary(this, (step > 0 ? "+" : "−") + Math.abs(step));
        b.setOnClickListener(v -> { prefs.setBpm(r.id, bpm + step); showMenu(); });
        return b;
    }

    private void pickRhythm() {
        List<Rhythm> all = Rhythms.all();
        boolean pro = pro();
        String[] names = new String[all.size() + 1];
        for (int i = 0; i < all.size(); i++) {
            Rhythm r = all.get(i);
            names[i] = (Plan.canUse(r, pro) ? "" : "🔒 ") + r.name + "  " + Format.level(r.level);
        }
        names[all.size()] = (Plan.canCustom(pro) ? "" : "🔒 ") + "自分のリズムを入力…";
        Ui.dialog(this).setTitle("リズムを選ぶ").setItems(names, (d, which) -> {
            if (which == all.size()) {
                if (!Plan.canCustom(pro)) {
                    Monetization.showProDialog(this, "自分のリズムの入力は Pro 版です。");
                    return;
                }
                editCustom();
                return;
            }
            Rhythm r = all.get(which);
            if (!Plan.canUse(r, pro)) {
                Monetization.showProDialog(this, "「" + r.name + "」は Pro 版のリズムです。");
                return;
            }
            prefs.setRhythmId(r.id);
            showMenu();
        }).show();
    }

    private void editCustom() {
        LinearLayout box = Ui.dialogBox(this);
        TextView help = Ui.text(this, "x = 叩く、- = 休み。拍はスペース、小節は | で区切る。\n例: 「xx -x xx -x」「x--x x--x」「xxx xxx xx xx」", 13, android.graphics.Color.DKGRAY);
        box.addView(help);
        EditText in = Ui.dialogInput(this, "xx -x xx -x", false);
        in.setText(prefs.customRhythm());
        box.addView(in);
        Ui.dialog(this).setTitle("自分のリズム").setView(box)
                .setPositiveButton("使う", (d, w) -> {
                    String s = in.getText().toString();
                    try {
                        RhythmParser.parse(s);
                        prefs.setCustomRhythm(s);
                        prefs.setRhythmId("custom");
                        showMenu();
                    } catch (IllegalArgumentException e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("やめる", null).show();
    }

    private Timeline buildTimeline(Rhythm r) {
        int bpm = prefs.bpm(r.id);
        if (gapMode()) {
            int on = Plan.canChooseGap(pro()) ? prefs.gapOn() : 2;
            int off = Plan.canChooseGap(pro()) ? prefs.gapOff() : 2;
            int cycles = Math.max(2, (int) Math.ceil(16.0 / (on + off)));
            return Timeline.gap(r, bpm, on, off, cycles);
        }
        return Timeline.drill(r, bpm, prefs.loops(), prefs.guideFirst());
    }

    // ================= 叩く =================
    private void startPlay(Rhythm r, boolean calibration) {
        current = r;
        calibrating = calibration;
        timeline = calibration ? Calibration.timeline() : buildTimeline(r);
        screen = calibration ? Screen.CALIBRATE : Screen.PLAY;
        rawTaps.clear();
        lastLoop = -1;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout root = Ui.screen(this);
        TextView name = Ui.text(this, (calibration ? "タイミング調整" : r.name) + "  BPM " + timeline.bpm, 14, Ui.MUTED);
        root.addView(name);
        status = Ui.bold(this, "", 26, Ui.TEXT);
        status.setGravity(Gravity.CENTER);
        root.addView(status, Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 6));
        rhythmView = new RhythmView(this);
        rhythmView.setRhythm(timeline.rhythm, timeline.beatMs);
        root.addView(rhythmView, Ui.fill(this, 80 * timeline.rhythm.bars));

        FrameLayout padBox = new FrameLayout(this);
        pad = new View(this);
        pad.setBackground(Ui.rounded(this, Ui.CARD, 18));
        pad.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) onTap(e.getEventTime());
            return true;
        });
        padBox.addView(pad, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        TextView padLabel = Ui.text(this, "ここを叩く\n(ペダル・キーボードでも OK)", 15, Ui.MUTED);
        padLabel.setGravity(Gravity.CENTER);
        padBox.addView(padLabel, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(padBox, Ui.margins(lp, this, 0, 8, 0, 8));

        Button stop = Ui.secondary(this, "やめる");
        stop.setOnClickListener(v -> { engine.stop(); showMenu(); });
        root.addView(stop, Ui.fill(this, 52));
        setContentView(root);

        engine.start(timeline, true, () -> runOnUiThread(this::onFinished));
        root.postOnAnimation(ticker);
    }

    private void onTap(long eventUptimeMs) {
        if (!engine.isRunning() || timeline == null) return;
        double raw = engine.toTimelineMs(eventUptimeMs);
        rawTaps.add(raw);
        double t = calibrating ? raw : raw - prefs.latencyMs();
        if (!timeline.inJudgeRange(t)) return;
        // その場の判定(いちばん近い音)。印はその音の位置からのずれで描く(周の頭を少し早く叩いても前の周の右端に出ない)
        int near = -1;
        for (int i = 0; i < timeline.expected.length; i++) {
            if (near < 0 || Math.abs(t - timeline.expected[i]) < Math.abs(t - timeline.expected[near])) near = i;
        }
        if (near < 0) return;
        double d = t - timeline.expected[near];
        int j = Math.abs(d) > Scorer.MAX_WINDOW_MS ? -1 : Scorer.judge(d, prefs.strictness());
        int loop = timeline.expectedLoop[near];
        if (loop > lastLoop) {
            lastLoop = loop;
            rhythmView.clearTaps();
        }
        Rhythm rh = timeline.rhythm;
        double pos = (rh.onsets[timeline.expectedIndex[near]] + d / timeline.beatMs) / rh.lengthBeats();
        rhythmView.addTap(Math.max(0, Math.min(0.999, pos)), j);
        pad.setBackground(Ui.rounded(this, j < 0 ? Ui.LINE : RhythmView.judgeColor(j), 18));
        pad.postDelayed(() -> { if (pad != null) pad.setBackground(Ui.rounded(this, Ui.CARD, 18)); }, 90);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if ((screen == Screen.PLAY || screen == Screen.CALIBRATE) && keyCode != KeyEvent.KEYCODE_BACK
                && keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (event.getRepeatCount() == 0) onTap(event.getEventTime());
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void tick() {
        if ((screen != Screen.PLAY && screen != Screen.CALIBRATE) || timeline == null) return;
        double now = engine.nowMs();
        int bar = timeline.barAt(now);
        String s;
        boolean dim = false;
        if (now < 0) s = "準備…";
        else if (bar < 0) s = "おわり";
        else {
            int role = timeline.barRoles[bar];
            int beat = timeline.beatInBar(now) + 1;
            if (role == Timeline.BAR_COUNT_IN) s = "カウント " + beat;
            else if (role == Timeline.BAR_GUIDE) s = "お手本を聴いて";
            else if (role == Timeline.BAR_SILENT) { s = "クリックなし… そのまま"; dim = true; }
            else s = calibrating ? "クリックに合わせて" : "叩いて!" + (timeline.mode == Timeline.Mode.DRILL ? " " + (timeline.loopAt(now) + 1) + "/" + timeline.loops() : "");
            int loop = timeline.loopAt(now);
            if (loop > lastLoop && loop >= 0) {
                lastLoop = loop;
                rhythmView.clearTaps();
            }
        }
        status.setText(s);
        rhythmView.setDim(dim);
        rhythmView.setPlayhead(timeline.patternPos(now));
        status.postOnAnimation(ticker);
    }

    private double[] tapsArray(boolean corrected) {
        double[] a = new double[rawTaps.size()];
        for (int i = 0; i < a.length; i++) a[i] = rawTaps.get(i);
        return corrected ? Calibration.apply(a, prefs.latencyMs()) : a;
    }

    private void onFinished() {
        if (screen == Screen.CALIBRATE) {
            finishCalibration();
            return;
        }
        if (screen != Screen.PLAY) return;
        Scorer.Result r = Scorer.score(timeline, tapsArray(true), prefs.strictness());
        String mode = timeline.mode == Timeline.Mode.GAP ? "gap" : "drill";
        if (r.total > 0 && r.missed < r.total) {
            history.append(new Session(LocalDate.now().toString(), System.currentTimeMillis(), current.id, timeline.bpm, mode,
                    r.score, r.meanMs, r.spreadMs));
        }
        int nextBpm = timeline.bpm;
        if (Plan.canAutoLadder(pro()) && prefs.autoLadder()) {
            nextBpm = Ladder.next(timeline.bpm, r.score);
            prefs.setBpm(current.id, nextBpm);
        }
        showResult(r, nextBpm);
    }

    // ================= 結果 =================
    private void showResult(Scorer.Result r, int nextBpm) {
        screen = Screen.RESULT;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout root = Ui.screen(this);
        root.addView(Ui.text(this, current.name + "  BPM " + timeline.bpm + "  判定 " + r.strictness.label, 14, Ui.MUTED));
        TextView score = Ui.bold(this, r.score + " 点", 56, RhythmView.scoreColor(r.score));
        score.setGravity(Gravity.CENTER);
        root.addView(score);
        TextView counts = Ui.text(this, "ぴったり " + r.great + " / おしい " + r.good + " / ずれ " + r.off + " / ミス " + r.missed
                + (r.extra > 0 ? " / 余分 " + r.extra : ""), 14, Ui.TEXT);
        counts.setGravity(Gravity.CENTER);
        root.addView(counts);
        String line = "平均 " + Format.lateEarly(r.meanMs) + "   ばらつき ±" + Math.round(r.spreadMs) + "ms";
        if (timeline.mode == Timeline.Mode.GAP) line += "\nクリックあり " + Format.ms(r.clickMeanMs) + " → なし " + Format.ms(r.silentMeanMs);
        TextView l2 = Ui.text(this, line, 15, Ui.MUTED);
        l2.setGravity(Gravity.CENTER);
        root.addView(l2, Ui.margins(Ui.fill(this, 0), this, 0, 4, 0, 8));

        RhythmView rv = new RhythmView(this);
        rv.setRhythm(timeline.rhythm, timeline.beatMs);
        rv.setResult(r.perNoteMeanMs, r.strictness);
        root.addView(rv, Ui.fill(this, 90 * timeline.rhythm.bars));
        root.addView(Ui.text(this, "音ごとの平均のずれ(右の線 = 遅い / 左 = 早い)", 12, Ui.MUTED));

        for (String a : r.advice) {
            TextView t = Ui.text(this, "・" + a, 15, Ui.TEXT);
            root.addView(t, Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 0));
        }

        LinearLayout row = Ui.horizontal(this);
        Button again = Ui.primary(this, nextBpm != timeline.bpm ? "次は BPM " + nextBpm : "もう一度");
        again.setOnClickListener(v -> startPlay(current, false));
        row.addView(again, Ui.margins(Ui.weight(1.3f), this, 0, 14, 4, 0));
        if (nextBpm == timeline.bpm && r.passed()) {
            Button up = Ui.secondary(this, "+5 BPM");
            up.setOnClickListener(v -> { prefs.setBpm(current.id, timeline.bpm + Ladder.STEP); startPlay(current, false); });
            row.addView(up, Ui.margins(Ui.weight(1), this, 4, 14, 0, 0));
        }
        root.addView(row, Ui.fill(this, 0));
        LinearLayout row2 = Ui.horizontal(this);
        Button menu = Ui.secondary(this, "メニュー");
        menu.setOnClickListener(v -> showMenu());
        Button share = Ui.secondary(this, "結果をシェア");
        share.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, Format.share(current.name, timeline.bpm, r.score, r.meanMs));
            startActivity(Intent.createChooser(i, "シェア"));
        });
        row2.addView(menu, Ui.margins(Ui.weight(1), this, 0, 8, 4, 0));
        row2.addView(share, Ui.margins(Ui.weight(1), this, 4, 8, 0, 0));
        root.addView(row2);
        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
    }

    // ================= タイミング調整 =================
    private void showCalibrate() {
        screen = Screen.MENU;
        LinearLayout root = Ui.screen(this);
        root.addView(Ui.bold(this, "タイミング調整", 22, Ui.TEXT));
        root.addView(Ui.text(this, "画面の反応や音の出る遅れは端末・イヤホンごとに違います。\n4 分のクリック(BPM " + Calibration.BPM
                + ")に合わせて " + Calibration.BARS + " 小節叩くと、その遅れを測って差し引きます。\n本番と同じ持ち方・同じイヤホンで。Bluetooth イヤホンは遅れが大きいので必ず調整を。", 14, Ui.MUTED));
        TextView now = Ui.bold(this, "いまの調整: " + Format.ms(prefs.latencyMs()) + (prefs.calibrated() ? "" : "(未調整・既定値)"), 18, Ui.TEXT);
        root.addView(now, Ui.margins(Ui.fill(this, 0), this, 0, 12, 0, 12));
        Button go = Ui.primary(this, "測る(約 " + Format.duration(Calibration.timeline().durationSec()) + ")");
        go.setOnClickListener(v -> startPlay(Rhythms.quarter(), true));
        root.addView(go, Ui.fill(this, 60));
        LinearLayout row = Ui.horizontal(this);
        for (int step : new int[]{-10, -5, 5, 10}) {
            Button b = Ui.secondary(this, (step > 0 ? "+" : "−") + Math.abs(step) + "ms");
            b.setOnClickListener(v -> { prefs.setLatencyMs(prefs.latencyMs() + step); showCalibrate(); });
            row.addView(b, Ui.margins(Ui.weight(1), this, 2, 10, 2, 0));
        }
        root.addView(row);
        root.addView(Ui.text(this, "手で直す: 結果がいつも「遅い」なら +、「早い」なら −", 12, Ui.MUTED));
        Button back = Ui.secondary(this, "メニューへ");
        back.setOnClickListener(v -> showMenu());
        root.addView(back, Ui.margins(Ui.fill(this, 52), this, 0, 16, 0, 0));
        setContentView(root);
    }

    private void finishCalibration() {
        Integer lat = Calibration.compute(timeline, tapsArray(false));
        if (lat == null) {
            Toast.makeText(this, "タップが足りませんでした。もう一度どうぞ", Toast.LENGTH_LONG).show();
        } else {
            prefs.setLatencyMs(lat);
            Toast.makeText(this, "調整しました: " + Format.ms(lat), Toast.LENGTH_LONG).show();
        }
        showCalibrate();
    }

    // ================= 記録 =================
    private void showHistory() {
        screen = Screen.HISTORY;
        LinearLayout root = Ui.screen(this);
        List<Session> all = history.load();
        LocalDate today = LocalDate.now();
        int days = Plan.historyDays(pro());
        root.addView(Ui.bold(this, "記録", 22, Ui.TEXT));
        root.addView(Ui.text(this, "今日 " + Stats.todayCount(all, today) + " 回 / " + Stats.streak(all, today) + "日連続 / 合計 " + all.size() + " 回", 14, Ui.MUTED));
        double[] avg = Stats.dailyAverage(all, today, days);
        int[] v = new int[avg.length];
        for (int i = 0; i < v.length; i++) v[i] = Double.isNaN(avg[i]) ? -1 : (int) Math.round(avg[i]);
        HistoryChartView chart = new HistoryChartView(this);
        chart.setValues(v);
        root.addView(chart, Ui.margins(Ui.fill(this, 140), this, 0, 10, 0, 4));
        root.addView(Ui.text(this, "直近 " + days + " 日の平均点" + (pro() ? "" : "(Pro 版は 30 日)"), 12, Ui.MUTED));
        root.addView(Ui.divider(this));
        root.addView(Ui.bold(this, "合格した最高 BPM", 16, Ui.TEXT));
        for (Rhythm r : Rhythms.all()) {
            int d = Stats.bestPassedBpm(all, r.id, "drill");
            int g = Stats.bestPassedBpm(all, r.id, "gap");
            if (d == 0 && g == 0) continue;
            root.addView(Ui.text(this, r.name + "  見て叩く " + (d > 0 ? d : "–") + " / テンポキープ " + (g > 0 ? g : "–"), 14, Ui.TEXT));
        }
        Button back = Ui.secondary(this, "メニューへ");
        back.setOnClickListener(x -> showMenu());
        root.addView(back, Ui.margins(Ui.fill(this, 52), this, 0, 16, 0, 0));
        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
    }
}
