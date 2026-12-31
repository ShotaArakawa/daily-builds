// 出品用スクリーンショットを書き出す小さなツール(合成のビートを 4 秒流し込んだ直後の画面を PNG に)
// cmake -DATSU_BUILD_SNAPSHOT=ON でビルド → xvfb-run ./AtsuSnapshot out.png [ATSU 0〜100] [match|learn]
// learn: AUTO TARGET(Pro)を実際に動かし、録音 → 解析 → ATSU が目標に合うところまでを確認する
#include "../Source/PluginProcessor.h"
#include "../Source/PluginEditor.h"
#include <random>

// 120BPM: キック・ベース・ハット・スネア・和音
static void sample (double t, std::mt19937& rng, float& l, float& r)
{
    static std::normal_distribution<float> nd (0.0f, 1.0f);
    static float hpIn = 0, hpOut = 0;
    const double pi2 = 2 * juce::MathConstants<double>::pi;
    const double sb = std::fmod (t, 0.5);
    const double kick = 0.9 * std::sin (pi2 * (50.0 * sb + 1.5 * (1 - std::exp (-sb / 0.03)))) * std::exp (-sb / 0.15);
    const int e = (int) (t / 0.25);
    const double se = t - e * 0.25;
    const double bf = (e / 8) % 2 == 0 ? 55.0 : 73.4;
    const double bass = 0.35 * std::sin (pi2 * bf * t) * std::min (1.0, se / 0.005) * std::exp (-se / 0.3);
    const float w = nd (rng);
    hpOut = 0.95f * (hpOut + w - hpIn); hpIn = w;
    const double hat = 0.12 * hpOut * std::exp (-std::fmod (t, 0.125) / 0.02);
    const double sn = std::fmod (t + 0.5, 1.0);
    const double snare = sn < 0.12 ? 0.25 * nd (rng) * std::exp (-sn / 0.05) : 0.0;
    const double pad = 0.08 * (std::sin (pi2 * 220 * t) + std::sin (pi2 * 277.2 * t + 0.3) + std::sin (pi2 * 329.6 * t + 0.7));
    const double g = 0.32; // 約 -10dB
    l = (float) (g * (kick + bass + hat + pad * 1.1 + snare));
    r = (float) (g * (kick + bass + hat * 0.7 + pad * 0.9 + snare));
}

int main (int argc, char** argv)
{
    juce::ScopedJuceInitialiser_GUI init;
    const juce::File out (juce::File::getCurrentWorkingDirectory().getChildFile (argc > 1 ? argv[1] : "screenshot.png"));

    AtsuProcessor proc;
    proc.setPlayConfigDetails (2, 2, 48000.0, 512);
    proc.prepareToPlay (48000.0, 512);
    if (auto* a = proc.apvts.getParameter (ParamIDs::atsu))
        a->setValueNotifyingHost (a->convertTo0to1 (argc > 2 ? juce::String (argv[2]).getFloatValue() / 100.0f : 0.62f));
    const juce::String mode = argc > 3 ? argv[3] : "";
    if (mode == "match")
        if (auto* m = proc.apvts.getParameter (ParamIDs::match))
            m->setValueNotifyingHost (1.0f);
    const bool learn = mode == "learn";
    if (learn)
        proc.startLearning();

    juce::AudioBuffer<float> buf (2, 512);
    juce::MidiBuffer midi;
    std::mt19937 rng (1);
    double t = 0.0;
    const int blocks = learn ? 900 : 400; // 約4.3秒(learn は 9.6 秒)
    for (int b = 0; b < blocks; ++b)
    {
        for (int i = 0; i < 512; ++i, t += 1.0 / 48000.0)
        {
            float l, r;
            sample (t, rng, l, r);
            buf.setSample (0, i, l);
            buf.setSample (1, i, r);
        }
        proc.processBlock (buf, midi);
    }

    if (learn)
    {
        const auto t0 = juce::Time::getMillisecondCounterHiRes();
        std::unique_ptr<juce::AudioProcessorEditor> led (proc.createEditorIfNeeded());
        for (int k = 0; k < 600 && proc.getLearnState() != AtsuProcessor::LearnState::idle; ++k)
            juce::MessageManager::getInstance()->runDispatchLoopUntil (100); // 録り終わり → 解析 → エディタが ATSU を設定
        const auto r = proc.getLearnResult();
        std::printf ("learn took %.1f s\n", (juce::Time::getMillisecondCounterHiRes() - t0) / 1000.0);
        std::printf ("learn: state %d / ATSU %.1f%% (param %.1f%%) -> %.2f LUFS reached=%d\n", (int) proc.getLearnState(),
                     r.amount * 100.0, proc.getEffectiveParams().amount * 100.0, r.lufs, (int) r.reached);
        proc.editorBeingDeleted (led.get());
        led.reset();
        // 設定された ATSU で同じ素材を流し直して、実際の出力ラウドネスを確認
        proc.requestLoudnessReset();
        rng.seed (1); t = 0.0;
        for (int b = 0; b < 900; ++b)
        {
            for (int i = 0; i < 512; ++i, t += 1.0 / 48000.0) { float l, r2; sample (t, rng, l, r2); buf.setSample (0, i, l); buf.setSample (1, i, r2); }
            proc.processBlock (buf, midi);
        }
        std::printf ("replay: integrated %.2f LUFS (target %.1f)\n", proc.getLoudness().integrated, proc.getTargetLufs());
    }

    std::unique_ptr<juce::AudioProcessorEditor> ed (proc.createEditorIfNeeded());
    ed->setVisible (true);
    juce::MessageManager::getInstance()->runDispatchLoopUntil (400);
    auto img = ed->createComponentSnapshot (ed->getLocalBounds(), true, 2.0f);
    out.deleteFile();
    juce::FileOutputStream os (out);
    juce::PNGImageFormat().writeImageToStream (img, os);
    const auto l = proc.getLoudness();
    std::printf ("wrote %s (%dx%d)  short-term %.1f LUFS / TP %.2f dBTP\n", out.getFullPathName().toRawUTF8(), img.getWidth(), img.getHeight(), l.shortTerm, l.truePeak);
    proc.editorBeingDeleted (ed.get());
    return 0;
}
