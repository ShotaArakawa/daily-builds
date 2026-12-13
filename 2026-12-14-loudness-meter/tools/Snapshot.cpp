// 出品用スクリーンショットを書き出す小さなツール(合成した音を流し込んだ状態の画面を PNG に)
// cmake -DLOUDNAVI_BUILD_SNAPSHOT=ON でビルド → xvfb-run ./LoudNaviSnapshot out.png
#include "../Source/PluginProcessor.h"
#include "../Source/PluginEditor.h"
#include <random>

static void feed (LoudNaviProcessor& p, double seconds, float gain, std::mt19937& rng)
{
    std::normal_distribution<float> nd (0.0f, 1.0f);
    juce::AudioBuffer<float> buf (2, 480);
    juce::MidiBuffer midi;
    static double ph = 0.0, t = 0.0;
    const int blocks = (int) (seconds * 100.0);
    float lpL = 0, lpR = 0;
    for (int b = 0; b < blocks; ++b)
    {
        for (int i = 0; i < 480; ++i)
        {
            t += 1.0 / 48000.0;
            // ゆっくり変化する「曲っぽい」音量(サビで少し大きく)
            const float env = gain * (0.75f + 0.25f * (float) std::sin (t * 0.35)) * (0.85f + 0.15f * (float) std::sin (t * 7.0));
            ph += 2.0 * juce::MathConstants<double>::pi * 110.0 / 48000.0;
            lpL += 0.08f * (nd (rng) - lpL); lpR += 0.08f * (nd (rng) - lpR);
            const float tone = 0.6f * (float) std::sin (ph) + 0.25f * (float) std::sin (ph * 3.0);
            buf.setSample (0, i, env * (tone + 0.9f * lpL));
            buf.setSample (1, i, env * (tone + 0.9f * lpR));
        }
        p.processBlock (buf, midi);
    }
}

int main (int argc, char** argv)
{
    juce::ScopedJuceInitialiser_GUI init;
    const juce::File out (juce::File::getCurrentWorkingDirectory().getChildFile (argc > 1 ? argv[1] : "screenshot.png"));

    LoudNaviProcessor proc;
    proc.setPlayConfigDetails (2, 2, 48000.0, 480);
    proc.prepareToPlay (48000.0, 480);
    std::mt19937 rng (11);

    // リファレンス曲(少し大きめ)を流して REF に保存 → リセットして自分のミックスを流す
    feed (proc, 20.0, 0.75f, rng);
    juce::MessageManager::getInstance()->runDispatchLoopUntil (50);
    proc.captureReference();
    proc.requestReset();
    feed (proc, 75.0, 0.47f, rng);

    std::unique_ptr<juce::AudioProcessorEditor> ed (proc.createEditorIfNeeded());
    ed->setVisible (true);
    juce::MessageManager::getInstance()->runDispatchLoopUntil (400);
    auto img = ed->createComponentSnapshot (ed->getLocalBounds(), true, 2.0f);
    out.deleteFile();
    juce::FileOutputStream os (out);
    juce::PNGImageFormat().writeImageToStream (img, os);
    std::printf ("wrote %s (%dx%d)\n", out.getFullPathName().toRawUTF8(), img.getWidth(), img.getHeight());
    proc.editorBeingDeleted (ed.get());
    return 0;
}
