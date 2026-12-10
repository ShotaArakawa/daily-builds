#include "PluginProcessor.h"
#include "PluginEditor.h"

namespace
{
    // プリセット(無料版では Push と Mix だけが反映される)
    struct Preset { const char* name; float push, mix, attack, release; bool limiter; float ceiling; };
    constexpr Preset presets[] = {
        { "Default",              0.50f, 1.00f,  8.0f, 120.0f, false, -1.0f },
        { "Pop Vocal (Front)",    0.70f, 1.00f,  5.0f, 100.0f, true,  -1.0f },
        { "Ballad (Gentle)",      0.35f, 1.00f, 15.0f, 250.0f, false, -1.0f },
        { "Rap / Fast Words",     0.75f, 1.00f,  2.0f,  60.0f, true,  -1.0f },
        { "Narration / Podcast",  0.60f, 1.00f, 10.0f, 180.0f, true,  -2.0f },
        { "Parallel Thick",       0.95f, 0.45f,  3.0f,  90.0f, false, -1.0f },
    };
}

MaeVoxProcessor::MaeVoxProcessor()
    : AudioProcessor (BusesProperties()
                          .withInput  ("Input",  juce::AudioChannelSet::stereo(), true)
                          .withOutput ("Output", juce::AudioChannelSet::stereo(), true)),
      apvts (*this, nullptr, "PARAMS", createLayout())
{
}

juce::AudioProcessorValueTreeState::ParameterLayout MaeVoxProcessor::createLayout()
{
    using namespace juce;
    AudioProcessorValueTreeState::ParameterLayout layout;

    auto pct = AudioParameterFloatAttributes().withLabel ("%")
                   .withStringFromValueFunction ([] (float v, int) { return String (roundToInt (v * 100.0f)) + " %"; });
    auto dB = AudioParameterFloatAttributes().withLabel ("dB")
                  .withStringFromValueFunction ([] (float v, int) { return String (v, 1) + " dB"; });
    auto ms = AudioParameterFloatAttributes().withLabel ("ms")
                  .withStringFromValueFunction ([] (float v, int) { return String (v, v < 10.0f ? 1 : 0) + " ms"; });
    const NormalisableRange<float> unit (0.0f, 1.0f, 0.001f);
    NormalisableRange<float> atkRange (0.5f, 50.0f, 0.1f); atkRange.setSkewForCentre (8.0f);
    NormalisableRange<float> relRange (20.0f, 800.0f, 1.0f); relRange.setSkewForCentre (120.0f);

    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::push, 1 },   "Push",   unit, 0.5f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::mix, 1 },    "Mix",    unit, 1.0f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::output, 1 }, "Output",
                                                       NormalisableRange<float> (-12.0f, 12.0f, 0.1f), 0.0f, dB));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::attack, 1 },  "Attack",  atkRange, 8.0f, ms));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::release, 1 }, "Release", relRange, 120.0f, ms));
    layout.add (std::make_unique<AudioParameterBool>  (ParameterID { ParamIDs::limiter, 1 }, "Limiter", false));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::ceiling, 1 }, "Ceiling",
                                                       NormalisableRange<float> (-12.0f, 0.0f, 0.1f), -1.0f, dB));
    return layout;
}

void MaeVoxProcessor::prepareToPlay (double sampleRate, int)
{
    core.prepare (sampleRate);
    core.setParams (readParams());
    setLatencySamples (core.getLatencySamples());
}

bool MaeVoxProcessor::isBusesLayoutSupported (const BusesLayout& layouts) const
{
    const auto out = layouts.getMainOutputChannelSet();
    if (out != juce::AudioChannelSet::stereo() && out != juce::AudioChannelSet::mono())
        return false;
    return layouts.getMainInputChannelSet() == out;
}

maevox::VocalCompParams MaeVoxProcessor::readParams()
{
    auto get = [this] (const char* id) { return apvts.getRawParameterValue (id)->load(); };

    maevox::VocalCompParams p;
    p.amount   = get (ParamIDs::push);
    p.mix      = get (ParamIDs::mix);
    p.outputDb = get (ParamIDs::output);
   #if MAEVOX_PRO
    p.attackMs  = get (ParamIDs::attack);
    p.releaseMs = get (ParamIDs::release);
    p.limiter   = get (ParamIDs::limiter) > 0.5f;
    p.ceilingDb = get (ParamIDs::ceiling);
   #endif
    // 無料版は VocalCompParams の既定値(8ms / 120ms / リミッターなし)のまま
    return p;
}

void MaeVoxProcessor::processBlock (juce::AudioBuffer<float>& buffer, juce::MidiBuffer&)
{
    juce::ScopedNoDenormals noDenormals;
    for (int ch = getTotalNumInputChannels(); ch < getTotalNumOutputChannels(); ++ch)
        buffer.clear (ch, 0, buffer.getNumSamples());

    core.setParams (readParams());

    float* l = buffer.getWritePointer (0);
    float* r = buffer.getNumChannels() > 1 ? buffer.getWritePointer (1) : nullptr;
    core.process (l, r, buffer.getNumSamples());

    grDb.store (core.getReductionDb());
    makeupDb.store (core.getMakeupDb());
    outLevel.store (buffer.getMagnitude (0, buffer.getNumSamples()));
}

int MaeVoxProcessor::getNumPrograms() { return (int) std::size (presets); }

const juce::String MaeVoxProcessor::getProgramName (int index)
{
    return juce::isPositiveAndBelow (index, (int) std::size (presets)) ? presets[index].name : "";
}

void MaeVoxProcessor::setCurrentProgram (int index)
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
    set (ParamIDs::push, pr.push);
    set (ParamIDs::mix, pr.mix);
    set (ParamIDs::attack, pr.attack);
    set (ParamIDs::release, pr.release);
    set (ParamIDs::limiter, pr.limiter ? 1.0f : 0.0f);
    set (ParamIDs::ceiling, pr.ceiling);
}

juce::AudioProcessorEditor* MaeVoxProcessor::createEditor()
{
    return new MaeVoxEditor (*this);
}

void MaeVoxProcessor::getStateInformation (juce::MemoryBlock& destData)
{
    if (auto xml = apvts.copyState().createXml())
        copyXmlToBinary (*xml, destData);
}

void MaeVoxProcessor::setStateInformation (const void* data, int sizeInBytes)
{
    if (auto xml = getXmlFromBinary (data, sizeInBytes))
        if (xml->hasTagName (apvts.state.getType()))
            apvts.replaceState (juce::ValueTree::fromXml (*xml));
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter()
{
    return new MaeVoxProcessor();
}
