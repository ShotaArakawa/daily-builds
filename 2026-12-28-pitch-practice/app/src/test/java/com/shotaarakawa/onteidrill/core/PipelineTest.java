package com.shotaarakawa.onteidrill.core;

import static org.junit.Assert.*;

import org.junit.Test;

/** 合成した声で、検出 → ならし → 採点 まで通す。 */
public class PipelineTest {
    private static Timeline five(int root) {
        return Timeline.build(Exercises.byId("five"), root, 90, Timeline.Mode.CALL_RESPONSE);
    }

    @Test public void perfectSingingScoresHigh() {
        Timeline tl = five(48);
        Scorer sc = Sim.score(tl, Sim.following(tl, 0, 0), Scorer.Strictness.NORMAL, false);
        assertTrue("total=" + sc.total(), sc.total() >= 90);
        assertEquals(0, sc.meanCents(), 5);
        for (Scorer.NoteResult n : sc.notes()) assertTrue(n.score() >= 80);
    }

    @Test public void fiftyCentsFlatFailsNormalButMeanShowsIt() {
        Timeline tl = five(48);
        Scorer sc = Sim.score(tl, Sim.following(tl, -50, 0), Scorer.Strictness.NORMAL, false);
        assertTrue("total=" + sc.total(), sc.total() <= 10);
        assertEquals(-50, sc.meanCents(), 6);
        assertTrue(sc.advice().get(0).contains("低め"));
    }

    @Test public void twentyCentsSharpPassesNormalFailsStrict() {
        Timeline tl = five(52);
        assertTrue(Sim.score(tl, Sim.following(tl, 20, 0), Scorer.Strictness.NORMAL, false).total() >= 85);
        assertTrue(Sim.score(tl, Sim.following(tl, 20, 0), Scorer.Strictness.STRICT, false).total() <= 15);
    }

    @Test public void octaveDownCountsOnlyWhenAllowed() {
        // 女性の高さ(C5)のお手本を 1 オクターブ下で歌う
        Timeline tl = five(72);
        assertTrue(Sim.score(tl, Sim.following(tl, 0, -12), Scorer.Strictness.NORMAL, true).total() >= 90);
        assertTrue(Sim.score(tl, Sim.following(tl, 0, -12), Scorer.Strictness.NORMAL, false).total() <= 5);
    }

    @Test public void silenceScoresZeroAndAdvisesMic() {
        Timeline tl = five(48);
        Scorer sc = Sim.score(tl, ms -> Double.NaN, Scorer.Strictness.NORMAL, false);
        assertEquals(0, sc.total());
        assertEquals(0, sc.voicedRatio(), 1e-9);
        assertTrue(sc.advice().get(0).contains("近づけて"));
    }

    @Test public void singingTheGuidePartIsNotScored() {
        // お手本の区間だけ歌って、自分の番は黙っている → 0 点
        Timeline tl = five(48);
        Sim.Voice guideOnly = ms -> {
            for (Timeline.Slot s : tl.slots()) if (!s.scored && ms >= s.startMs && ms < s.endMs) return s.midi;
            return Double.NaN;
        };
        assertEquals(0, Sim.score(tl, guideOnly, Scorer.Strictness.EASY, true).total());
    }

    @Test public void saggingHighNotesDetected() {
        // 高い音ほど低くなる歌い方: ソで −40¢、ドで 0
        Timeline tl = five(48);
        Sim.Voice sag = ms -> {
            for (Timeline.Slot s : tl.scoredSlots()) {
                if (ms >= s.startMs && ms < s.endMs) return s.midi - 0.4 * (s.midi - 48) / 7.0;
            }
            return Double.NaN;
        };
        Scorer sc = Sim.score(tl, sag, Scorer.Strictness.NORMAL, false);
        assertTrue("drift=" + sc.highNoteDrift(), sc.highNoteDrift() <= -15);
        boolean found = false;
        for (String a : sc.advice()) found |= a.contains("高い音ほど");
        assertTrue(found);
    }

    @Test public void lowMaleAndHighFemaleNotesDetectedAccurately() {
        for (int root : new int[]{40, 77}) {
            Timeline tl = Timeline.build(Exercises.byId("long"), root, 90, Timeline.Mode.CALL_RESPONSE);
            Scorer sc = Sim.score(tl, Sim.following(tl, 0, 0), Scorer.Strictness.STRICT, false);
            assertTrue("root=" + root + " total=" + sc.total(), sc.total() >= 90);
        }
    }

    @Test public void guideSynthIsDetectedAtTargetPitch() {
        // お手本の音そのものが、その音として検出される(音源の音程が正しい)
        Timeline tl = Timeline.build(Exercises.byId("arp"), 55, 80, Timeline.Mode.TOGETHER);
        short[] pcm = GuideSynth.render(tl, Sim.SR);
        PitchDetector det = new PitchDetector(Sim.SR, Sim.FRAME);
        float[] frame = new float[Sim.FRAME];
        int checked = 0;
        for (Timeline.Slot s : tl.slots()) {
            int mid = (int) ((s.startMs + s.endMs) / 2 / 1000.0 * Sim.SR);
            for (int i = 0; i < Sim.FRAME; i++) frame[i] = pcm[mid - Sim.FRAME / 2 + i] / 32768f;
            PitchResult r = det.detect(frame);
            assertTrue(r.voiced);
            assertEquals(s.midi, r.midi(), 0.05);
            checked++;
        }
        assertEquals(6, checked);
    }
}
