#include "PluginProcessor.h"
#include "PluginEditor.h"

namespace
{
    // かんたんプリセット(歌ってみた向けの出発点)
    struct Preset { const char* name; float freq, threshold, range; int mode, detect; };
    constexpr Preset presets[] = {
        { "Default",              6500.0f, -30.0f,  8.0f, 0, 0 },
        { "Female Vocal",         7500.0f, -32.0f,  8.0f, 1, 1 },
        { "Male Vocal",           5500.0f, -30.0f,  7.0f, 1, 1 },
        { "Gentle (Podcast/VTuber)", 6000.0f, -28.0f,  4.0f, 0, 1 },
        { "Harsh Sibilance Fix",  6800.0f, -38.0f, 14.0f, 1, 0 },
    };
}

SilkEssProcessor::SilkEssProcessor()
    : AudioProcessor (BusesProperties()
                          .withInput  ("Input",  juce::AudioChannelSet::stereo(), true)
                          .withOutput ("Output", juce::AudioChannelSet::stereo(), true)),
      apvts (*this, nullptr, "PARAMS", createLayout())
{
}

juce::AudioProcessorValueTreeState::ParameterLayout SilkEssProcessor::createLayout()
{
    using namespace juce;
    AudioProcessorValueTreeState::ParameterLayout layout;

    auto hz = AudioParameterFloatAttributes().withLabel ("Hz")
                  .withStringFromValueFunction ([] (float v, int) { return String (v / 1000.0f, 1) + " kHz"; });
    auto dB = AudioParameterFloatAttributes().withLabel ("dB")
                  .withStringFromValueFunction ([] (float v, int) { return String (v, 1) + " dB"; });

    NormalisableRange<float> freqRange (2000.0f, 12000.0f, 1.0f); freqRange.setSkewForCentre (6000.0f);

    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::freq, 1 }, "Frequency", freqRange, 6500.0f, hz));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::threshold, 1 }, "Threshold",
                                                       NormalisableRange<float> (-60.0f, 0.0f, 0.1f), -30.0f, dB));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::range, 1 }, "Range",
                                                       NormalisableRange<float> (0.0f, 24.0f, 0.1f), 8.0f, dB));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::output, 1 }, "Output",
                                                       NormalisableRange<float> (-12.0f, 12.0f, 0.1f), 0.0f, dB));
    layout.add (std::make_unique<AudioParameterChoice> (ParameterID { ParamIDs::mode, 1 }, "Mode", StringArray { "Wide", "Split" }, 0));
    layout.add (std::make_unique<AudioParameterChoice> (ParameterID { ParamIDs::detect, 1 }, "Detect", StringArray { "Manual", "Auto" }, 0));
    layout.add (std::make_unique<AudioParameterBool>   (ParameterID { ParamIDs::listen, 1 }, "Listen", false));
    return layout;
}

void SilkEssProcessor::prepareToPlay (double sampleRate, int)
{
    core.prepare (sampleRate);
    core.setParams (readParams());
}

bool SilkEssProcessor::isBusesLayoutSupported (const BusesLayout& layouts) const
{
    const auto out = layouts.getMainOutputChannelSet();
    if (out != juce::AudioChannelSet::stereo() && out != juce::AudioChannelSet::mono())
        return false;
    return layouts.getMainInputChannelSet() == out;
}

silkess::DeEsserParams SilkEssProcessor::readParams()
{
    auto get = [this] (const char* id) { return apvts.getRawParameterValue (id)->load(); };

    silkess::DeEsserParams p;
    p.freqHz      = get (ParamIDs::freq);
    p.thresholdDb = get (ParamIDs::threshold);
    p.rangeDb     = get (ParamIDs::range);
    p.outputDb    = get (ParamIDs::output);
    p.listen      = get (ParamIDs::listen) > 0.5f;
   #if SILK_PRO
    p.mode   = get (ParamIDs::mode)   > 0.5f ? silkess::Mode::Split     : silkess::Mode::Wide;
    p.detect = get (ParamIDs::detect) > 0.5f ? silkess::Detect::Relative : silkess::Detect::Absolute;
   #else
    p.mode   = silkess::Mode::Wide;        // 無料版は Wide + Manual のみ
    p.detect = silkess::Detect::Absolute;
   #endif
    return p;
}

void SilkEssProcessor::processBlock (juce::AudioBuffer<float>& buffer, juce::MidiBuffer&)
{
    juce::ScopedNoDenormals noDenormals;
    for (int ch = getTotalNumInputChannels(); ch < getTotalNumOutputChannels(); ++ch)
        buffer.clear (ch, 0, buffer.getNumSamples());

    core.setParams (readParams());

    float* l = buffer.getWritePointer (0);
    float* r = buffer.getNumChannels() > 1 ? buffer.getWritePointer (1) : nullptr;
    core.process (l, r, buffer.getNumSamples());
    grDb.store (core.getGainReductionDb());
}

int SilkEssProcessor::getNumPrograms() { return (int) std::size (presets); }

const juce::String SilkEssProcessor::getProgramName (int index)
{
    return juce::isPositiveAndBelow (index, (int) std::size (presets)) ? presets[index].name : "";
}

void SilkEssProcessor::setCurrentProgram (int index)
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
    set (ParamIDs::freq, pr.freq);
    set (ParamIDs::threshold, pr.threshold);
    set (ParamIDs::range, pr.range);
    set (ParamIDs::mode, (float) pr.mode);
    set (ParamIDs::detect, (float) pr.detect);
}

juce::AudioProcessorEditor* SilkEssProcessor::createEditor()
{
    return new SilkEssEditor (*this);
}

void SilkEssProcessor::getStateInformation (juce::MemoryBlock& destData)
{
    if (auto xml = apvts.copyState().createXml())
        copyXmlToBinary (*xml, destData);
}

void SilkEssProcessor::setStateInformation (const void* data, int sizeInBytes)
{
    if (auto xml = getXmlFromBinary (data, sizeInBytes))
        if (xml->hasTagName (apvts.state.getType()))
            apvts.replaceState (juce::ValueTree::fromXml (*xml));
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter()
{
    return new SilkEssProcessor();
}
