#include "PluginProcessor.h"
#include "PluginEditor.h"

namespace
{
    // プリセット(無料版では Space だけが反映される)
    struct Preset { const char* name; float space; int mode; float preMs; float duck; float width; };
    constexpr Preset presets[] = {
        { "Default",              0.45f, halovox::Auto,  25.0f, 0.45f, 0.90f },
        { "Small Room (Natural)", 0.22f, halovox::Room,  10.0f, 0.30f, 0.80f },
        { "Pop Plate",            0.45f, halovox::Plate, 30.0f, 0.50f, 1.00f },
        { "Ballad Hall",          0.75f, halovox::Hall,  45.0f, 0.60f, 1.00f },
        { "Rap Dry Room",         0.15f, halovox::Room,   5.0f, 0.70f, 0.70f },
        { "Whisper Close",        0.25f, halovox::Plate, 15.0f, 0.20f, 0.60f },
        { "Big Chorus Hall",      0.90f, halovox::Hall,  60.0f, 0.65f, 1.20f },
        { "Long Tail (No Duck)",  0.85f, halovox::Hall,  80.0f, 0.00f, 1.10f },
    };
}

HaloVoxProcessor::HaloVoxProcessor()
    : AudioProcessor (BusesProperties()
                          .withInput  ("Input",  juce::AudioChannelSet::stereo(), true)
                          .withOutput ("Output", juce::AudioChannelSet::stereo(), true)),
      apvts (*this, nullptr, "HaloVox", createLayout())
{
}

juce::AudioProcessorValueTreeState::ParameterLayout HaloVoxProcessor::createLayout()
{
    using namespace juce;
    AudioProcessorValueTreeState::ParameterLayout layout;

    const auto pct = AudioParameterFloatAttributes().withLabel ("%")
                  .withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (v * 100.0f)) + "%"; });
    const auto dB = AudioParameterFloatAttributes().withLabel ("dB")
                  .withStringFromValueFunction ([] (float v, int) { return (v > 0 ? "+" : "") + String (v, 1) + " dB"; });
    const auto ms = AudioParameterFloatAttributes().withLabel ("ms")
                  .withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (v)) + " ms"; });
    const NormalisableRange<float> unit (0.0f, 1.0f, 0.001f);
    NormalisableRange<float> preRange (0.0f, 200.0f, 0.1f); preRange.setSkewForCentre (40.0f);

    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::space, 1 },  "Space", unit, 0.45f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::output, 1 }, "Output",
                                                       NormalisableRange<float> (-12.0f, 12.0f, 0.1f), 0.0f, dB));
    layout.add (std::make_unique<AudioParameterChoice> (ParameterID { ParamIDs::mode, 1 }, "Mode",
                                                        StringArray { "Auto", "Room", "Plate", "Hall" }, 0));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::preDelay, 1 }, "Pre-Delay", preRange, 25.0f, ms));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::duck, 1 },  "Duck", unit, 0.45f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::width, 1 }, "Width",
                                                       NormalisableRange<float> (0.0f, 1.5f, 0.001f), 0.9f, pct));
    return layout;
}

void HaloVoxProcessor::prepareToPlay (double sampleRate, int)
{
    core.setParams (readParams());
    core.prepare (sampleRate);
    setLatencySamples (0);
}

bool HaloVoxProcessor::isBusesLayoutSupported (const BusesLayout& layouts) const
{
    if (layouts.getMainOutputChannelSet() != juce::AudioChannelSet::stereo())
        return false;
    const auto in = layouts.getMainInputChannelSet();
    return in == juce::AudioChannelSet::mono() || in == juce::AudioChannelSet::stereo();
}

halovox::ReverbParams HaloVoxProcessor::readParams()
{
    auto get = [this] (const char* id) { return apvts.getRawParameterValue (id)->load(); };

    halovox::ReverbParams p;
    p.amount   = get (ParamIDs::space);
    p.outputDb = get (ParamIDs::output);
   #if HALOVOX_PRO
    p.mode       = juce::jlimit (0, 3, (int) get (ParamIDs::mode));
    p.preDelayMs = get (ParamIDs::preDelay);
    p.duck       = get (ParamIDs::duck);
    p.width      = get (ParamIDs::width);
   #endif
    // 無料版は Auto モード、プリディレイ・ダッキング・幅は Space から自動
    return p;
}

void HaloVoxProcessor::processBlock (juce::AudioBuffer<float>& buffer, juce::MidiBuffer&)
{
    juce::ScopedNoDenormals noDenormals;
    const int n = buffer.getNumSamples();

    if (getTotalNumInputChannels() == 1 && buffer.getNumChannels() > 1)
        buffer.copyFrom (1, 0, buffer, 0, 0, n);
    for (int ch = juce::jmax (getTotalNumInputChannels(), 2); ch < getTotalNumOutputChannels(); ++ch)
        buffer.clear (ch, 0, n);

    inLevel.store (buffer.getMagnitude (0, n));
    core.setParams (readParams());

    float* l = buffer.getWritePointer (0);
    float* r = buffer.getNumChannels() > 1 ? buffer.getWritePointer (1) : nullptr;
    core.process (l, r, n);

    duckDb.store (core.getDuckDb());
    wetLevel.store (core.getWetLevel());
}

int HaloVoxProcessor::getNumPrograms() { return (int) std::size (presets); }

const juce::String HaloVoxProcessor::getProgramName (int index)
{
    return juce::isPositiveAndBelow (index, (int) std::size (presets)) ? presets[index].name : "";
}

void HaloVoxProcessor::setCurrentProgram (int index)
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
    set (ParamIDs::space, pr.space);
    set (ParamIDs::mode, (float) pr.mode);
    set (ParamIDs::preDelay, pr.preMs);
    set (ParamIDs::duck, pr.duck);
    set (ParamIDs::width, pr.width);
}

juce::AudioProcessorEditor* HaloVoxProcessor::createEditor()
{
    return new HaloVoxEditor (*this);
}

void HaloVoxProcessor::getStateInformation (juce::MemoryBlock& destData)
{
    if (auto xml = apvts.copyState().createXml())
        copyXmlToBinary (*xml, destData);
}

void HaloVoxProcessor::setStateInformation (const void* data, int sizeInBytes)
{
    if (auto xml = getXmlFromBinary (data, sizeInBytes))
        if (xml->hasTagName (apvts.state.getType()))
            apvts.replaceState (juce::ValueTree::fromXml (*xml));
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter()
{
    return new HaloVoxProcessor();
}
