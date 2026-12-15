package com.shotaarakawa.stagesheet.ui;

import android.app.Activity;
import android.os.Bundle;
import android.view.Choreographer;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.stagesheet.core.ChordPro;
import com.shotaarakawa.stagesheet.core.Chord;
import com.shotaarakawa.stagesheet.core.Display;
import com.shotaarakawa.stagesheet.core.Pedal;
import com.shotaarakawa.stagesheet.core.ScrollPlan;
import com.shotaarakawa.stagesheet.core.Song;
import com.shotaarakawa.stagesheet.data.Db;
import com.shotaarakawa.stagesheet.data.Settings;
import com.shotaarakawa.stagesheet.data.SongRow;

import java.util.ArrayList;
import java.util.List;

/**
 * ステージ表示。黒地に大きな文字、画面は消えない。
 * めくり: ペダル(PageDown/PageUp・矢印・スペース)/画面の下半分タップ=次・上半分タップ=前/最後のページで「次」→次の曲。
 * 自動スクロール: 曲の長さ(またはテンポから見積もった長さ)で最後まで流れる。長押しで操作バーの表示/非表示。
 */
public final class StageActivity extends Activity {
    public static final String EXTRA_IDS = "ids";
    public static final String EXTRA_INDEX = "index";

    private static final float OVERLAP = 0.15f;

    private Db db;
    private Settings settings;
    private long[] ids;
    private int index;
    private SongRow row;
    private Song song;

    private ScrollView scroll;
    private SheetView sheet;
    private LinearLayout bar;
    private TextView titleView, posView, keyView, speedView;
    private Button playButton, capoButton;

    // 自動スクロール
    private boolean playing;
    private long lastFrameNanos;
    private float elapsedSec, pos, pxPerSec, leadIn;

    private final Choreographer.FrameCallback frame = new Choreographer.FrameCallback() {
        @Override public void doFrame(long now) {
            if (!playing) return;
            if (lastFrameNanos == 0) lastFrameNanos = now;
            float dt = Math.min(0.1f, (now - lastFrameNanos) / 1e9f);
            lastFrameNanos = now;
            elapsedSec += dt;
            // 指で動かされたらそこから続ける
            if (Math.abs(scroll.getScrollY() - Math.round(pos)) > 3) pos = scroll.getScrollY();
            if (elapsedSec >= leadIn) pos += pxPerSec * dt;
            int max = maxAutoScroll();
            if (pos >= max) {
                pos = max;
                scroll.scrollTo(0, max);
                setPlaying(false);
                return;
            }
            scroll.scrollTo(0, Math.round(pos));
            Choreographer.getInstance().postFrameCallback(this);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        db = Db.get(this);
        settings = new Settings(this);
        ids = getIntent().getLongArrayExtra(EXTRA_IDS);
        index = getIntent().getIntExtra(EXTRA_INDEX, 0);
        if (ids == null || ids.length == 0) { finish(); return; }
        if (state != null) index = state.getInt(EXTRA_INDEX, index);
        buildUi();
        load(Math.max(0, Math.min(ids.length - 1, index)));
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt(EXTRA_INDEX, index);
    }

    @Override protected void onPause() {
        super.onPause();
        setPlaying(false);
        if (row != null) db.saveStage(row);
    }

    private void buildUi() {
        LinearLayout root = Ui.vertical(this);
        root.setBackgroundColor(Ui.BG);

        bar = Ui.vertical(this);
        bar.setBackgroundColor(Ui.CARD);
        int p = Ui.dp(this, 6);
        bar.setPadding(p, p, p, p);

        LinearLayout top = Ui.horizontal(this);
        Button back = small("‹ 一覧");
        back.setOnClickListener(v -> finish());
        titleView = Ui.bold(this, "", 16, Ui.TEXT);
        titleView.setSingleLine(true);
        titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleView.setPadding(p, 0, p, 0);
        Button prev = small("◀");
        prev.setOnClickListener(v -> changeSong(-1));
        posView = Ui.text(this, "", 14, Ui.MUTED);
        posView.setPadding(p, 0, p, 0);
        Button next = small("▶");
        next.setOnClickListener(v -> changeSong(1));
        top.addView(back);
        top.addView(titleView, Ui.weight(1));
        top.addView(prev);
        top.addView(posView);
        top.addView(next);
        bar.addView(top);

        LinearLayout tools = Ui.horizontal(this);
        tools.setPadding(0, p, 0, 0);
        playButton = Ui.primary(this, "▶ 自動");
        playButton.setTextSize(15);
        playButton.setOnClickListener(v -> setPlaying(!playing));
        tools.addView(playButton);
        tools.addView(gap());
        Button slower = small("−");
        slower.setOnClickListener(v -> changeSpeed(-1));
        speedView = Ui.text(this, "", 14, Ui.TEXT);
        speedView.setPadding(p, 0, p, 0);
        Button faster = small("+");
        faster.setOnClickListener(v -> changeSpeed(1));
        tools.addView(slower);
        tools.addView(speedView);
        tools.addView(faster);
        tools.addView(gap());
        Button down = small("♭ −1");
        down.setOnClickListener(v -> changeTranspose(-1));
        keyView = Ui.bold(this, "", 15, Ui.ACCENT);
        keyView.setPadding(p, 0, p, 0);
        Button up = small("♯ +1");
        up.setOnClickListener(v -> changeTranspose(1));
        tools.addView(down);
        tools.addView(keyView);
        tools.addView(up);
        tools.addView(gap());
        capoButton = small("カポ");
        capoButton.setOnClickListener(v -> chooseCapo());
        tools.addView(capoButton);
        tools.addView(gap());
        Button smaller = small("A−");
        smaller.setOnClickListener(v -> changeFont(-2));
        Button bigger = small("A＋");
        bigger.setOnClickListener(v -> changeFont(2));
        tools.addView(smaller);
        tools.addView(bigger);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(tools);
        bar.addView(hs);
        root.addView(bar);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(true);
        sheet = new SheetView(this);
        scroll.addView(sheet);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        final GestureDetector gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onSingleTapUp(MotionEvent e) {
                if (!settings.tapToTurn()) return false;
                page(e.getY() > scroll.getHeight() / 2f);
                return true;
            }

            @Override public void onLongPress(MotionEvent e) {
                bar.setVisibility(bar.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            }
        });
        scroll.setOnTouchListener((v, e) -> {
            gestures.onTouchEvent(e);
            return false;
        });
        setContentView(root);
    }

    private Button small(String label) {
        Button b = Ui.secondary(this, label);
        b.setMinWidth(0);
        b.setMinimumWidth(Ui.dp(this, 44));
        b.setMinHeight(0);
        b.setMinimumHeight(Ui.dp(this, 40));
        return b;
    }

    private View gap() {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        return v;
    }

    // ---- 曲の切り替え ----

    private void load(int i) {
        setPlaying(false);
        if (row != null) db.saveStage(row);
        SongRow r = db.song(ids[i]);
        if (r == null) { finish(); return; }
        index = i;
        row = r;
        song = ChordPro.parse(r.body);
        if (song.title.isEmpty()) {
            song.title = r.title;
            song.dropTitleLine(r.title);
        }
        if (song.artist.isEmpty()) song.artist = r.artist;
        sheet.setFontSp(r.fontSp);
        refresh();
        scroll.scrollTo(0, 0);
        pos = 0;
    }

    private void changeSong(int dir) {
        int n = index + dir;
        if (n < 0 || n >= ids.length) {
            Toast.makeText(this, dir > 0 ? "最後の曲です" : "最初の曲です", Toast.LENGTH_SHORT).show();
            return;
        }
        load(n);
    }

    private Display display() {
        return new Display(song, row.transpose, row.capo < 0 ? song.capo : row.capo);
    }

    private void refresh() {
        Display d = display();
        sheet.setSong(song, d);
        titleView.setText(song.title);
        posView.setText((index + 1) + "/" + ids.length);
        String k = d.soundingKey();
        keyView.setText(k.isEmpty() ? (row.transpose == 0 ? "±0" : (row.transpose > 0 ? "+" : "") + row.transpose) : k);
        capoButton.setText(d.stageCapo > 0 ? "カポ" + d.stageCapo : "カポ");
        speedView.setText("×" + String.format(java.util.Locale.ROOT, "%.1f", row.speed));
    }

    private void changeTranspose(int d) {
        int t = row.transpose + d;
        if (t > 11) t -= 12;
        if (t < -11) t += 12;
        row.transpose = t;
        refresh();
    }

    private void changeFont(int d) {
        row.fontSp = Math.max(14, Math.min(48, row.fontSp + d));
        sheet.setFontSp(row.fontSp);
        refresh();
    }

    private void changeSpeed(int d) {
        row.speed = ScrollPlan.step(row.speed, d);
        refresh();
        if (playing) recomputeSpeed();
    }

    /** 鳴るキーは変えずに、押さえやすいフォームになるカポ位置を選ぶ */
    private void chooseCapo() {
        Display d = display();
        String sounding = d.soundingKey();
        List<Integer> easy = Display.capoOptions(sounding, 4);
        final List<Integer> values = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        values.add(-1);
        labels.add("譜面どおり" + (song.capo > 0 ? "(カポ" + song.capo + ")" : "(カポなし)"));
        for (int capo = 0; capo <= 7; capo++) {
            String shape = sounding.isEmpty() ? "" : Chord.transposeKey(sounding, -capo);
            values.add(capo);
            labels.add((capo == 0 ? "カポなし" : "カポ" + capo) + (shape.isEmpty() ? "" : "  →  " + shape + " のフォーム")
                    + (easy.contains(capo) ? "  ◎かんたん" : ""));
        }
        Ui.dialog(this)
                .setTitle(sounding.isEmpty() ? "カポ" : "カポ(鳴るキーは " + sounding + " のまま)")
                .setItems(labels.toArray(new String[0]), (dlg, which) -> {
                    row.capo = values.get(which);
                    refresh();
                })
                .show();
    }

    // ---- めくり・自動スクロール ----

    private int maxAutoScroll() {
        return Math.max(0, Math.round(sheet.textBottom()) - scroll.getHeight() + Ui.dp(this, 24));
    }

    private void page(boolean forward) {
        int content = Math.round(sheet.textBottom()) + Ui.dp(this, 24);
        int y = scroll.getScrollY();
        if (forward && Pedal.atEnd(y, scroll.getHeight(), content)) {
            if (index + 1 < ids.length) load(index + 1);
            else Toast.makeText(this, "最後の曲です", Toast.LENGTH_SHORT).show();
            return;
        }
        int target = Pedal.pageTarget(y, scroll.getHeight(), content, forward, OVERLAP);
        scroll.smoothScrollTo(0, target);
        pos = target;
    }

    private void recomputeSpeed() {
        int dur = ScrollPlan.durationSec(song);
        pxPerSec = ScrollPlan.pxPerSec(Math.round(sheet.textBottom()) + Ui.dp(this, 24), scroll.getHeight(), dur, row.speed);
    }

    private void setPlaying(boolean on) {
        if (scroll == null) return;
        if (on == playing) return;
        playing = on;
        if (on) {
            recomputeSpeed();
            if (pxPerSec <= 0) {
                playing = false;
                Toast.makeText(this, "1画面に収まっています", Toast.LENGTH_SHORT).show();
                return;
            }
            int dur = ScrollPlan.durationSec(song);
            // 頭から始めるときだけイントロ分とどめる
            leadIn = scroll.getScrollY() < 4 ? ScrollPlan.leadInSec(dur) : 0;
            elapsedSec = 0;
            lastFrameNanos = 0;
            pos = scroll.getScrollY();
            Choreographer.getInstance().postFrameCallback(frame);
        } else {
            Choreographer.getInstance().removeFrameCallback(frame);
        }
        playButton.setText(playing ? "❚❚ 停止" : "▶ 自動");
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        Pedal.Action a = Pedal.forKey(e.getKeyCode(), settings.volumeKeysTurnPages());
        if (a == Pedal.Action.NONE) return super.dispatchKeyEvent(e);
        // 押しっぱなしの連打は無視(ペダルのチャタリング対策)
        if (e.getAction() != KeyEvent.ACTION_DOWN || e.getRepeatCount() > 0) return true;
        switch (a) {
            case NEXT_PAGE: page(true); break;
            case PREV_PAGE: page(false); break;
            case TOGGLE_SCROLL: setPlaying(!playing); break;
            case NEXT_SONG: changeSong(1); break;
            case PREV_SONG: changeSong(-1); break;
            default: break;
        }
        return true;
    }
}
