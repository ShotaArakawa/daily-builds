package com.shotaarakawa.osaechord.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.shotaarakawa.osaechord.audio.StrumPlayer;
import com.shotaarakawa.osaechord.core.Capo;
import com.shotaarakawa.osaechord.core.Chord;
import com.shotaarakawa.osaechord.core.ChordNamer;
import com.shotaarakawa.osaechord.core.ChordType;
import com.shotaarakawa.osaechord.core.DiagramLayout;
import com.shotaarakawa.osaechord.core.Favorites;
import com.shotaarakawa.osaechord.core.Note;
import com.shotaarakawa.osaechord.core.Plan;
import com.shotaarakawa.osaechord.core.Tuning;
import com.shotaarakawa.osaechord.core.Voicing;
import com.shotaarakawa.osaechord.core.VoicingFinder;
import com.shotaarakawa.osaechord.data.Prefs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 1 画面 4 タブ: 調べる(コード名→押さえ方)/逆引き(押さえた形→コード名)/カポ(曲のコード→おすすめカポ)/お気に入り。
 * 画面はコードで組み立てる(XML レイアウトなし)。通信なし・権限なし。
 */
public final class MainActivity extends Activity {
    private static final String[] TAB_NAMES = {"調べる", "逆引き", "カポ", "お気に入り"};
    private static final int[] ROOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};

    private Prefs prefs;
    private final StrumPlayer player = new StrumPlayer();
    private Tuning tuning;
    private DiagramLayout.Label label;
    private boolean lefty;
    private Favorites favorites;

    private final Button[] tabButtons = new Button[TAB_NAMES.length];
    private final View[] pages = new View[TAB_NAMES.length];
    private int tab;
    private Button tuningButton;

    // 調べる
    private EditText query;
    private TextView chordTitle, chordInfo;
    private LinearLayout voicingGrid, recentRow;
    private final List<Button> rootButtons = new ArrayList<>();
    private final List<Button> typeButtons = new ArrayList<>();
    private Chord current;
    private boolean settingQuery;

    // 逆引き
    private FretboardInputView board;
    private LinearLayout nameRow;
    private TextView reverseInfo;

    // カポ
    private EditText capoInput;
    private LinearLayout capoList;

    // お気に入り
    private LinearLayout favGrid;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = new Prefs(this);
        tuning = prefs.tuning();
        if (!Plan.canUse(tuning, Monetization.isPro(this))) tuning = Tuning.GUITAR;
        label = prefs.label();
        lefty = prefs.lefty();
        favorites = prefs.favorites();

        LinearLayout root = Ui.screen(this);
        root.addView(header());
        root.addView(tabs(), Ui.margins(Ui.fill(this, 44), this, 0, 8, 0, 8));
        FrameLayout content = new FrameLayout(this);
        pages[0] = searchPage();
        pages[1] = reversePage();
        pages[2] = capoPage();
        pages[3] = favoritesPage();
        for (View p : pages) content.addView(p, new FrameLayout.LayoutParams(-1, -1));
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        String start = saved != null ? saved.getString("chord") : null;
        if (start == null) {
            List<String> r = prefs.recents();
            start = r.isEmpty() ? "C" : r.get(0);
        }
        Chord c = Chord.parse(start);
        showChord(c != null ? c : new Chord(0, ChordType.MAJOR), true);
        selectTab(saved != null ? saved.getInt("tab", 0) : 0);
        handleShared(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleShared(intent);
    }

    /** ほかのアプリから「共有」されたテキスト(コード名 or 曲のコード)を受け取る */
    private void handleShared(Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return;
        String text = i.getStringExtra(Intent.EXTRA_TEXT);
        if (text == null) return;
        Chord one = Chord.parse(text.trim());
        if (one != null) { showChord(one, true); selectTab(0); return; }
        capoInput.setText(text);
        selectTab(2);
        calcCapo();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
        if (current != null) out.putString("chord", current.name());
    }

    @Override protected void onDestroy() {
        player.release();
        super.onDestroy();
    }

    // ---------------- ヘッダーとタブ ----------------

    private View header() {
        LinearLayout h = Ui.horizontal(this);
        TextView t = Ui.bold(this, "押さえ方図鑑", 22, Ui.TEXT);
        h.addView(t, Ui.weight(1));
        tuningButton = Ui.secondary(this, "");
        tuningButton.setOnClickListener(v -> chooseTuning());
        h.addView(tuningButton, Ui.margins(new LinearLayout.LayoutParams(-2, Ui.dp(this, 40)), this, 0, 0, 6, 0));
        Button settings = Ui.secondary(this, "設定");
        settings.setOnClickListener(v -> showSettings());
        h.addView(settings, new LinearLayout.LayoutParams(-2, Ui.dp(this, 40)));
        updateTuningButton();
        return h;
    }

    private void updateTuningButton() { tuningButton.setText(tuning.label + " ▼"); }

    private View tabs() {
        LinearLayout row = Ui.horizontal(this);
        for (int i = 0; i < TAB_NAMES.length; i++) {
            final int idx = i;
            Button b = Ui.secondary(this, TAB_NAMES[i]);
            b.setOnClickListener(v -> selectTab(idx));
            tabButtons[i] = b;
            LinearLayout.LayoutParams lp = Ui.weight(1);
            lp.height = -1;
            if (i > 0) lp.leftMargin = Ui.dp(this, 4);
            row.addView(b, lp);
        }
        return row;
    }

    private void selectTab(int i) {
        tab = i;
        for (int k = 0; k < pages.length; k++) {
            pages[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
            Button b = tabButtons[k];
            b.setBackground(Ui.rounded(this, k == i ? Ui.ACCENT : Ui.CARD, 10));
            b.setTextColor(k == i ? Ui.ON_ACCENT : Ui.TEXT);
        }
        if (i == 3) refreshFavorites();
        hideKeyboard();
    }

    private void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        View f = getCurrentFocus();
        if (im != null && f != null) im.hideSoftInputFromWindow(f.getWindowToken(), 0);
    }

    // ---------------- 調べる ----------------

    private View searchPage() {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = Ui.vertical(this);
        sv.addView(box);

        query = Ui.input(this, "コード名(例: Cadd9 / F#m7 / D/F#)", false);
        query.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        query.setBackground(Ui.rounded(this, Ui.CARD, 10));
        int p = Ui.dp(this, 10);
        query.setPadding(p, p, p, p);
        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (settingQuery) return;
                String t = s.toString().trim();
                if (t.isEmpty()) return;
                Chord c = Chord.parse(t);
                if (c != null) showChord(c, false);
                else chordInfo.setText("「" + t + "」は読めないコード名です(例: C, Am7, Bm7-5, Cadd9, D/F#)");
            }
        });
        query.setOnEditorActionListener((v, actionId, e) -> {
            if (current != null) prefs.addRecent(current.name());
            refreshRecents();
            hideKeyboard();
            return true;
        });
        box.addView(query, Ui.fill(this, 0));

        // ルート音
        LinearLayout roots = Ui.horizontal(this);
        for (int r : ROOTS) {
            Button b = Ui.secondary(this, Note.name(r, Chord.defaultFlats(r)));
            b.setTextSize(16);
            b.setOnClickListener(v -> {
                ChordType ct = current != null ? current.type : ChordType.MAJOR;
                Chord c = new Chord(r, ct);
                showChord(c, true);
                prefs.addRecent(c.name());
                refreshRecents();
            });
            rootButtons.add(b);
            roots.addView(b, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 50), Ui.dp(this, 44)), this, 0, 0, 4, 0));
        }
        box.addView(scroller(roots), Ui.margins(Ui.fill(this, 0), this, 0, 8, 0, 0));

        // 種類
        LinearLayout types = Ui.horizontal(this);
        List<ChordType> ordered = new ArrayList<>(ChordType.ALL);
        Collections.sort(ordered, Comparator.comparingInt(t -> t.chipOrder));
        for (ChordType ct : ordered) {
            Button b = Ui.secondary(this, ct.symbol.isEmpty() ? "メジャー" : ct.symbol);
            b.setTag(ct);
            b.setOnClickListener(v -> {
                int r = current != null ? current.root : 0;
                Chord c = new Chord(r, ct, -1, current != null ? current.flats : Chord.defaultFlats(r));
                showChord(c, true);
                prefs.addRecent(c.name());
                refreshRecents();
            });
            typeButtons.add(b);
            types.addView(b, Ui.margins(new LinearLayout.LayoutParams(-2, Ui.dp(this, 40)), this, 0, 0, 4, 0));
        }
        box.addView(scroller(types), Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 0));

        // 見出し(コード名・構成音・移調)
        LinearLayout titleRow = Ui.horizontal(this);
        chordTitle = Ui.bold(this, "", 34, Ui.TEXT);
        titleRow.addView(chordTitle, Ui.weight(1));
        Button down = Ui.secondary(this, "半音↓");
        down.setOnClickListener(v -> { if (current != null) showChord(current.transpose(-1), true); });
        Button up = Ui.secondary(this, "半音↑");
        up.setOnClickListener(v -> { if (current != null) showChord(current.transpose(1), true); });
        titleRow.addView(down, Ui.margins(new LinearLayout.LayoutParams(-2, Ui.dp(this, 40)), this, 0, 0, 4, 0));
        titleRow.addView(up, new LinearLayout.LayoutParams(-2, Ui.dp(this, 40)));
        box.addView(titleRow, Ui.margins(Ui.fill(this, 0), this, 0, 10, 0, 0));
        chordInfo = Ui.text(this, "", 14, Ui.MUTED);
        box.addView(chordInfo);
        box.addView(Ui.text(this, "タップで試聴 / ☆でお気に入り", 12, Ui.MUTED), Ui.margins(Ui.fill(this, 0), this, 0, 2, 0, 6));

        voicingGrid = Ui.vertical(this);
        box.addView(voicingGrid);

        box.addView(Ui.divider(this));
        box.addView(Ui.text(this, "最近調べたコード", 13, Ui.MUTED));
        recentRow = Ui.horizontal(this);
        box.addView(scroller(recentRow), Ui.margins(Ui.fill(this, 0), this, 0, 4, 0, 16));
        refreshRecents();
        return sv;
    }

    private HorizontalScrollView scroller(View inner) {
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        h.addView(inner);
        return h;
    }

    private void showChord(Chord c, boolean updateQuery) {
        current = c;
        if (updateQuery) {
            settingQuery = true;
            query.setText(c.name());
            query.setSelection(query.getText().length());
            settingQuery = false;
        }
        chordTitle.setText(c.name());
        StringBuilder tones = new StringBuilder();
        for (int x : c.type.tones) {
            if (tones.length() > 0) tones.append("・");
            tones.append(Note.name(c.root + x, c.flats));
        }
        String info = c.type.reading + " | 構成音 " + tones;
        if (c.isSlash()) info += " | ベース " + Note.name(c.bass, c.flats);
        chordInfo.setText(info);
        for (Button b : rootButtons) highlight(b, Note.parse(b.getText().toString()) == c.root);
        for (Button b : typeButtons) highlight(b, b.getTag() == c.type);

        voicingGrid.removeAllViews();
        List<Voicing> vs = VoicingFinder.find(c, tuning, Plan.VOICINGS_SHOWN);
        if (vs.isEmpty()) {
            voicingGrid.addView(Ui.text(this, tuning.label + "では押さえられる形が見つかりませんでした(音が多すぎるコードは一部の音を省いて弾きます)", 15, Ui.MUTED));
            return;
        }
        List<View> cards = new ArrayList<>();
        for (Voicing v : vs) cards.add(card(v, c, null));
        fillGrid(voicingGrid, cards);
    }

    private void highlight(Button b, boolean on) {
        b.setBackground(Ui.rounded(this, on ? Ui.ACCENT : Ui.CARD, 10));
        b.setTextColor(on ? Ui.ON_ACCENT : Ui.TEXT);
    }

    private int columns() {
        float wDp = getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density;
        return wDp >= 600 ? 4 : wDp >= 420 ? 3 : 2;
    }

    private void fillGrid(LinearLayout grid, List<View> cards) {
        int cols = columns();
        LinearLayout row = null;
        for (int i = 0; i < cards.size(); i++) {
            if (i % cols == 0) {
                row = Ui.horizontal(this);
                row.setGravity(Gravity.TOP);
                grid.addView(row, Ui.margins(Ui.fill(this, 0), this, 0, 0, 0, 8));
            }
            LinearLayout.LayoutParams lp = Ui.weight(1);
            if (i % cols > 0) lp.leftMargin = Ui.dp(this, 8);
            row.addView(cards.get(i), lp);
        }
        if (row != null) {
            int rest = cols - row.getChildCount();
            for (int k = 0; k < rest; k++) {
                LinearLayout.LayoutParams lp = Ui.weight(1);
                lp.leftMargin = Ui.dp(this, 8);
                row.addView(new View(this), lp);
            }
        }
    }

    /** 押さえ方カード。title が null でなければ上にコード名を出す(お気に入り・カポ用) */
    private View card(Voicing v, Chord c, String title) {
        LinearLayout box = Ui.vertical(this);
        box.setBackground(Ui.rounded(this, Ui.CARD, 12));
        int p = Ui.dp(this, 6);
        box.setPadding(p, p, p, p);
        if (title != null) {
            TextView t = Ui.bold(this, title, 18, Ui.TEXT);
            t.setGravity(Gravity.CENTER);
            box.addView(t, Ui.fill(this, 0));
        }
        ChordDiagramView d = new ChordDiagramView(this);
        d.set(v, tuning, c, label, lefty);
        box.addView(d, Ui.fill(this, 0));

        LinearLayout foot = Ui.horizontal(this);
        int lv = v.difficultyLevel();
        TextView diff = Ui.text(this, v.difficultyLabel(), 13, lv == 1 ? Ui.OK : lv == 2 ? Ui.ACCENT : Ui.DANGER);
        foot.addView(diff, Ui.weight(1));
        Favorites.Item item = new Favorites.Item(tuning.id, c.name(), v.code());
        Button star = Ui.button(this, favorites.contains(item) ? "★" : "☆", Ui.CARD, Ui.ACCENT);
        star.setTextSize(20);
        star.setPadding(0, 0, 0, 0);
        star.setOnClickListener(x -> toggleFavorite(item, star));
        foot.addView(star, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 36)));
        box.addView(foot, Ui.fill(this, 0));
        box.addView(Ui.text(this, v.code(), 12, Ui.MUTED));

        box.setOnClickListener(x -> player.play(v.midi(tuning), prefs.upStroke()));
        box.setContentDescription(c.name() + " " + v.code() + " " + v.difficultyLabel() + "。タップで試聴");
        return box;
    }

    private void toggleFavorite(Favorites.Item item, Button star) {
        if (favorites.contains(item)) {
            favorites.remove(item);
        } else if (!favorites.add(item, Plan.favoriteLimit(Monetization.isPro(this)))) {
            Monetization.showProDialog(this, "無料版のお気に入りは " + Plan.FREE_FAVORITES + " 個までです。");
            return;
        }
        star.setText(favorites.contains(item) ? "★" : "☆");
        prefs.saveFavorites(favorites);
    }

    private void refreshRecents() {
        recentRow.removeAllViews();
        for (String name : prefs.recents()) {
            Chord c = Chord.parse(name);
            if (c == null) continue;
            Button b = Ui.secondary(this, name);
            b.setOnClickListener(v -> showChord(c, true));
            recentRow.addView(b, Ui.margins(new LinearLayout.LayoutParams(-2, Ui.dp(this, 40)), this, 0, 0, 4, 0));
        }
        if (recentRow.getChildCount() == 0) recentRow.addView(Ui.text(this, "まだありません", 13, Ui.MUTED));
    }

    // ---------------- 逆引き ----------------

    private View reversePage() {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = Ui.vertical(this);
        sv.addView(box);
        box.addView(Ui.text(this, "押さえているマスをタップ(もう一度で開放)。上の ○/× で鳴らす弦を切り替え", 13, Ui.MUTED));
        reverseInfo = Ui.bold(this, "", 26, Ui.TEXT);
        box.addView(reverseInfo, Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 0));
        nameRow = Ui.horizontal(this);
        box.addView(scroller(nameRow), Ui.margins(Ui.fill(this, 0), this, 0, 4, 0, 6));

        LinearLayout actions = Ui.horizontal(this);
        Button play = Ui.primary(this, "鳴らす");
        play.setOnClickListener(v -> {
            Voicing fv = VoicingFinder.fingerOnly(board.frets());
            int[] f = board.frets();
            player.play(new Voicing(f, new int[f.length], 0, -1, -1, 0).midi(tuning), prefs.upStroke());
            if (fv == null) Toast.makeText(this, "指 4 本では届かない形です", Toast.LENGTH_SHORT).show();
        });
        Button clear = Ui.secondary(this, "クリア");
        clear.setOnClickListener(v -> board.clear());
        actions.addView(play, Ui.weight(2));
        LinearLayout.LayoutParams lp = Ui.weight(1);
        lp.leftMargin = Ui.dp(this, 8);
        actions.addView(clear, lp);
        box.addView(actions, Ui.fill(this, 48));

        board = new FretboardInputView(this);
        board.setLefty(lefty);
        board.setListener(this::onBoardChanged);
        box.addView(board, Ui.margins(Ui.fill(this, 0), this, 0, 10, 0, 16));
        board.setTuning(tuning);
        return sv;
    }

    private void onBoardChanged(int[] frets) {
        nameRow.removeAllViews();
        List<ChordNamer.Match> ms = ChordNamer.name(frets, tuning, 6);
        if (ms.isEmpty()) {
            reverseInfo.setText("—");
            nameRow.addView(Ui.text(this, "2 音以上鳴らすとコード名を表示します", 14, Ui.MUTED));
            return;
        }
        reverseInfo.setText(ms.get(0).chord.name());
        for (int i = 0; i < ms.size(); i++) {
            Chord c = ms.get(i).chord;
            Button b = i == 0 ? Ui.primary(this, c.name() + " の押さえ方 →") : Ui.secondary(this, c.name());
            b.setOnClickListener(v -> { showChord(c, true); prefs.addRecent(c.name()); refreshRecents(); selectTab(0); });
            nameRow.addView(b, Ui.margins(new LinearLayout.LayoutParams(-2, Ui.dp(this, 44)), this, 0, 0, 6, 0));
        }
    }

    // ---------------- カポ ----------------

    private View capoPage() {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = Ui.vertical(this);
        sv.addView(box);
        box.addView(Ui.text(this, "曲のコード(原曲キー)を並べて入力すると、いちばん押さえやすいカポ位置を探します", 13, Ui.MUTED));
        capoInput = Ui.input(this, "例: Ab Fm Db Eb", false);
        capoInput.setSingleLine(false);
        capoInput.setMinLines(2);
        capoInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        capoInput.setBackground(Ui.rounded(this, Ui.CARD, 10));
        int p = Ui.dp(this, 10);
        capoInput.setPadding(p, p, p, p);
        capoInput.setText(prefs.capoText());
        box.addView(capoInput, Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 0));
        Button calc = Ui.primary(this, "カポを計算");
        calc.setOnClickListener(v -> calcCapo());
        box.addView(calc, Ui.margins(Ui.fill(this, 48), this, 0, 8, 0, 8));
        capoList = Ui.vertical(this);
        box.addView(capoList, Ui.margins(Ui.fill(this, 0), this, 0, 0, 0, 16));
        if (!prefs.capoText().isEmpty()) calcCapo();
        return sv;
    }

    private void calcCapo() {
        hideKeyboard();
        String text = capoInput.getText().toString();
        prefs.setCapoText(text);
        capoList.removeAllViews();
        List<String> skipped = new ArrayList<>();
        List<Chord> song = Chord.parseList(text, skipped);
        if (song.isEmpty()) {
            capoList.addView(Ui.text(this, "コードを 1 つ以上入れてください", 15, Ui.MUTED));
            return;
        }
        if (!skipped.isEmpty()) capoList.addView(Ui.text(this, "読めなかった語: " + String.join(" ", skipped), 13, Ui.DANGER));
        List<Capo.Option> opts = Capo.options(song, tuning, Capo.MAX_CAPO);
        int best = Capo.best(opts);
        for (Capo.Option o : opts) capoList.addView(capoRow(o, o.capo == best), Ui.margins(Ui.fill(this, 0), this, 0, 0, 0, 6));
    }

    private View capoRow(Capo.Option o, boolean best) {
        LinearLayout box = Ui.vertical(this);
        box.setBackground(Ui.rounded(this, best ? Ui.LINE : Ui.CARD, 12));
        int p = Ui.dp(this, 10);
        box.setPadding(p, p, p, p);
        LinearLayout head = Ui.horizontal(this);
        head.addView(Ui.bold(this, o.capo == 0 ? "カポなし" : "カポ " + o.capo, 18, best ? Ui.ACCENT : Ui.TEXT), Ui.weight(1));
        int barres = o.barreCount();
        head.addView(Ui.text(this, (best ? "★おすすめ  " : "") + (barres == 0 ? "セーハなし" : "セーハ " + barres), 13, best ? Ui.ACCENT : Ui.MUTED));
        box.addView(head);
        Set<String> uniq = new LinkedHashSet<>();
        for (Chord c : o.shapes) uniq.add(c.name());
        box.addView(Ui.text(this, "押さえる形: " + String.join(" ", uniq), 16, Ui.TEXT));
        if (o.hardest != null) box.addView(Ui.text(this, "むずかしめ: " + o.hardest, 12, Ui.MUTED));

        LinearLayout diagrams = Ui.horizontal(this);
        diagrams.setGravity(Gravity.TOP);
        Set<String> drawn = new LinkedHashSet<>();
        for (int i = 0; i < o.shapes.size(); i++) {
            Chord c = o.shapes.get(i);
            Voicing v = o.voicings.get(i);
            if (v == null || !drawn.add(c.name())) continue;
            View cv = card(v, c, c.name());
            diagrams.addView(cv, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 120), -2), this, 0, 0, 6, 0));
        }
        HorizontalScrollView hs = scroller(diagrams);
        hs.setVisibility(best ? View.VISIBLE : View.GONE);
        box.addView(hs, Ui.margins(Ui.fill(this, 0), this, 0, 6, 0, 0));
        box.setOnClickListener(v -> hs.setVisibility(hs.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        return box;
    }

    // ---------------- お気に入り ----------------

    private View favoritesPage() {
        ScrollView sv = new ScrollView(this);
        favGrid = Ui.vertical(this);
        sv.addView(favGrid);
        return sv;
    }

    private void refreshFavorites() {
        favGrid.removeAllViews();
        List<View> cards = new ArrayList<>();
        for (Favorites.Item it : favorites.items()) {
            if (!it.tuningId.equals(tuning.id)) continue;
            Chord c = Chord.parse(it.chordName);
            int[] f = Voicing.parseCode(it.code, tuning.strings());
            if (c == null || f == null) continue;
            Voicing fv = scored(c, f);
            if (fv == null) continue;
            cards.add(card(fv, c, c.name()));
        }
        if (cards.isEmpty()) {
            favGrid.addView(Ui.text(this, tuning.label + "のお気に入りはまだありません。\n「調べる」の押さえ方カードの ☆ で追加できます。", 15, Ui.MUTED));
            return;
        }
        favGrid.addView(Ui.text(this, tuning.label + " " + cards.size() + " 件(タップで試聴)", 13, Ui.MUTED), Ui.margins(Ui.fill(this, 0), this, 0, 0, 0, 6));
        fillGrid(favGrid, cards);
    }

    /** 保存した形を、押さえやすさの点数付きで取り直す(見つからなければ指の割り当てだけ) */
    private Voicing scored(Chord c, int[] frets) {
        String code = new Voicing(frets, new int[frets.length], 0, -1, -1, 0).code();
        for (Voicing v : VoicingFinder.find(c, tuning, 40)) if (v.code().equals(code)) return v;
        return VoicingFinder.fingerOnly(frets);
    }

    // ---------------- 調弦と設定 ----------------

    private void chooseTuning() {
        final List<Tuning> all = Tuning.ALL;
        String[] items = new String[all.size()];
        boolean pro = Monetization.isPro(this);
        for (int i = 0; i < items.length; i++) {
            Tuning t = all.get(i);
            items[i] = t.label + "(" + t.openNames() + ")" + (t.pro && !pro ? " 🔒Pro" : "");
        }
        Ui.dialog(this).setTitle("楽器・チューニング").setItems(items, (d, which) -> {
            Tuning t = all.get(which);
            if (!Plan.canUse(t, Monetization.isPro(this))) {
                Monetization.showProDialog(this, t.label + " は Pro 版の機能です。");
                return;
            }
            tuning = t;
            prefs.setTuning(t);
            updateTuningButton();
            board.setTuning(t);
            if (current != null) showChord(current, false);
            if (!capoInput.getText().toString().trim().isEmpty()) calcCapo();
            refreshFavorites();
        }).show();
    }

    private void showSettings() {
        String labelName = label == DiagramLayout.Label.FINGER ? "指番号" : label == DiagramLayout.Label.DEGREE ? "度数(R・3・5…)" : "音名";
        String[] items = {
                "丸の中の表示: " + labelName,
                "左利き表示: " + (lefty ? "オン" : "オフ"),
                "試聴のストローク: " + (prefs.upStroke() ? "アップ" : "ダウン"),
                "このアプリについて",
        };
        Ui.dialog(this).setTitle("設定").setItems(items, (d, which) -> {
            switch (which) {
                case 0:
                    label = label == DiagramLayout.Label.FINGER ? DiagramLayout.Label.DEGREE
                            : label == DiagramLayout.Label.DEGREE ? DiagramLayout.Label.NOTE : DiagramLayout.Label.FINGER;
                    prefs.setLabel(label);
                    break;
                case 1:
                    lefty = !lefty;
                    prefs.setLefty(lefty);
                    board.setLefty(lefty);
                    break;
                case 2:
                    prefs.setUpStroke(!prefs.upStroke());
                    break;
                default:
                    showAbout();
                    return;
            }
            if (current != null) showChord(current, false);
            if (!capoInput.getText().toString().trim().isEmpty()) calcCapo();
            refreshFavorites();
            showSettings();
        }).show();
    }

    private void showAbout() {
        Ui.dialog(this).setTitle("押さえ方図鑑 OsaeChord")
                .setMessage("コード名から押さえ方を自動で探して表示します(どんなルート・分数コードでも)。\n\n"
                        + "・通信しません。入力したコードやお気に入りは端末の中だけに保存されます\n"
                        + "・試聴の音は端末内で合成しています\n\n"
                        + "指番号: 1=人差し指 2=中指 3=薬指 4=小指。太い帯はセーハ(人差し指で複数の弦を押さえる)")
                .setPositiveButton("閉じる", null).show();
    }
}
