// 出品用スクリーンショットを書き出す小さなツール(合成のキック + ベースを流し込んだ直後の画面を PNG に)
// cmake -DZUUN_BUILD_SNAPSHOT=ON でビルド → xvfb-run ./ZuunSnapshot out.png [プリセット番号]
#include "../Source/PluginProcessor.h"
#include "../Source/PluginEditor.h"

// 120BPM: 4分のキック(55→45Hz)と 8分のベース(A1 55Hz / E1 41Hz)
static float sample (double t)
{
    const double pi2 = 2 * juce::MathConstants<double>::pi;
    const double beat = 0.5;
    const double sk = std::fmod (t, beat);
    const double kick = 0.55 * std::sin (pi2 * (45.0 * sk + 0.4 * (1 - std::exp (-sk / 0.03)))) * std::exp (-sk / 0.18);
    const double eighth = 0.25;
    const int k = (int) (t / eighth);
    const double sb = t - k * eighth;
    const double f = (k / 8) % 2 == 0 ? 55.0 : 41.2;
    const double bass = 0.3 * std::sin (pi2 * f * t) * std::min (1.0, sb / 0.01) * std::exp (-sb / 0.4);
    return (float) (kick + bass);
}

int main (int argc, char** argv)
{
    juce::ScopedJuceInitialiser_GUI init;
    const juce::File out (juce::File::getCurrentWorkingDirectory().getChildFile (argc > 1 ? argv[1] : "screenshot.png"));

    ZuunProcessor proc;
    proc.setPlayConfigDetails (2, 2, 48000.0, 512);
    proc.prepareToPlay (48000.0, 512);
    if (argc > 2)
        proc.setCurrentProgram (juce::String (argv[2]).getIntValue());
    else if (auto* w = proc.apvts.getParameter (ParamIDs::zuun))
        w->setValueNotifyingHost (w->convertTo0to1 (0.7f));
    if (argc > 3)
        if (auto* ph = proc.apvts.getParameter (ParamIDs::phone))
            ph->setValueNotifyingHost (1.0f);

    juce::AudioBuffer<float> buf (2, 512);
    juce::MidiBuffer midi;
    double t = 0.0;
    for (int b = 0; b < 160; ++b) // 約1.7秒
    {
        for (int i = 0; i < 512; ++i, t += 1.0 / 48000.0)
        {
            const float v = sample (t);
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
