#include "PluginProcessor.h"
#include "PluginEditor.h"

namespace
{
    // プリセット(無料版では PUNCH だけが反映される)
    struct Preset { const char* name; float punch, attack, sustain, speed; int focus; float focusHz, mix; };
    constexpr Preset presets[] = {
        { "Default",              0.00f,  0.0f,  0.0f, 0.50f, hajiki::Full, 150.0f, 1.0f },
        { "Kick Punch",           0.60f,  0.2f,  0.0f, 0.55f, hajiki::Full, 150.0f, 1.0f },
        { "Snare Crack",          0.80f,  0.0f,  0.0f, 0.30f, hajiki::Full, 150.0f, 1.0f },
        { "Tight Room (Dry Kit)", 0.20f,  0.0f, -0.7f, 0.50f, hajiki::Full, 150.0f, 1.0f },
        { "Fat Toms",             0.30f,  0.0f,  0.9f, 0.60f, hajiki::Full, 150.0f, 1.0f },
        { "Soft Overheads",      -0.50f,  0.0f,  0.0f, 0.60f, hajiki::Full, 150.0f, 1.0f },
        { "Loop Smack (Parallel)",0.70f,  0.3f,  0.0f, 0.40f, hajiki::Full, 150.0f, 0.6f },
        { "Kick Low End Only",    0.50f,  0.0f,  0.3f, 0.55f, hajiki::Low,  120.0f, 1.0f },
        { "Tame Clicky Kick",    -0.40f,  0.0f,  0.0f, 0.30f, hajiki::High, 2500.0f, 1.0f },
    };
}

HajikiProcessor::HajikiProcessor()
    : AudioProcessor (BusesProperties()
                          .withInput  ("Input",  juce::AudioChannelSet::stereo(), true)
                          .withOutput ("Output", juce::AudioChannelSet::stereo(), true)),
      apvts (*this, nullptr, "Hajiki", createLayout())
{
    for (int i = 0; i < historySize; ++i) { histPeak[(size_t) i] = -90.0f; histMin[(size_t) i] = 0.0f; histMax[(size_t) i] = 0.0f; }
}

juce::AudioProcessorValueTreeState::ParameterLayout HajikiProcessor::createLayout()
{
    using namespace juce;
    AudioProcessorValueTreeState::ParameterLayout layout;

    const auto signedPct = AudioParameterFloatAttributes().withLabel ("%")
                  .withStringFromValueFunction ([] (float v, int) { const int i = juce::roundToInt (v * 100.0f); return (i > 0 ? "+" : "") + String (i) + "%"; });
    const auto pct = AudioParameterFloatAttributes().withLabel ("%")
                  .withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (v * 100.0f)) + "%"; });
    const auto dB = AudioParameterFloatAttributes().withLabel ("dB")
                  .withStringFromValueFunction ([] (float v, int) { return (v > 0 ? "+" : "") + String (v, 1) + " dB"; });
    const auto hz = AudioParameterFloatAttributes().withLabel ("Hz")
                  .withStringFromValueFunction ([] (float v, int) { return v >= 1000.0f ? String (v / 1000.0f, 1) + " kHz" : String (juce::roundToInt (v)) + " Hz"; });
    const auto speedText = AudioParameterFloatAttributes()
                  .withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (15.0f * hajiki::speedFactor (v))) + " ms"; });
    NormalisableRange<float> hzRange (40.0f, 8000.0f, 1.0f); hzRange.setSkewForCentre (400.0f);
    const NormalisableRange<float> bipolar (-1.0f, 1.0f, 0.001f);

    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::punch, 1 }, "Punch", bipolar, 0.0f, signedPct));
    layout.add (std::make_unique<AudioParameterBool>  (ParameterID { ParamIDs::before, 1 }, "Before (Bypass)", false));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::output, 1 }, "Output",
                                                       NormalisableRange<float> (-12.0f, 12.0f, 0.1f), 0.0f, dB));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::attack, 1 }, "Attack", bipolar, 0.0f, signedPct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::sustain, 1 }, "Sustain", bipolar, 0.0f, signedPct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::speed, 1 }, "Speed",
                                                       NormalisableRange<float> (0.0f, 1.0f, 0.001f), 0.5f, speedText));
    layout.add (std::make_unique<AudioParameterChoice> (ParameterID { ParamIDs::focus, 1 }, "Focus", StringArray { "Full", "Low", "High" }, 0));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::focusHz, 1 }, "Focus Freq", hzRange, 150.0f, hz));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::mix, 1 }, "Mix",
                                                       NormalisableRange<float> (0.0f, 1.0f, 0.001f), 1.0f, pct));
    return layout;
}

void HajikiProcessor::prepareToPlay (double sampleRate, int)
{
    core.setParams (readParams());
    core.prepare (sampleRate);
    setLatencySamples (0);
}

bool HajikiProcessor::isBusesLayoutSupported (const BusesLayout& layouts) const
{
    const auto out = layouts.getMainOutputChannelSet();
    const auto in = layouts.getMainInputChannelSet();
    if (out != juce::AudioChannelSet::stereo() && out != juce::AudioChannelSet::mono())
        return false;
    return in == out || (in == juce::AudioChannelSet::mono() && out == juce::AudioChannelSet::stereo());
}

hajiki::ShaperParams HajikiProcessor::readParams()
{
    auto get = [this] (const char* id) { return apvts.getRawParameterValue (id)->load(); };

    hajiki::ShaperParams p;
    float a = 0.0f, s = 0.0f;
    hajiki::punchToShape (get (ParamIDs::punch), a, s);
    p.bypass   = get (ParamIDs::before) > 0.5f;
    p.outputDb = get (ParamIDs::output);
   #if HAJIKI_PRO
    // PUNCH はまとめ役。ATTACK / SUSTAIN はそこに足し込む
    p.attack  = juce::jlimit (-1.0f, 1.0f, a + get (ParamIDs::attack));
    p.sustain = juce::jlimit (-1.0f, 1.0f, s + get (ParamIDs::sustain));
    p.speed   = get (ParamIDs::speed);
    p.focus   = juce::jlimit (0, 2, (int) get (ParamIDs::focus));
    p.focusHz = get (ParamIDs::focusHz);
    p.mix     = get (ParamIDs::mix);
   #else
    // 無料版: PUNCH だけ。検出の速さは標準、全帯域、MIX 100%
    p.attack = a;
    p.sustain = s;
   #endif
    return p;
}

void HajikiProcessor::processBlock (juce::AudioBuffer<float>& buffer, juce::MidiBuffer&)
{
    juce::ScopedNoDenormals noDenormals;
    const int n = buffer.getNumSamples();

    if (getTotalNumInputChannels() == 1 && buffer.getNumChannels() > 1)
        buffer.copyFrom (1, 0, buffer, 0, 0, n);
    for (int ch = juce::jmax (getTotalNumInputChannels(), 2); ch < getTotalNumOutputChannels(); ++ch)
        buffer.clear (ch, 0, n);

    core.setParams (readParams());

    float* l = buffer.getWritePointer (0);
    float* r = buffer.getNumChannels() > 1 ? buffer.getWritePointer (1) : nullptr;
    // 表示用に 128 サンプルずつ処理して履歴に積む(結果はブロックサイズに依存しない)
    for (int i = 0; i < n; i += 128)
    {
        const int m = juce::jmin (128, n - i);
        core.process (l + i, r != nullptr ? r + i : nullptr, m);
        const int w = (histWrite.load() + 1) % historySize;
        histPeak[(size_t) w] = juce::Decibels::gainToDecibels (core.getBlockPeak(), -90.0f);
        histMin[(size_t) w] = core.getBlockMinDb();
        histMax[(size_t) w] = core.getBlockMaxDb();
        histWrite.store (w);
    }
}

int HajikiProcessor::getNumPrograms() { return (int) std::size (presets); }

const juce::String HajikiProcessor::getProgramName (int index)
{
    return juce::isPositiveAndBelow (index, (int) std::size (presets)) ? presets[index].name : "";
}

void HajikiProcessor::setCurrentProgram (int index)
{
    if (! juce::isPositiveAndBelow (index, (int) std::size (presets)))
        return;
    currentPreset = index;
    const auto& pr = presets[index];
    auto set = [this] (const char* id, float v)
    {
        if (auto* param = apvts.getParameter (id))
            param->setValueNotifyingHost (param->convertTo0to1 (v));
    };
    set (ParamIDs::punch, pr.punch);
    set (ParamIDs::attack, pr.attack);
    set (ParamIDs::sustain, pr.sustain);
    set (ParamIDs::speed, pr.speed);
    set (ParamIDs::focus, (float) pr.focus);
    set (ParamIDs::focusHz, pr.focusHz);
    set (ParamIDs::mix, pr.mix);
}

juce::AudioProcessorEditor* HajikiProcessor::createEditor()
{
    return new HajikiEditor (*this);
}

void HajikiProcessor::getStateInformation (juce::MemoryBlock& destData)
{
    if (auto xml = apvts.copyState().createXml())
        copyXmlToBinary (*xml, destData);
}

void HajikiProcessor::setStateInformation (const void* data, int sizeInBytes)
{
    if (auto xml = getXmlFromBinary (data, sizeInBytes))
        if (xml->hasTagName (apvts.state.getType()))
            apvts.replaceState (juce::ValueTree::fromXml (*xml));
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter()
{
    return new HajikiProcessor();
}
