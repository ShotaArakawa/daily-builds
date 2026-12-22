#include "PluginProcessor.h"
#include "PluginEditor.h"

namespace
{
    // プリセット(無料版では PUMP と CURVE だけが反映される)
    struct Preset { const char* name; float pump; int curve; int rate; float hold, release, tension; bool lowOnly; float xover; };
    constexpr Preset presets[] = {
        { "Default",              0.50f, noripump::Smooth, 2, 0.05f, 0.60f,  0.0f, false, 150.0f },
        { "Future Bass Swell",    0.80f, noripump::Smooth, 2, 0.05f, 0.60f,  0.0f, false, 150.0f },
        { "Lo-fi Breath",         0.35f, noripump::Smooth, 1, 0.05f, 0.60f,  0.0f, false, 150.0f },
        { "EDM Sidechain",        0.85f, noripump::Punch,  2, 0.05f, 0.60f,  0.0f, false, 150.0f },
        { "Bass Only Pump",       0.85f, noripump::Punch,  2, 0.05f, 0.60f,  0.0f, true,  140.0f },
        { "Trance Gate 1/16",     0.80f, noripump::Hard,   4, 0.05f, 0.60f,  0.0f, false, 150.0f },
        { "Triplet Bounce",       0.60f, noripump::Punch,  6, 0.05f, 0.60f,  0.0f, false, 150.0f },
        { "Slow Breathing Pad",   0.70f, noripump::Custom, 0, 0.10f, 0.80f,  0.4f, false, 150.0f },
    };
}

NoriPumpProcessor::NoriPumpProcessor()
    : AudioProcessor (BusesProperties()
                          .withInput  ("Input",  juce::AudioChannelSet::stereo(), true)
                          .withOutput ("Output", juce::AudioChannelSet::stereo(), true)),
      apvts (*this, nullptr, "NoriPump", createLayout())
{
}

juce::AudioProcessorValueTreeState::ParameterLayout NoriPumpProcessor::createLayout()
{
    using namespace juce;
    AudioProcessorValueTreeState::ParameterLayout layout;

    const auto pct = AudioParameterFloatAttributes().withLabel ("%")
                  .withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (v * 100.0f)) + "%"; });
    const auto dB = AudioParameterFloatAttributes().withLabel ("dB")
                  .withStringFromValueFunction ([] (float v, int) { return (v > 0 ? "+" : "") + String (v, 1) + " dB"; });
    const auto hz = AudioParameterFloatAttributes().withLabel ("Hz")
                  .withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (v)) + " Hz"; });
    const auto signedUnit = AudioParameterFloatAttributes()
                  .withStringFromValueFunction ([] (float v, int) { return (v > 0.005f ? "+" : "") + String (v, 2); });

    StringArray rateNames;
    for (const auto& r : noripump::rates) rateNames.add (r.name);
    NormalisableRange<float> xoverRange (40.0f, 400.0f, 1.0f); xoverRange.setSkewForCentre (130.0f);

    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::pump, 1 }, "Pump",
                                                       NormalisableRange<float> (0.0f, 1.0f, 0.001f), 0.5f, pct));
    layout.add (std::make_unique<AudioParameterChoice> (ParameterID { ParamIDs::curve, 1 }, "Curve",
                                                        StringArray { "Smooth", "Punch", "Hard", "Custom" }, 0));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::output, 1 }, "Output",
                                                       NormalisableRange<float> (-12.0f, 12.0f, 0.1f), 0.0f, dB));
    layout.add (std::make_unique<AudioParameterChoice> (ParameterID { ParamIDs::rate, 1 }, "Rate", rateNames, noripump::defaultRate));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::hold, 1 }, "Hold",
                                                       NormalisableRange<float> (0.0f, 0.6f, 0.001f), 0.05f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::release, 1 }, "Release",
                                                       NormalisableRange<float> (0.05f, 0.95f, 0.001f), 0.6f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::tension, 1 }, "Tension",
                                                       NormalisableRange<float> (-1.0f, 1.0f, 0.01f), 0.0f, signedUnit));
    layout.add (std::make_unique<AudioParameterBool> (ParameterID { ParamIDs::lowOnly, 1 }, "Low Only", false));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::xover, 1 }, "Low Only Freq", xoverRange, 150.0f, hz));
    return layout;
}

void NoriPumpProcessor::prepareToPlay (double sampleRate, int)
{
    core.setParams (readParams());
    core.prepare (sampleRate);
    setLatencySamples (0);
}

bool NoriPumpProcessor::isBusesLayoutSupported (const BusesLayout& layouts) const
{
    const auto out = layouts.getMainOutputChannelSet();
    const auto in = layouts.getMainInputChannelSet();
    if (out != juce::AudioChannelSet::stereo() && out != juce::AudioChannelSet::mono())
        return false;
    return in == out || (in == juce::AudioChannelSet::mono() && out == juce::AudioChannelSet::stereo());
}

noripump::PumpParams NoriPumpProcessor::readParams()
{
    auto get = [this] (const char* id) { return apvts.getRawParameterValue (id)->load(); };

    noripump::PumpParams p;
    p.amount   = get (ParamIDs::pump);
    p.curve    = juce::jlimit (0, 3, (int) get (ParamIDs::curve));
    p.outputDb = get (ParamIDs::output);
   #if NORIPUMP_PRO
    p.rate    = juce::jlimit (0, noripump::numRates - 1, (int) get (ParamIDs::rate));
    p.hold    = get (ParamIDs::hold);
    p.release = get (ParamIDs::release);
    p.tension = get (ParamIDs::tension);
    p.lowOnly = get (ParamIDs::lowOnly) > 0.5f;
    p.xoverHz = get (ParamIDs::xover);
   #else
    // 無料版: 1/4 固定・全帯域。Custom カーブは Smooth として扱う
    p.rate = noripump::defaultRate;
    if (p.curve == noripump::Custom) p.curve = noripump::Smooth;
   #endif
    return p;
}

void NoriPumpProcessor::processBlock (juce::AudioBuffer<float>& buffer, juce::MidiBuffer&)
{
    juce::ScopedNoDenormals noDenormals;
    const int n = buffer.getNumSamples();

    if (getTotalNumInputChannels() == 1 && buffer.getNumChannels() > 1)
        buffer.copyFrom (1, 0, buffer, 0, 0, n);
    for (int ch = juce::jmax (getTotalNumInputChannels(), 2); ch < getTotalNumOutputChannels(); ++ch)
        buffer.clear (ch, 0, n);

    // DAW の拍位置と BPM(取れなければ自走)
    bool playing = false;
    double ppq = 0.0, bpm = 120.0;
    if (auto* head = getPlayHead())
        if (auto pos = head->getPosition())
        {
            if (auto b = pos->getBpm()) bpm = *b;
            if (auto q = pos->getPpqPosition()) { ppq = *q; playing = pos->getIsPlaying(); }
        }

    core.setParams (readParams());
    core.setTransport (playing, ppq, bpm);

    float* l = buffer.getWritePointer (0);
    float* r = buffer.getNumChannels() > 1 ? buffer.getWritePointer (1) : nullptr;
    core.process (l, r, n);

    gainNow.store (core.getGain());
    phaseNow.store (core.getPhase());
    tempoNow.store (core.getTempo());
    playingNow.store (playing);
}

int NoriPumpProcessor::getNumPrograms() { return (int) std::size (presets); }

const juce::String NoriPumpProcessor::getProgramName (int index)
{
    return juce::isPositiveAndBelow (index, (int) std::size (presets)) ? presets[index].name : "";
}

void NoriPumpProcessor::setCurrentProgram (int index)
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
    set (ParamIDs::pump, pr.pump);
    set (ParamIDs::curve, (float) pr.curve);
    set (ParamIDs::rate, (float) pr.rate);
    set (ParamIDs::hold, pr.hold);
    set (ParamIDs::release, pr.release);
    set (ParamIDs::tension, pr.tension);
    set (ParamIDs::lowOnly, pr.lowOnly ? 1.0f : 0.0f);
    set (ParamIDs::xover, pr.xover);
}

juce::AudioProcessorEditor* NoriPumpProcessor::createEditor()
{
    return new NoriPumpEditor (*this);
}

void NoriPumpProcessor::getStateInformation (juce::MemoryBlock& destData)
{
    if (auto xml = apvts.copyState().createXml())
        copyXmlToBinary (*xml, destData);
}

void NoriPumpProcessor::setStateInformation (const void* data, int sizeInBytes)
{
    if (auto xml = getXmlFromBinary (data, sizeInBytes))
        if (xml->hasTagName (apvts.state.getType()))
            apvts.replaceState (juce::ValueTree::fromXml (*xml));
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter()
{
    return new NoriPumpProcessor();
}
