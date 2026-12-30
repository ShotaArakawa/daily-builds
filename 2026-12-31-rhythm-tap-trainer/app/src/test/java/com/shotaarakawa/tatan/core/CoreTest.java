package com.shotaarakawa.tatan.core;

import static org.junit.Assert.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

public class CoreTest {
    private static final double E = 1e-9;

    // ---- 記法 ----
    @Test public void parsesQuarterAndEighth() {
        Rhythm q = RhythmParser.parse("x x x x");
        assertEquals(4, q.beatsPerBar);
        assertEquals(1, q.bars);
        assertArrayEquals(new double[]{0, 1, 2, 3}, q.onsets, E);
        Rhythm e = RhythmParser.parse("xx xx xx xx");
        assertEquals(8, e.hits());
        assertEquals(0.5, e.onsets[1], E);
        assertTrue(e.onBeat[0]);
        assertFalse(e.onBeat[1]);
    }

    @Test public void parsesTripletsUpbeatsAndBars() {
        Rhythm t = RhythmParser.parse("xxx xxx");
        assertEquals(2, t.beatsPerBar);
        assertEquals(1.0 / 3, t.onsets[1], E);
        assertEquals(2.0 / 3, t.onsets[2], E);
        Rhythm up = RhythmParser.parse("-x -x -x -x");
        assertArrayEquals(new double[]{0.5, 1.5, 2.5, 3.5}, up.onsets, E);
        for (boolean b : up.onBeat) assertFalse(b);
        Rhythm two = RhythmParser.parse("x x - x | x - x x |");
        assertEquals(2, two.bars);
        assertArrayEquals(new double[]{0, 1, 3, 4, 6, 7}, two.onsets, E);
        assertEquals(8, two.divisions.length);
        Rhythm tk = RhythmParser.parse("x--x");
        assertEquals(0.75, tk.onsets[1], E);
    }

    @Test public void acceptsFullWidthAndSymbols() {
        Rhythm r = RhythmParser.parse("ｘｘ　ーｘ｜●・　○○");
        assertEquals(2, r.bars);
        assertArrayEquals(new double[]{0, 0.5, 1.5, 2, 3, 3.5}, r.onsets, E);
    }

    @Test public void rejectsBadInput() {
        String[] bad = {"", "   ", "- - - -", "x x x | x x", "x y x x", "xxxxxxxxx", "x|x|x|x|x", null};
        for (String b : bad) {
            try {
                RhythmParser.parse(b);
                fail("通ってしまった: " + b);
            } catch (IllegalArgumentException ok) {
                assertNotNull(ok.getMessage());
            }
        }
    }

    @Test public void libraryIsValid() {
        List<Rhythm> all = Rhythms.all();
        assertEquals(16, all.size());
        Set<String> ids = new HashSet<>();
        int free = 0;
        for (Rhythm r : all) {
            assertTrue(ids.add(r.id));
            if (r.free) free++;
            assertTrue(r.level >= 1 && r.level <= 5);
            assertEquals(4, r.beatsPerBar);
            assertFalse(r.name.isEmpty());
        }
        assertEquals(6, free);
        for (int i = 0; i < 6; i++) assertTrue(all.get(i).free);
        assertEquals(5, Rhythms.byId("clave").hits());
        assertEquals(2, Rhythms.byId("clave").bars);
        assertNull(Rhythms.byId("nope"));
    }

    // ---- 時間割 ----
    @Test public void drillTimeline() {
        Rhythm e = Rhythms.byId("e");
        Timeline tl = Timeline.drill(e, 120, 2, false);
        assertEquals(500, tl.beatMs, E);
        assertEquals(3, tl.barRoles.length);
        assertEquals(16, tl.expected.length);
        assertEquals(2000, tl.expected[0], E);
        assertEquals(2250, tl.expected[1], E);
        assertEquals(2000, tl.judgeStartMs, E);
        assertEquals(6000, tl.endMs, E);
        assertEquals(12, tl.clicks.size()); // カウント 4 + 4 × 2
        assertEquals(Timeline.COUNT, tl.clicks.get(0).kind);
        assertEquals(Timeline.ACCENT, tl.clicks.get(4).kind);
        assertEquals(0, tl.expectedLoop[7]);
        assertEquals(1, tl.expectedLoop[8]);
        assertEquals(2, tl.loops());
        assertFalse(tl.inJudgeRange(1000));
        assertTrue(tl.inJudgeRange(1900));
    }

    @Test public void guideBarsAreNotJudged() {
        Rhythm q = Rhythms.quarter();
        Timeline tl = Timeline.drill(q, 60, 1, true);
        assertEquals(3, tl.barRoles.length);
        assertEquals(Timeline.BAR_GUIDE, tl.barRoles[1]);
        assertEquals(4, tl.expected.length);
        assertEquals(8000, tl.expected[0], E);
        int guides = 0;
        for (Timeline.Click c : tl.clicks) if (c.kind == Timeline.GUIDE) { guides++; assertTrue(c.timeMs >= 4000 && c.timeMs < 8000); }
        assertEquals(4, guides);
        assertEquals(8000, tl.judgeStartMs, E);
        assertFalse(tl.inJudgeRange(7000)); // お手本の間に叩いても数えない
    }

    @Test public void gapTimelineHasSilentBars() {
        Timeline tl = Timeline.gap(Rhythms.quarter(), 100, 2, 2, 2);
        assertEquals(9, tl.barRoles.length);
        assertEquals(32, tl.expected.length);
        int silent = 0;
        for (boolean b : tl.expectedSilent) if (b) silent++;
        assertEquals(16, silent);
        for (Timeline.Click c : tl.clicks) {
            int bar = tl.barAt(c.timeMs);
            assertNotEquals("クリックなしの小節に音がある", Timeline.BAR_SILENT, tl.barRoles[bar]);
        }
        assertEquals(4 + 16, tl.clicks.size());
        assertTrue(tl.expectedSilent[8]);
        assertFalse(tl.expectedSilent[16]);
    }

    @Test public void twoBarPatternAlternatesInGap() {
        Rhythm rest = Rhythms.byId("rest");
        Timeline tl = Timeline.gap(rest, 120, 1, 1, 2);
        assertArrayEquals(new int[]{-1, 0, 1, 0, 1}, tl.barPattern);
        assertEquals(12, tl.expected.length);
        assertEquals(2, tl.loops());
    }

    @Test public void positionHelpers() {
        Timeline tl = Timeline.drill(Rhythms.byId("rest"), 120, 2, false);
        // 1 小節 = 2000ms。カウントの間は -1
        assertEquals(-1, tl.patternPos(500), E);
        assertEquals(0, tl.patternPos(2000), E);
        assertEquals(0.75, tl.patternPos(5000), E);
        assertEquals(0, tl.loopAt(3000));
        assertEquals(1, tl.loopAt(7000));
        assertEquals(-1, tl.barAt(-1));
        assertEquals(-1, tl.barAt(tl.endMs));
        assertEquals(2, tl.beatInBar(3000));
    }

    // ---- 対応づけ ----
    @Test public void matcherPerfectAndOffsets() {
        double[] ex = {0, 500, 1000, 1500};
        TapMatcher.Match m = TapMatcher.match(ex, new double[]{10, 490, 1030, 1480}, 220);
        assertArrayEquals(new double[]{10, -10, 30, -20}, m.offsets, E);
        assertEquals(0, m.extra);
        assertEquals(0, m.missed);
    }

    @Test public void matcherMissAndExtra() {
        double[] ex = {0, 500, 1000, 1500};
        TapMatcher.Match m = TapMatcher.match(ex, new double[]{5, 1002, 1004, 1495, 3000}, 220);
        assertTrue(Double.isNaN(m.offsets[1]));
        assertEquals(1, m.missed);
        assertEquals(2, m.extra); // 1000 への 2 回目と、遠い 3000
        assertEquals(2.0, m.offsets[2], E);
    }

    @Test public void matcherDoesNotSwapFastNotes() {
        // 200 BPM の 16 分 = 75ms 間隔。全部 25ms 遅れても隣と取り違えない
        double[] ex = new double[16];
        double[] taps = new double[16];
        for (int i = 0; i < 16; i++) { ex[i] = i * 75; taps[i] = i * 75 + 25; }
        TapMatcher.Match m = TapMatcher.match(ex, taps, 220);
        for (double o : m.offsets) assertEquals(25, o, E);
        // 受付幅は間隔の半分(37.5ms)。40ms 遅れると次の音に近いので対応しない
        taps[3] = ex[3] + 40;
        m = TapMatcher.match(ex, taps, 220);
        assertTrue(Double.isNaN(m.offsets[3]));
        assertEquals(25, m.offsets[4], E); // 次の音は自分のタップを取る
        assertEquals(1, m.extra);
    }

    // ---- 採点 ----
    private static Scorer.Result run(Timeline tl, Sim s) { return Scorer.score(tl, s.taps(tl), Scorer.Strictness.NORMAL); }

    private static boolean has(Scorer.Result r, String word) {
        for (String a : r.advice) if (a.contains(word)) return true;
        return false;
    }

    @Test public void perfectIs100() {
        Timeline tl = Timeline.drill(Rhythms.byId("e"), 100, 2, false);
        Scorer.Result r = run(tl, new Sim());
        assertEquals(100, r.score);
        assertEquals(16, r.great);
        assertEquals(0, r.missed);
        assertEquals(0, r.meanMs, E);
        assertTrue(r.passed());
        assertTrue(has(r, "BPM を 5 上げ"));
    }

    @Test public void lateDraggingIsDetected() {
        Timeline tl = Timeline.drill(Rhythms.byId("q"), 90, 4, false);
        Sim s = new Sim();
        s.bias = 50;
        Scorer.Result r = run(tl, s);
        assertTrue("score " + r.score, r.score <= 70 && r.score >= 60); // 50ms 遅れ: (1-(50-30)/60)=0.667
        assertEquals(50, r.meanMs, 1e-6);
        assertTrue(has(r, "もたり"));
        assertFalse(r.passed());
    }

    @Test public void earlyRushingIsDetected() {
        Timeline tl = Timeline.drill(Rhythms.byId("q"), 90, 4, false);
        Sim s = new Sim();
        s.bias = -25;
        s.jitter = 5;
        Scorer.Result r = run(tl, s);
        assertTrue(r.meanMs < -20);
        assertTrue(has(r, "走り"));
        assertTrue(r.score >= 85); // ぴったり幅(30ms)の中なので点は高い
    }

    @Test public void lateUpbeatsAreDetected() {
        Timeline tl = Timeline.drill(Rhythms.byId("e"), 90, 4, false);
        Sim s = new Sim();
        s.offBeatBias = 35;
        Scorer.Result r = run(tl, s);
        assertEquals(0, r.onBeatMeanMs, E);
        assertEquals(35, r.offBeatMeanMs, E);
        assertTrue(has(r, "裏の音が遅れ"));
        // リズムの音ごとの平均: 表 0、裏 35
        assertEquals(0, r.perNoteMeanMs[0], E);
        assertEquals(35, r.perNoteMeanMs[1], E);
    }

    @Test public void rushingWhenClickStopsIsDetected() {
        Timeline tl = Timeline.gap(Rhythms.quarter(), 100, 2, 2, 3);
        Sim s = new Sim();
        s.silentDriftPerBeat = -8; // 1 拍ごとに 8ms ずつ早くなる
        s.jitter = 3;
        Scorer.Result r = run(tl, s);
        assertTrue(r.silentMeanMs < -20);
        assertEquals(0, r.clickMeanMs, 10);
        assertTrue(has(r, "クリックが消えると走ります"));
        Sim d = new Sim();
        d.silentDriftPerBeat = 8;
        Scorer.Result r2 = run(tl, d);
        assertTrue(has(r2, "クリックが消えるともたります"));
    }

    @Test public void spreadIsDetected() {
        Timeline tl = Timeline.drill(Rhythms.byId("q"), 80, 6, false);
        Sim s = new Sim();
        s.jitter = 45;
        s.seed = 7;
        Scorer.Result r = run(tl, s);
        assertTrue(r.spreadMs > 36);
        assertTrue(has(r, "ばらつき"));
        assertTrue(r.score < 85);
    }

    @Test public void noTapsAndMisses() {
        Timeline tl = Timeline.drill(Rhythms.byId("q"), 80, 2, false);
        Scorer.Result r = Scorer.score(tl, new double[0], Scorer.Strictness.NORMAL);
        assertEquals(0, r.score);
        assertEquals(8, r.missed);
        assertTrue(Double.isNaN(r.meanMs));
        assertTrue(has(r, "拾えません"));
        Sim s = new Sim();
        s.missRate = 0.5;
        s.seed = 3;
        Scorer.Result r2 = run(tl, s);
        assertTrue(r2.missed >= 3);
        assertTrue(has(r2, "叩けていない音"));
    }

    @Test public void extraTapsCostPoints() {
        Timeline tl = Timeline.drill(Rhythms.byId("q"), 60, 2, false);
        Sim s = new Sim();
        s.extraTaps = 2;
        Scorer.Result r = run(tl, s);
        assertEquals(2, r.extra);
        assertEquals(Math.round(100 - 50.0 * 2 / 8), r.score);
    }

    @Test public void tapsDuringCountInAreIgnored() {
        Timeline tl = Timeline.drill(Rhythms.byId("q"), 60, 1, false);
        double[] taps = {0, 1000, 2000, 3000, 4000, 5000, 6000, 7000};
        Scorer.Result r = Scorer.score(tl, taps, Scorer.Strictness.NORMAL);
        assertEquals(100, r.score);
        assertEquals(0, r.extra);
    }

    @Test public void strictnessOrder() {
        Timeline tl = Timeline.drill(Rhythms.byId("e"), 90, 4, false);
        Sim s = new Sim();
        s.jitter = 22;
        s.seed = 11;
        double[] taps = s.taps(tl);
        int easy = Scorer.score(tl, taps, Scorer.Strictness.EASY).score;
        int normal = Scorer.score(tl, taps, Scorer.Strictness.NORMAL).score;
        int hard = Scorer.score(tl, taps, Scorer.Strictness.HARD).score;
        assertTrue(easy + " " + normal + " " + hard, easy > normal && normal > hard);
        assertEquals(0, Scorer.judge(10, Scorer.Strictness.NORMAL));
        assertEquals(1, Scorer.judge(-50, Scorer.Strictness.NORMAL));
        assertEquals(2, Scorer.judge(70, Scorer.Strictness.NORMAL));
        assertEquals(3, Scorer.judge(Double.NaN, Scorer.Strictness.NORMAL));
        assertEquals(0, Scorer.points(90, Scorer.Strictness.NORMAL), E);
    }

    @Test public void adviceIsAtMostThree() {
        Timeline tl = Timeline.gap(Rhythms.byId("e"), 120, 1, 1, 4);
        Sim s = new Sim();
        s.bias = 30;
        s.offBeatBias = 40;
        s.jitter = 60;
        s.silentDriftPerBeat = -10;
        s.missRate = 0.4;
        s.extraTaps = 5;
        Scorer.Result r = run(tl, s);
        assertTrue(r.advice.size() >= 1 && r.advice.size() <= 3);
    }

    @Test public void everyLibraryRhythmScores100WhenPerfect() {
        for (Rhythm rh : Rhythms.all()) {
            for (int bpm : new int[]{60, 120, 180}) {
                Timeline tl = Timeline.drill(rh, bpm, 2, true);
                Scorer.Result r = Scorer.score(tl, tl.expected.clone(), Scorer.Strictness.HARD);
                assertEquals(rh.id + "@" + bpm, 100, r.score);
            }
        }
    }

    // ---- タイミング調整 ----
    @Test public void calibrationFindsLatency() {
        Timeline tl = Calibration.timeline();
        Sim s = new Sim();
        s.bias = 85;
        s.jitter = 12;
        s.seed = 5;
        double[] raw = s.taps(tl);
        Integer lat = Calibration.compute(tl, raw);
        assertNotNull(lat);
        assertEquals(85, lat, 10);
        Scorer.Result before = Scorer.score(tl, raw, Scorer.Strictness.NORMAL);
        Scorer.Result after = Scorer.score(tl, Calibration.apply(raw, lat), Scorer.Strictness.NORMAL);
        assertTrue(before.score < 30);
        assertTrue(after.score > 85);
        assertNull(Calibration.compute(tl, new double[]{2000, 2667}));
    }

    @Test public void ladder() {
        assertEquals(105, Ladder.next(100, 90));
        assertEquals(100, Ladder.next(100, 70));
        assertEquals(95, Ladder.next(100, 30));
        assertEquals(240, Ladder.next(240, 100));
        assertEquals(40, Ladder.next(40, 0));
    }

    // ---- 音 ----
    @Test public void clicksStartOnExactFrame() {
        Timeline tl = Timeline.drill(Rhythms.quarter(), 120, 1, false);
        int sr = 48000;
        ClickRenderer cr = new ClickRenderer(tl.clicks, tl.endMs, sr, 4800, true);
        int total = (int) cr.endFrame() + 100;
        float[] all = new float[total];
        float[] buf = new float[256];
        long pos = 0;
        while (pos < total) {
            int n = (int) Math.min(256, total - pos);
            cr.render(buf, pos, n);
            System.arraycopy(buf, 0, all, (int) pos, n);
            pos += n;
        }
        // 2 拍目のクリック = 4800 + 0.5 秒
        int f = 4800 + 24000;
        assertEquals(0f, all[f - 1], 0f);
        assertNotEquals(0f, all[f + 3], 0f);
        // バッファ 1 つで一気に書いても同じ
        ClickRenderer one = new ClickRenderer(tl.clicks, tl.endMs, sr, 4800, true);
        float[] big = new float[total];
        one.render(big, 0, total);
        assertArrayEquals(big, all, 1e-6f);
        assertFalse(one.render(new float[16], total, 16));
        float max = 0;
        for (float v : all) max = Math.max(max, Math.abs(v));
        assertTrue(max <= 1f && max > 0.3f);
    }

    @Test public void guideSoundCanBeMuted() {
        Timeline tl = Timeline.drill(Rhythms.quarter(), 120, 1, true);
        int sr = 8000;
        ClickRenderer cr = new ClickRenderer(tl.clicks, tl.endMs, sr, 0, false);
        float[] all = new float[(int) cr.endFrame()];
        cr.render(all, 0, all.length);
        ClickRenderer on = new ClickRenderer(tl.clicks, tl.endMs, sr, 0, true);
        float[] all2 = new float[all.length];
        on.render(all2, 0, all2.length);
        double e1 = 0, e2 = 0;
        for (int i = 0; i < all.length; i++) { e1 += all[i] * all[i]; e2 += all2[i] * all2[i]; }
        assertTrue(e2 > e1 * 1.2);
        float[] snd = ClickSynth.render(Timeline.ACCENT, sr);
        assertEquals(0f, snd[0], 1e-6f);
    }

    // ---- 記録 ----
    @Test public void sessionRoundTrip() {
        Session s = new Session("2026-12-31", 123L, "e", 100, "drill", 88, -12.34, 20.0);
        Session b = Session.parse(s.toLine());
        assertEquals("e", b.rhythmId);
        assertEquals(88, b.score);
        assertEquals(-12.3, b.meanMs, 1e-9);
        Session nan = Session.parse(new Session("2026-12-31", 1, "q", 60, "gap", 0, Double.NaN, 0).toLine());
        assertTrue(Double.isNaN(nan.meanMs));
        assertNull(Session.parse("broken"));
        assertNull(Session.parse("a\tb\tc\td\te\tf\tg\th"));
    }

    @Test public void stats() {
        LocalDate today = LocalDate.of(2026, 12, 31);
        List<Session> l = new ArrayList<>();
        l.add(new Session("2026-12-28", 0, "q", 80, "drill", 70, 0, 0));
        l.add(new Session("2026-12-29", 0, "q", 90, "drill", 90, 0, 0));
        l.add(new Session("2026-12-30", 0, "q", 100, "drill", 80, 0, 0));
        l.add(new Session("2026-12-30", 0, "q", 95, "gap", 95, 0, 0));
        assertEquals(0, Stats.todayCount(l, today));
        assertEquals(3, Stats.streak(l, today)); // 今日まだでも昨日まで続いている
        l.add(new Session("2026-12-31", 0, "q", 105, "drill", 86, 0, 0));
        assertEquals(1, Stats.todayCount(l, today));
        assertEquals(4, Stats.streak(l, today));
        assertEquals(105, Stats.bestPassedBpm(l, "q", "drill"));
        assertEquals(95, Stats.bestPassedBpm(l, "q", "gap"));
        assertEquals(0, Stats.bestPassedBpm(l, "e", "drill"));
        double[] avg = Stats.dailyAverage(l, today, 7);
        assertEquals(7, avg.length);
        assertEquals(86, avg[6], E);
        assertEquals(87.5, avg[5], E);
        assertTrue(Double.isNaN(avg[0]));
        assertEquals(0, Stats.streak(new ArrayList<>(), today));
    }

    @Test public void formatting() {
        assertEquals("+12ms", Format.ms(12.2));
        assertEquals("−8ms", Format.ms(-7.6));
        assertEquals("±0ms", Format.ms(0.3));
        assertEquals("–", Format.ms(Double.NaN));
        assertEquals("+20ms 遅い", Format.lateEarly(20));
        assertEquals("ほぼぴったり", Format.lateEarly(-1));
        assertEquals("●●●○○", Format.level(3));
        assertEquals("1分05秒", Format.duration(65));
        assertTrue(Format.share("8分音符", 100, 92, -4).contains("92 点"));
    }
}
