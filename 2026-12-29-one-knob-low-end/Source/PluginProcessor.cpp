#include "PluginProcessor.h"
#include "PluginEditor.h"

namespace
{
    // プリセット(無料版では ZUUN だけが反映される)
    struct Preset { const char* name; float zuun, character, freq, mono; };
    constexpr Preset presets[] = {
        { "Default",                 0.00f, 0.60f, 100.0f, 100.0f },
        { "Phone Bass (Audible)",    0.70f, 0.85f, 120.0f, 120.0f },
        { "808 Sub Weight",          0.60f, 0.25f,  80.0f, 100.0f },
        { "Kick Thump",              0.50f, 0.55f,  90.0f, 120.0f },
        { "Synth Bass Grit",         0.65f, 0.95f, 160.0f, 150.0f },
        { "Lo-fi Warm Bottom",       0.45f, 0.70f, 110.0f, 100.0f },
        { "Deep House Sub",          0.55f, 0.15f,  70.0f,  90.0f },
        { "Gentle Glue",             0.25f, 0.60f, 100.0f, 100.0f },
        { "Stereo Bass (No Mono)",   0.50f, 0.60f, 100.0f,   0.0f },
    };
}

ZuunProcessor::ZuunProcessor()
    : AudioProcessor (BusesProperties()
                          .withInput  ("Input",  juce::AudioChannelSet::stereo(), true)
                          .withOutput ("Output", juce::AudioChannelSet::stereo(), true)),
      apvts (*this, nullptr, "Zuun", createLayout())
{
    for (int i = 0; i < historySize; ++i)
    {
        histLow[(size_t) i] = -90.0f; histHarm[(size_t) i] = -90.0f;
        histSub[(size_t) i] = -90.0f; histGr[(size_t) i] = 0.0f;
    }
}

juce::AudioProcessorValueTreeState::ParameterLayout ZuunProcessor::createLayout()
{
    using namespace juce;
    AudioProcessorValueTreeState::ParameterLayout layout;

    const auto pct = AudioParameterFloatAttributes().withLabel ("%")
                  .withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (v * 100.0f)) + "%"; });
    const auto charText = AudioParameterFloatAttributes()
                  .withStringFromValueFunction ([] (float v, int)
                  {
                      const int h = juce::roundToInt (v * 100.0f);
                      return "SUB " + String (100 - h) + " / HARM " + String (h);
                  });
    const auto dB = AudioParameterFloatAttributes().withLabel ("dB")
                  .withStringFromValueFunction ([] (float v, int) { return (v > 0 ? "+" : "") + String (v, 1) + " dB"; });
    const auto hz = AudioParameterFloatAttributes().withLabel ("Hz")
                  .withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (v)) + " Hz"; });
    const auto monoText = AudioParameterFloatAttributes().withLabel ("Hz")
                  .withStringFromValueFunction ([] (float v, int) { return v < 20.0f ? String ("OFF") : String (juce::roundToInt (v)) + " Hz"; });

    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::zuun, 1 }, "Zuun (Amount)",
                                                       NormalisableRange<float> (0.0f, 1.0f, 0.001f), 0.0f, pct));
    layout.add (std::make_unique<AudioParameterBool>  (ParameterID { ParamIDs::before, 1 }, "Before (Bypass)", false));
    layout.add (std::make_unique<AudioParameterBool>  (ParameterID { ParamIDs::phone, 1 }, "Phone Preview", false));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::output, 1 }, "Output",
                                                       NormalisableRange<float> (-12.0f, 12.0f, 0.1f), 0.0f, dB));
    NormalisableRange<float> freqRange (40.0f, 250.0f, 1.0f); freqRange.setSkewForCentre (100.0f);
    NormalisableRange<float> monoRange (0.0f, 300.0f, 1.0f); monoRange.setSkewForCentre (100.0f);
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::freq, 1 }, "Freq", freqRange, 100.0f, hz));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::character, 1 }, "Character (Sub/Harm)",
                                                       NormalisableRange<float> (0.0f, 1.0f, 0.001f), 0.6f, charText));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::mono, 1 }, "Mono Below", monoRange, 100.0f, monoText));
    return layout;
}

void ZuunProcessor::prepareToPlay (double sampleRate, int)
{
    core.setParams (readParams());
    core.prepare (sampleRate);
    setLatencySamples (core.getLatency());
}

bool ZuunProcessor::isBusesLayoutSupported (const BusesLayout& layouts) const
{
    const auto out = layouts.getMainOutputChannelSet();
    const auto in = layouts.getMainInputChannelSet();
    if (out != juce::AudioChannelSet::stereo() && out != juce::AudioChannelSet::mono())
        return false;
    return in == out || (in == juce::AudioChannelSet::mono() && out == juce::AudioChannelSet::stereo());
}

zuun::LowParams ZuunProcessor::readParams()
{
    auto get = [this] (const char* id) { return apvts.getRawParameterValue (id)->load(); };

    zuun::LowParams p;
    p.amount   = get (ParamIDs::zuun);
    p.bypass   = get (ParamIDs::before) > 0.5f;
    p.phone    = get (ParamIDs::phone) > 0.5f;
    p.outputDb = get (ParamIDs::output);
   #if ZUUN_PRO
    p.freqHz    = get (ParamIDs::freq);
    p.character = get (ParamIDs::character);
    const float m = get (ParamIDs::mono);
    p.monoHz    = m < 20.0f ? 0.0f : m;
   #else
    // 無料版: 100Hz まで・倍音 60% / サブ 40%・100Hz 以下をモノに固定
    p.freqHz = 100.0f;
    p.character = 0.6f;
    p.monoHz = 100.0f;
   #endif
    return p;
}

void ZuunProcessor::processBlock (juce::AudioBuffer<float>& buffer, juce::MidiBuffer&)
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
    auto toDb = [] (float g) { return juce::Decibels::gainToDecibels (g, -90.0f); };
    for (int i = 0; i < n; i += 128)
    {
        const int m = juce::jmin (128, n - i);
        core.resetMeters();
        core.process (l + i, r != nullptr ? r + i : nullptr, m);
        const int prev = histWrite.load();
        const int w = (prev + 1) % historySize;
        // 見やすさのため、ピークは 1 点あたり 1.2dB ずつゆっくり下げる(低音の周期のギザギザを消す)
        auto hold = [] (float now, float before) { return juce::jmax (now, before - 1.2f); };
        histLow[(size_t) w]  = hold (toDb (core.getLowPeak()),  histLow[(size_t) prev].load());
        histHarm[(size_t) w] = hold (toDb (core.getHarmPeak()), histHarm[(size_t) prev].load());
        histSub[(size_t) w]  = hold (toDb (core.getSubPeak()),  histSub[(size_t) prev].load());
        histGr[(size_t) w]   = toDb (core.getLimiterGain());
        histWrite.store (w);
    }
}

int ZuunProcessor::getNumPrograms() { return (int) std::size (presets); }

const juce::String ZuunProcessor::getProgramName (int index)
{
    return juce::isPositiveAndBelow (index, (int) std::size (presets)) ? presets[index].name : "";
}

void ZuunProcessor::setCurrentProgram (int index)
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
    set (ParamIDs::zuun, pr.zuun);
    set (ParamIDs::character, pr.character);
    set (ParamIDs::freq, pr.freq);
    set (ParamIDs::mono, pr.mono);
}

juce::AudioProcessorEditor* ZuunProcessor::createEditor()
{
    return new ZuunEditor (*this);
}

void ZuunProcessor::getStateInformation (juce::MemoryBlock& destData)
{
    if (auto xml = apvts.copyState().createXml())
        copyXmlToBinary (*xml, destData);
}

void ZuunProcessor::setStateInformation (const void* data, int sizeInBytes)
{
    if (auto xml = getXmlFromBinary (data, sizeInBytes))
        if (xml->hasTagName (apvts.state.getType()))
            apvts.replaceState (juce::ValueTree::fromXml (*xml));
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter()
{
    return new ZuunProcessor();
}
