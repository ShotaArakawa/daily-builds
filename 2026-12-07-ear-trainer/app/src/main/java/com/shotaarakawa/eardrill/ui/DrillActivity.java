package com.shotaarakawa.eardrill.ui;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.TextView;

import com.shotaarakawa.eardrill.R;
import com.shotaarakawa.eardrill.audio.TonePlayer;
import com.shotaarakawa.eardrill.core.AnswerRecord;
import com.shotaarakawa.eardrill.core.Course;
import com.shotaarakawa.eardrill.core.DrillSession;
import com.shotaarakawa.eardrill.core.Item;
import com.shotaarakawa.eardrill.core.Question;
import com.shotaarakawa.eardrill.core.QuestionGenerator;
import com.shotaarakawa.eardrill.core.ShareText;
import com.shotaarakawa.eardrill.core.TrainingStats;
import com.shotaarakawa.eardrill.data.AnswerDb;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 出題画面: 聴く → 答える → (違ったら聴き比べ) → 次へ。10問で結果表示。 */
public class DrillActivity extends Activity {
    static final String EXTRA_COURSE = "course";

    private Course course;
    private AnswerDb db;
    private TonePlayer player;
    private DrillSession session;
    private boolean japanese;

    private View drillPanel, resultPanel;
    private TextView progressView, feedbackView, scoreView, missedView;
    private GridLayout answers;
    private Button nextButton, compareButton;
    private final List<Button> answerButtons = new ArrayList<>();
    private Item lastChosen;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_drill);
        SystemBars.pad(findViewById(R.id.root));
        course = Course.byId(getIntent().getStringExtra(EXTRA_COURSE));
        db = new AnswerDb(this);
        player = new TonePlayer(this);
        japanese = Texts.japanese(this);

        ((TextView) findViewById(R.id.course_title)).setText(Texts.title(this, course));
        drillPanel = findViewById(R.id.drill_panel);
        resultPanel = findViewById(R.id.result_panel);
        progressView = findViewById(R.id.progress);
        feedbackView = findViewById(R.id.feedback);
        scoreView = findViewById(R.id.score);
        missedView = findViewById(R.id.missed);
        answers = findViewById(R.id.answers);
        nextButton = findViewById(R.id.next);
        compareButton = findViewById(R.id.compare);

        findViewById(R.id.replay).setOnClickListener(v -> player.play(session.current()));
        compareButton.setOnClickListener(v -> playChosenForComparison());
        nextButton.setOnClickListener(v -> goNext());
        findViewById(R.id.again).setOnClickListener(v -> startSession());
        findViewById(R.id.share).setOnClickListener(v -> share());
        findViewById(R.id.home).setOnClickListener(v -> finish());

        buildAnswerButtons();
        startSession();
    }

    private void buildAnswerButtons() {
        List<Item> items = course.items();
        answers.setColumnCount(items.size() <= 4 ? 2 : 3);
        for (Item it : items) {
            Button b = new Button(this);
            b.setText(it.label(japanese));
            b.setAllCaps(false);
            b.setTextSize(16);
            b.setTextColor(getColor(R.color.text));
            b.setBackgroundResource(R.drawable.bg_button);
            b.setStateListAnimator(null);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.height = getResources().getDimensionPixelSize(R.dimen.answer_height);
            int m = getResources().getDimensionPixelSize(R.dimen.gap);
            lp.setMargins(m, m, m, m);
            b.setLayoutParams(lp);
            b.setTag(it);
            b.setOnClickListener(v -> onAnswer((Item) v.getTag()));
            answers.addView(b);
            answerButtons.add(b);
        }
    }

    private void startSession() {
        TrainingStats stats = new TrainingStats(db.loadAll());
        session = new DrillSession(new QuestionGenerator(course, new Random(), stats.scores(course)),
                DrillSession.DEFAULT_LENGTH);
        drillPanel.setVisibility(View.VISIBLE);
        resultPanel.setVisibility(View.GONE);
        showQuestion();
    }

    private void showQuestion() {
        progressView.setText(getString(R.string.question_progress, session.number(), session.length()));
        feedbackView.setText(R.string.listen_and_answer);
        feedbackView.setTextColor(getColor(R.color.muted));
        nextButton.setVisibility(View.INVISIBLE);
        compareButton.setVisibility(View.GONE);
        for (Button b : answerButtons) {
            b.setEnabled(true);
            b.setBackgroundTintList(null);
        }
        player.play(session.current());
    }

    private void onAnswer(Item chosen) {
        if (session.isAnswered()) return;
        Question q = session.current();
        boolean ok = session.answer(chosen);
        lastChosen = chosen;
        db.insert(System.currentTimeMillis(),
                new AnswerRecord(LocalDate.now().toEpochDay(), course.id, q.answer.key(), ok));
        for (Button b : answerButtons) {
            b.setEnabled(false);
            Item it = (Item) b.getTag();
            if (it == q.answer) b.setBackgroundTintList(ColorStateList.valueOf(getColor(R.color.good)));
            else if (it == chosen) b.setBackgroundTintList(ColorStateList.valueOf(getColor(R.color.bad)));
        }
        if (ok) {
            feedbackView.setText(R.string.correct);
            feedbackView.setTextColor(getColor(R.color.good));
        } else {
            feedbackView.setText(getString(R.string.wrong, q.answer.label(japanese)));
            feedbackView.setTextColor(getColor(R.color.bad));
            compareButton.setText(getString(R.string.compare, chosen.label(japanese)));
            compareButton.setVisibility(View.VISIBLE);
        }
        nextButton.setText(session.number() >= session.length() ? R.string.see_result : R.string.next);
        nextButton.setVisibility(View.VISIBLE);
    }

    /** 間違えて選んだ項目を同じ最低音・同じ鳴らし方で鳴らす(聴き比べ)。 */
    private void playChosenForComparison() {
        Question q = session.current();
        int[] off = lastChosen.offsets();
        int low = q.lowest();
        int[] notes = new int[off.length];
        for (int i = 0; i < off.length; i++) notes[i] = low + off[i];
        if (q.notes.length >= 2 && q.notes[0] > q.notes[q.notes.length - 1]) { // 下行なら逆順に
            for (int i = 0; i < notes.length / 2; i++) {
                int t = notes[i];
                notes[i] = notes[notes.length - 1 - i];
                notes[notes.length - 1 - i] = t;
            }
        }
        player.play(notes, q.style);
    }

    private void goNext() {
        if (session.next()) showQuestion();
        else showResult();
    }

    private void showResult() {
        player.stop();
        drillPanel.setVisibility(View.GONE);
        resultPanel.setVisibility(View.VISIBLE);
        TrainingStats stats = new TrainingStats(db.loadAll());
        long today = LocalDate.now().toEpochDay();
        scoreView.setText(getString(R.string.result_score, session.correctCount(), session.length()));
        StringBuilder sb = new StringBuilder();
        sb.append(getString(R.string.result_streak, stats.streak(today)));
        List<Item> missed = session.missedItems();
        if (!missed.isEmpty()) {
            sb.append('\n').append(getString(R.string.result_missed));
            for (int i = 0; i < missed.size(); i++) {
                sb.append(i == 0 ? " " : " / ").append(missed.get(i).label(japanese));
            }
        }
        missedView.setText(sb.toString());
    }

    private void share() {
        long today = LocalDate.now().toEpochDay();
        int streak = new TrainingStats(db.loadAll()).streak(today);
        String text = ShareText.build(japanese, Texts.title(this, course),
                session.correctCount(), session.length(), streak);
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(send, getString(R.string.share)));
    }

    @Override
    protected void onPause() {
        super.onPause();
        player.stop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        player.release();
    }
}
