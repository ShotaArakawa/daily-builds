package com.shotaarakawa.onteidrill.core;

import static org.junit.Assert.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class CoreTest {
    private static final ZoneId JST = ZoneId.of("Asia/Tokyo");

    // ---- 音名 ----
    @Test public void doremiNames() {
        assertEquals("ド", Notes.doremi(60));
        assertEquals("ファ#", Notes.doremi(66));
        assertEquals("シ", Notes.doremi(47));
        assertEquals("高いド", Notes.movableDo(12));
        assertEquals("低いソ", Notes.movableDo(-5));
        assertEquals("ミ", Notes.movableDo(4));
    }

    @Test public void karaokeAndScientific() {
        assertEquals("mid2C", Notes.karaoke(60));
        assertEquals("hiA", Notes.karaoke(69));
        assertEquals("C4", Notes.scientific(60));
        assertEquals(69, Notes.parse("hiA"));
        assertEquals(67, Notes.parse("ｍｉｄ２Ｇ"));  // mid2 は A3〜G#4
    }

    // ---- メニュー ----
    @Test public void exercisesShape() {
        assertEquals(8, Exercises.all().size());
        int free = 0;
        for (Exercise e : Exercises.all()) {
            if (e.free) free++;
            assertEquals(0, e.lowest());
            assertTrue(e.highest() <= 12);
            // 全メニューがどのプリセット音域にも収まる
            for (VoiceRange r : VoiceRange.PRESETS) {
                int root = r.suggestedRoot(e);
                assertTrue(e.id + "/" + r.id, r.fits(e, root));
            }
        }
        assertEquals(3, free);
        assertEquals("ド レ ミ ファ ソ ファ ミ レ ド", Exercises.byId("five").doremiPreview());
        assertEquals(10.0, Exercises.byId("five").totalBeats(), 1e-9);
        assertNull(Exercises.byId("nope"));
    }

    @Test public void longPreviewIsShortened() {
        String p = Exercises.byId("chroma").doremiPreview();
        assertTrue(p, p.contains("…"));
        assertTrue(p.startsWith("ド ド# レ"));
        assertTrue(p.endsWith("ド# ド"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void exerciseRejectsMismatchedBeats() {
        new Exercise("x", "x", "", new int[]{0, 2}, new double[]{1}, true);
    }

    // ---- 自分のメニュー ----
    @Test public void parseDoremi() {
        assertArrayEquals(new int[]{0, 2, 4, 5, 7}, PatternParser.parse("ドレミファソ"));
        assertArrayEquals(new int[]{0, 4, 7, 12}, PatternParser.parse("ド ミ ソ 高いド"));
        assertArrayEquals(new int[]{0, 4, 7, 12}, PatternParser.parse("ド・ミ・ソ・ド'"));
        assertArrayEquals(new int[]{-5, 0}, PatternParser.parse("ソ, ド"));
        assertArrayEquals(new int[]{0, 3, 6}, PatternParser.parse("ド レ# ファ#"));
        assertArrayEquals(new int[]{0, 1}, PatternParser.parse("ド　レ♭"));
    }

    @Test public void parseNumbers() {
        assertArrayEquals(new int[]{0, 2, 4, 5, 7}, PatternParser.parse("0 2 4 5 7"));
        assertArrayEquals(new int[]{0, 4, 7, 12}, PatternParser.parse("０,４,７,１２"));
        assertArrayEquals(new int[]{0, -3, 0}, PatternParser.parse("0 -3 0"));
    }

    @Test public void parseRejectsBadInput() {
        assertNull(PatternParser.parse(""));
        assertNull(PatternParser.parse(null));
        assertNull(PatternParser.parse("ドレミX"));
        assertNull(PatternParser.parse("0 30"));      // 音域外
        assertNull(PatternParser.parse("0 a 2"));
        StringBuilder many = new StringBuilder();
        for (int i = 0; i < 30; i++) many.append("ド");
        assertNull(PatternParser.parse(many.toString()));
        Exercise e = PatternParser.toExercise(PatternParser.parse("ドミソ"));
        assertEquals(3, e.size());
        assertEquals(2.0, e.beats(2), 1e-9);
        assertFalse(e.free);
    }

    // ---- 音域 ----
    @Test public void suggestedRootAndBounds() {
        VoiceRange male = VoiceRange.preset("male"); // 45..65
        Exercise five = Exercises.byId("five");      // 0..7
        int[] b = male.rootBounds(five);
        assertEquals(45, b[0]);
        assertEquals(58, b[1]);
        int root = male.suggestedRoot(five);
        assertEquals(49, root);   // 45 + round(13/3)
        assertTrue(male.fits(five, 58));
        assertFalse(male.fits(five, 59));
        assertEquals("male", VoiceRange.preset("unknown").id);
    }

    @Test public void customRangeFixesOrder() {
        VoiceRange r = VoiceRange.custom(70, 50);
        assertEquals(50, r.low);
        assertEquals(70, r.high);
        assertEquals(55, VoiceRange.custom(50, 51).high);
    }

    @Test public void ladderGoesUpAndBack() {
        VoiceRange male = VoiceRange.preset("male");
        Exercise five = Exercises.byId("five");
        assertArrayEquals(new int[]{55, 56, 57, 58, 57, 56, 55}, male.ladder(five, 55, true));
        assertArrayEquals(new int[]{55, 56, 57, 58}, male.ladder(five, 55, false));
        // 上端より上から始めても 1 回はやる
        assertArrayEquals(new int[]{60}, male.ladder(five, 60, true));
        // 最大 12 段
        assertEquals(13, VoiceRange.custom(30, 90).ladder(five, 30, false).length);
    }

    // ---- 時間割 ----
    @Test public void callResponseTimeline() {
        Exercise five = Exercises.byId("five");
        Timeline tl = Timeline.build(five, 48, 120, Timeline.Mode.CALL_RESPONSE); // 1 拍 500ms
        assertEquals(18, tl.slots().size());
        assertEquals(9, tl.scoredSlots().size());
        Timeline.Slot g0 = tl.slots().get(0);
        assertFalse(g0.scored);
        assertTrue(g0.sounding);
        assertEquals(Timeline.LEAD_IN_MS, g0.startMs);
        // お手本 10 拍 = 5000ms、1 拍あけて歌い始め
        assertEquals(600 + 5000 + 500, tl.singStartMs);
        Timeline.Slot s0 = tl.scoredSlots().get(0);
        assertEquals(tl.singStartMs, s0.startMs);
        assertFalse(s0.sounding);
        assertEquals(55, tl.scoredSlots().get(4).midi);
        assertEquals(tl.singStartMs + 5000 + Timeline.TAIL_MS, tl.totalMs);
        assertSame(s0, tl.at(s0.startMs + 10));
        assertNull(tl.at(tl.singStartMs - 10));
        assertEquals(48, tl.lowestMidi());
        assertEquals(55, tl.highestMidi());
    }

    @Test public void togetherTimeline() {
        Exercise arp = Exercises.byId("arp");
        Timeline tl = Timeline.build(arp, 60, 60, Timeline.Mode.TOGETHER); // 1 拍 1000ms
        assertEquals(6, tl.slots().size());
        assertFalse(tl.slots().get(0).scored);
        assertEquals(60, tl.slots().get(0).midi);
        assertEquals(600 + 1000 + 1000, tl.singStartMs);
        for (Timeline.Slot s : tl.scoredSlots()) assertTrue(s.sounding);
    }

    @Test(expected = IllegalArgumentException.class)
    public void timelineRejectsBadBpm() {
        Timeline.build(Exercises.byId("long"), 60, 10, Timeline.Mode.TOGETHER);
    }

    // ---- 採点(直接フレームを入れる) ----
    @Test public void scorerGraceWindows() {
        Timeline tl = Timeline.build(Exercises.byId("long"), 60, 60, Timeline.Mode.CALL_RESPONSE); // 4000ms の 1 音
        Timeline.Slot s = tl.scoredSlots().get(0);
        Scorer sc = new Scorer(tl, Scorer.Strictness.NORMAL, false);
        sc.add(s.startMs + 50, 62);         // 入りの 150ms は数えない
        sc.add(s.endMs - 20, 62);           // 終わりの 80ms も数えない
        sc.add(s.startMs - 100, 62);        // 区間外
        assertEquals(0, sc.notes().get(0).frames());
        for (int i = 0; i < 10; i++) sc.add(s.startMs + 500 + i * 100, i < 7 ? 60.2 : Double.NaN);
        assertEquals(10, sc.notes().get(0).frames());
        assertEquals(70, sc.total());
        assertEquals(0.7, sc.voicedRatio(), 1e-9);
        assertEquals(20, sc.meanCents(), 1e-6);
    }

    @Test public void centsFolding() {
        assertEquals(-1200, Scorer.cents(48, 60, false), 1e-9);
        assertEquals(0, Scorer.cents(48, 60, true), 1e-9);
        assertEquals(30, Scorer.cents(48.3, 60, true), 1e-6);
        assertEquals(-500, Scorer.cents(55, 60, true), 1e-6);
        assertEquals(500, Scorer.cents(53, 60, true), 1e-6); // 7 半音下 = 5 半音上に折りたたむ
    }

    @Test public void farFramesDoNotSkewTendency() {
        Timeline tl = Timeline.build(Exercises.byId("long"), 60, 60, Timeline.Mode.CALL_RESPONSE);
        Timeline.Slot s = tl.scoredSlots().get(0);
        Scorer sc = new Scorer(tl, Scorer.Strictness.NORMAL, false);
        sc.add(s.startMs + 500, 59.9);
        sc.add(s.startMs + 600, 67);   // 7 半音ずれ(別の音) → 傾向に入れない
        assertEquals(-10, sc.meanCents(), 1e-6);
        assertEquals(50, sc.total());
    }

    @Test public void grades() {
        assertEquals("ぴったり!", Scorer.grade(95));
        assertEquals("いい感じ", Scorer.grade(80));
        assertEquals("あと少し", Scorer.grade(50));
        assertEquals("ゆっくり確認しよう", Scorer.grade(10));
    }

    @Test public void weakestNoteAdvice() {
        Timeline tl = Timeline.build(Exercises.byId("arp"), 60, 60, Timeline.Mode.CALL_RESPONSE);
        Scorer sc = new Scorer(tl, Scorer.Strictness.NORMAL, false);
        for (Timeline.Slot s : tl.scoredSlots()) {
            for (long t = s.startMs + 300; t < s.endMs - 100; t += 50) {
                sc.add(t, s.index == 2 ? s.midi - 0.8 : s.midi);   // 3 音目のソだけ外す
            }
        }
        assertEquals(2, sc.weakest().slot.index);
        boolean found = false;
        for (String a : sc.advice()) found |= a.contains("3音目の「ソ」");
        assertTrue(sc.advice().toString(), found);
    }

    // ---- ならし ----
    @Test public void smootherRemovesSingleOctaveJump() {
        PitchSmoother sm = new PitchSmoother();
        sm.push(60);
        sm.push(60.1);
        assertEquals(60.1, sm.push(72), 1e-9);   // 1 フレームだけの跳びは無視
        assertEquals(60.1, sm.push(60.1), 1e-9);
        assertEquals(60.1, sm.push(Double.NaN), 1e-9);  // 1 回の無声は保つ
        assertTrue(Double.isNaN(sm.push(Double.NaN)));  // 2 回で無声
        assertEquals(64, sm.push(64), 1e-9);            // やり直し直後はそのまま
        assertEquals(2, PitchSmoother.median(3, 1, 2), 1e-9);
    }

    // ---- お手本の音 ----
    @Test public void guideSynthSilenceAndNoClip() {
        Timeline tl = Timeline.build(Exercises.byId("five"), 48, 120, Timeline.Mode.CALL_RESPONSE);
        short[] pcm = GuideSynth.render(tl, 44100);
        assertEquals((int) Math.ceil(tl.totalMs / 1000.0 * 44100), pcm.length);
        int peak = 0;
        for (short v : pcm) peak = Math.max(peak, Math.abs(v));
        assertTrue(peak < 32000 && peak > 8000);
        // 頭(リードイン)は無音、自分が歌う区間も無音(合図の後)
        assertEquals(0, maxAbs(pcm, 0, 500));
        Timeline.Slot s = tl.scoredSlots().get(3);
        assertEquals(0, maxAbs(pcm, s.startMs, s.endMs));
        // 歌い始めの前に合図音
        assertTrue(maxAbs(pcm, tl.singStartMs - 250, tl.singStartMs - 100) > 3000);
        // 音の頭はゼロから立ち上がる(プチッと鳴らない)
        int a = (int) Math.round(tl.slots().get(0).startMs / 1000.0 * 44100);
        assertTrue(Math.abs(pcm[a]) < 50);
    }

    private static int maxAbs(short[] pcm, long fromMs, long toMs) {
        int a = (int) (fromMs / 1000.0 * 44100), b = (int) (toMs / 1000.0 * 44100);
        int m = 0;
        for (int i = a; i < b; i++) m = Math.max(m, Math.abs(pcm[i]));
        return m;
    }

    // ---- 記録 ----
    private static long at(int y, int mo, int d, int h) {
        return ZonedDateTime.of(y, mo, d, h, 0, 0, 0, JST).toInstant().toEpochMilli();
    }

    @Test public void sessionRoundTrip() {
        Session s = new Session(at(2026, 12, 28, 10), "five", 48, 87, -12.34);
        Session p = Session.parse(s.toLine());
        assertEquals(s.at, p.at);
        assertEquals("five", p.exerciseId);
        assertEquals(48, p.root);
        assertEquals(87, p.score);
        assertEquals(-12.3, p.meanCents, 1e-9);
        Session n = Session.parse(new Session(1, "long", 60, 0, Double.NaN).toLine());
        assertTrue(Double.isNaN(n.meanCents));
        assertEquals(100, new Session(1, "x", 1, 150, 0).score);
        List<Session> all = Session.parseAll(s.toLine() + "\n壊れた行\n\n1\tlong\t60\tabc\n" + n.toLine());
        assertEquals(2, all.size());
    }

    @Test public void streakAndAverages() {
        List<Session> all = new ArrayList<>();
        all.add(new Session(at(2026, 12, 25, 21), "five", 48, 60, 0));
        all.add(new Session(at(2026, 12, 26, 8), "five", 48, 70, 0));
        all.add(new Session(at(2026, 12, 27, 23), "five", 48, 80, 0));
        all.add(new Session(at(2026, 12, 27, 23), "arp", 48, 91, 0));
        LocalDate today = LocalDate.of(2026, 12, 28);
        assertEquals(3, Stats.streak(all, today, JST));           // 今日まだでも昨日まで続いていれば途切れない
        all.add(new Session(at(2026, 12, 28, 7), "long", 48, 50, 0));
        assertEquals(4, Stats.streak(all, today, JST));
        assertEquals(0, Stats.streak(all, LocalDate.of(2027, 1, 2), JST));
        assertEquals(2, Stats.countOn(all, LocalDate.of(2026, 12, 27), JST));
        assertEquals(86, Stats.averageOn(all, LocalDate.of(2026, 12, 27), JST));
        assertEquals(80, Stats.best(all, "five"));
        assertEquals(-1, Stats.best(all, "chroma"));
        assertArrayEquals(new int[]{-1, 60, 70, 86, 50}, Stats.dailyAverages(all, today, JST, 5));
    }

    // ---- 表示 ----
    @Test public void formatting() {
        assertEquals("+12¢", Format.cents(12.4));
        assertEquals("−8¢", Format.cents(-7.6));
        assertEquals("±0¢", Format.cents(0.3));
        assertEquals("—", Format.cents(Double.NaN));
        assertEquals("ラ  A3(mid2A)  +10¢", Format.sung(57.1));
        assertEquals("ソ  G#3(mid1G#)  −35¢", Format.sung(55.65, 49));  // 主音 C#3 をドとして数える
        assertEquals("ド = C4(mid2C)", Format.root(60));
        assertEquals("今日の1回目をやってみよう", Format.summary(0, 0));
        assertEquals("今日 0 回 / 3日連続", Format.summary(0, 3));
        assertTrue(Format.shareText("5音スケール", 92, 60).contains("92 点"));
    }

    @Test public void plan() {
        assertTrue(Plan.canUse(Exercises.byId("five"), false));
        assertFalse(Plan.canUse(Exercises.byId("chroma"), false));
        assertTrue(Plan.canUse(Exercises.byId("chroma"), true));
        assertFalse(Plan.canLadder(false));
        assertEquals(7, Plan.historyDays(false));
        assertEquals(30, Plan.historyDays(true));
    }
}
