// 出品用スクリーンショットを書き出す小さなツール(合成音を流し込んだ状態の画面を PNG に。停止中なので 120BPM で自走)
// cmake -DNORIPUMP_BUILD_SNAPSHOT=ON でビルド → xvfb-run ./NoriPumpSnapshot out.png [プリセット番号]
#include "../Source/PluginProcessor.h"
#include "../Source/PluginEditor.h"

static void feed (NoriPumpProcessor& p, double seconds)
{
    juce::AudioBuffer<float> buf (2, 480);
    juce::MidiBuffer midi;
    static double t = 0.0;
    const int blocks = (int) (seconds * 100.0);
    for (int b = 0; b < blocks; ++b)
    {
        for (int i = 0; i < 480; ++i)
        {
            t += 1.0 / 48000.0;
            const double f0 = 220.0 * (1.0 + 0.01 * std::sin (t * 2 * juce::MathConstants<double>::pi * 5.0));
            double v = 0;
            for (int h = 1; h <= 8; ++h) v += std::sin (2 * juce::MathConstants<double>::pi * f0 * h * t) / h;
            const float s = (float) (0.3 * v * (0.6 + 0.4 * std::sin (t * 3.0)));
            buf.setSample (0, i, s);
            buf.setSample (1, i, s);
        }
        p.processBlock (buf, midi);
    }
}

int main (int argc, char** argv)
{
    juce::ScopedJuceInitialiser_GUI init;
    const juce::File out (juce::File::getCurrentWorkingDirectory().getChildFile (argc > 1 ? argv[1] : "screenshot.png"));

    NoriPumpProcessor proc;
    proc.setPlayConfigDetails (2, 2, 48000.0, 480);
    proc.prepareToPlay (48000.0, 480);
    if (argc > 2)
        proc.setCurrentProgram (juce::String (argv[2]).getIntValue());
    else if (auto* w = proc.apvts.getParameter (ParamIDs::pump))
        w->setValueNotifyingHost (0.7f);
    feed (proc, 3.15); // 1/4・120BPM の周期のちょうど 30% の位置で止める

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
