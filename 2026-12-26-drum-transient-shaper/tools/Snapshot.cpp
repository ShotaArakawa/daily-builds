// 出品用スクリーンショットを書き出す小さなツール(合成ドラムを流し込んだ直後の画面を PNG に)
// cmake -DHAJIKI_BUILD_SNAPSHOT=ON でビルド → xvfb-run ./HajikiSnapshot out.png [プリセット番号]
#include "../Source/PluginProcessor.h"
#include "../Source/PluginEditor.h"
#include <random>

// 120BPM の8分で「キック・ハット・スネア・ハット」をくり返す合成ドラム
static float drumSample (double t)
{
    static std::mt19937 rng (1);
    static std::uniform_real_distribution<float> u (-1.0f, 1.0f);
    const double step = 0.25;
    const int k = (int) (t / step);
    const double s = t - k * step;
    const double pi2 = 2 * juce::MathConstants<double>::pi;
    switch (k % 4)
    {
        case 0:  return (float) (0.8 * std::sin (pi2 * (50.0 * s + 0.6 * (1 - std::exp (-s / 0.03)))) * std::exp (-s / 0.15) + 0.3 * u (rng) * std::exp (-s / 0.003));
        case 2:  return (float) (0.35 * std::sin (pi2 * 190.0 * s) * std::exp (-s / 0.06) + 0.4 * u (rng) * std::exp (-s / 0.09));
        default: return (float) (0.15 * u (rng) * std::exp (-s / 0.02));
    }
}

int main (int argc, char** argv)
{
    juce::ScopedJuceInitialiser_GUI init;
    const juce::File out (juce::File::getCurrentWorkingDirectory().getChildFile (argc > 1 ? argv[1] : "screenshot.png"));

    HajikiProcessor proc;
    proc.setPlayConfigDetails (2, 2, 48000.0, 512);
    proc.prepareToPlay (48000.0, 512);
    if (argc > 2)
        proc.setCurrentProgram (juce::String (argv[2]).getIntValue());
    else if (auto* w = proc.apvts.getParameter (ParamIDs::punch))
        w->setValueNotifyingHost (w->convertTo0to1 (0.7f));

    juce::AudioBuffer<float> buf (2, 512);
    juce::MidiBuffer midi;
    double t = 0.0;
    for (int b = 0; b < 160; ++b) // 約1.7秒
    {
        for (int i = 0; i < 512; ++i, t += 1.0 / 48000.0)
        {
            const float v = drumSample (t);
            buf.setSample (0, i, v);
            buf.setSample (1, i, v);
        }
        proc.processBlock (buf, midi);
    }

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
