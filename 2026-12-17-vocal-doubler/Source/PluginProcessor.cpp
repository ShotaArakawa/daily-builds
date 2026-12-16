#include "PluginProcessor.h"
#include "PluginEditor.h"

namespace
{
    // プリセット(無料版では Width だけが反映される)
    struct Preset { const char* name; float width; int voicesIndex; int shift; float lowCut; float spread; };
    constexpr Preset presets[] = {
        { "Default",                0.50f, 0,   0, 150.0f, 0.82f },
        { "Natural ADT",            0.35f, 0,   0, 150.0f, 0.75f },
        { "Wide Chorus Vocal",      0.70f, 1,   0, 180.0f, 0.95f },
        { "Big Hook (6 voices)",    0.85f, 2,   0, 200.0f, 1.00f },
        { "Rap Ad-lib",             0.60f, 0,   0, 280.0f, 1.00f },
        { "Octave Down Double",     0.45f, 0, -12,  80.0f, 0.70f },
        { "Octave Up Air",          0.30f, 0,  12, 300.0f, 1.00f },
        { "Harmony 3rd Up (Major)", 0.50f, 0,   4, 150.0f, 0.85f },
    };
    constexpr int voiceCounts[] = { 2, 4, 6 };
}

WingVoxProcessor::WingVoxProcessor()
    : AudioProcessor (BusesProperties()
                          .withInput  ("Input",  juce::AudioChannelSet::stereo(), true)
                          .withOutput ("Output", juce::AudioChannelSet::stereo(), true)),
      apvts (*this, nullptr, "WingVox", createLayout())
{
}

juce::AudioProcessorValueTreeState::ParameterLayout WingVoxProcessor::createLayout()
{
    using namespace juce;
    AudioProcessorValueTreeState::ParameterLayout layout;

    const auto pct = AudioParameterFloatAttributes().withLabel ("%")
                  .withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (v * 100.0f)) + "%"; });
    const auto dB = AudioParameterFloatAttributes().withLabel ("dB")
                  .withStringFromValueFunction ([] (float v, int) { return (v > 0 ? "+" : "") + String (v, 1) + " dB"; });
    const auto hz = AudioParameterFloatAttributes().withLabel ("Hz")
                  .withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (v)) + " Hz"; });
    const NormalisableRange<float> unit (0.0f, 1.0f, 0.001f);
    NormalisableRange<float> cutRange (20.0f, 800.0f, 1.0f); cutRange.setSkewForCentre (150.0f);

    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::width, 1 },  "Width",  unit, 0.5f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::output, 1 }, "Output",
                                                       NormalisableRange<float> (-12.0f, 12.0f, 0.1f), 0.0f, dB));
    layout.add (std::make_unique<AudioParameterBool>  (ParameterID { ParamIDs::mono, 1 },   "Mono Check", false));
    layout.add (std::make_unique<AudioParameterChoice> (ParameterID { ParamIDs::voices, 1 }, "Voices",
                                                        StringArray { "2", "4", "6" }, 0));
    layout.add (std::make_unique<AudioParameterInt>   (ParameterID { ParamIDs::shift, 1 },  "Shift", -12, 12, 0,
                                                       AudioParameterIntAttributes().withLabel ("st")
                                                           .withStringFromValueFunction ([] (int v, int) { return (v > 0 ? "+" : "") + String (v) + " st"; })));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::lowCut, 1 }, "Low Cut", cutRange, 150.0f, hz));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::spread, 1 }, "Spread", unit, 0.82f, pct));
    return layout;
}

void WingVoxProcessor::prepareToPlay (double sampleRate, int)
{
    core.prepare (sampleRate);
    core.setParams (readParams());
    core.reset();
    setLatencySamples (0);
}

bool WingVoxProcessor::isBusesLayoutSupported (const BusesLayout& layouts) const
{
    // 出力はステレオのみ(モノラルトラックからステレオに広げる使い方を想定)
    if (layouts.getMainOutputChannelSet() != juce::AudioChannelSet::stereo())
        return false;
    const auto in = layouts.getMainInputChannelSet();
    return in == juce::AudioChannelSet::mono() || in == juce::AudioChannelSet::stereo();
}

wingvox::DoublerParams WingVoxProcessor::readParams()
{
    auto get = [this] (const char* id) { return apvts.getRawParameterValue (id)->load(); };

    wingvox::DoublerParams p;
    p.amount    = get (ParamIDs::width);
    p.outputDb  = get (ParamIDs::output);
    p.monoCheck = get (ParamIDs::mono) > 0.5f;
   #if WINGVOX_PRO
    p.voices     = voiceCounts[juce::jlimit (0, 2, (int) get (ParamIDs::voices))];
    p.shiftSemis = juce::roundToInt (get (ParamIDs::shift));
    p.lowCutHz   = get (ParamIDs::lowCut);
    p.spread     = get (ParamIDs::spread);
   #endif
    // 無料版は 2声部・ピッチずらしなし・ローカット 150Hz・広がりは Width から自動
    return p;
}

void WingVoxProcessor::processBlock (juce::AudioBuffer<float>& buffer, juce::MidiBuffer&)
{
    juce::ScopedNoDenormals noDenormals;
    const int n = buffer.getNumSamples();

    // モノラル入力のときは L を R にコピーしてから広げる
    if (getTotalNumInputChannels() == 1 && buffer.getNumChannels() > 1)
        buffer.copyFrom (1, 0, buffer, 0, 0, n);
    for (int ch = juce::jmax (getTotalNumInputChannels(), 2); ch < getTotalNumOutputChannels(); ++ch)
        buffer.clear (ch, 0, n);

    core.setParams (readParams());

    float* l = buffer.getWritePointer (0);
    float* r = buffer.getNumChannels() > 1 ? buffer.getWritePointer (1) : nullptr;
    core.process (l, r, n);

    correlation.store (core.getCorrelation());
    for (int k = 0; k < wingvox::kMaxVoices; ++k)
        voiceMod[(size_t) k].store (core.getVoiceMod (k));
    outLevel.store (buffer.getMagnitude (0, n));
}

int WingVoxProcessor::getNumPrograms() { return (int) std::size (presets); }

const juce::String WingVoxProcessor::getProgramName (int index)
{
    return juce::isPositiveAndBelow (index, (int) std::size (presets)) ? presets[index].name : "";
}

void WingVoxProcessor::setCurrentProgram (int index)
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
    set (ParamIDs::width, pr.width);
    set (ParamIDs::voices, (float) pr.voicesIndex);
    set (ParamIDs::shift, (float) pr.shift);
    set (ParamIDs::lowCut, pr.lowCut);
    set (ParamIDs::spread, pr.spread);
}

juce::AudioProcessorEditor* WingVoxProcessor::createEditor()
{
    return new WingVoxEditor (*this);
}

void WingVoxProcessor::getStateInformation (juce::MemoryBlock& destData)
{
    if (auto xml = apvts.copyState().createXml())
        copyXmlToBinary (*xml, destData);
}

void WingVoxProcessor::setStateInformation (const void* data, int sizeInBytes)
{
    if (auto xml = getXmlFromBinary (data, sizeInBytes))
        if (xml->hasTagName (apvts.state.getType()))
            apvts.replaceState (juce::ValueTree::fromXml (*xml));
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter()
{
    return new WingVoxProcessor();
}
