#include "PluginProcessor.h"
#include "PluginEditor.h"

namespace
{
    // プリセット(無料版では Amount と Mix だけが反映される)
    struct Preset { const char* name; float amount, mix, bits, rate, noise, tone, wobble; int noiseType; };
    constexpr Preset presets[] = {
        { "Default",            0.50f, 1.00f, 0.60f, 0.50f, 0.60f, 0.70f, 0.50f, 0 },
        { "Dusty Vinyl",        0.70f, 1.00f, 0.30f, 0.30f, 0.90f, 0.75f, 0.35f, 0 },
        { "Old Cassette",       0.65f, 1.00f, 0.20f, 0.25f, 0.70f, 0.60f, 0.90f, 1 },
        { "Sampler 12bit",      0.80f, 1.00f, 0.45f, 0.75f, 0.20f, 0.40f, 0.10f, 1 },
        { "Phone Speaker",      0.85f, 1.00f, 0.50f, 0.65f, 0.30f, 1.00f, 0.15f, 2 },
        { "Subtle Glue (Bus)",  0.35f, 0.60f, 0.40f, 0.20f, 0.40f, 0.60f, 0.30f, 0 },
    };
}

HazeFiProcessor::HazeFiProcessor()
    : AudioProcessor (BusesProperties()
                          .withInput  ("Input",  juce::AudioChannelSet::stereo(), true)
                          .withOutput ("Output", juce::AudioChannelSet::stereo(), true)),
      apvts (*this, nullptr, "PARAMS", createLayout())
{
}

juce::AudioProcessorValueTreeState::ParameterLayout HazeFiProcessor::createLayout()
{
    using namespace juce;
    AudioProcessorValueTreeState::ParameterLayout layout;

    auto pct = AudioParameterFloatAttributes().withLabel ("%")
                   .withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (v * 100.0f)) + " %"; });
    auto dB = AudioParameterFloatAttributes().withLabel ("dB")
                  .withStringFromValueFunction ([] (float v, int) { return String (v, 1) + " dB"; });
    const NormalisableRange<float> unit (0.0f, 1.0f, 0.001f);
    const auto d = hazefi::defaultDepths();

    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::amount, 1 }, "Amount", unit, 0.5f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::mix, 1 },    "Mix",    unit, 1.0f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::output, 1 }, "Output",
                                                       NormalisableRange<float> (-12.0f, 12.0f, 0.1f), 0.0f, dB));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::bits, 1 },   "Bits Depth",   unit, d.bits, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::rate, 1 },   "Rate Depth",   unit, d.rate, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::noise, 1 },  "Noise Depth",  unit, d.noise, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::tone, 1 },   "Tone Depth",   unit, d.tone, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::wobble, 1 }, "Wobble Depth", unit, d.wobble, pct));
    layout.add (std::make_unique<AudioParameterChoice> (ParameterID { ParamIDs::noiseType, 1 }, "Noise Type",
                                                        StringArray { "Vinyl", "Tape", "Hum" }, 0));
    return layout;
}

void HazeFiProcessor::prepareToPlay (double sampleRate, int)
{
    core.prepare (sampleRate);
    core.setParams (readParams());
    setLatencySamples (core.getLatencySamples());
}

bool HazeFiProcessor::isBusesLayoutSupported (const BusesLayout& layouts) const
{
    const auto out = layouts.getMainOutputChannelSet();
    if (out != juce::AudioChannelSet::stereo() && out != juce::AudioChannelSet::mono())
        return false;
    return layouts.getMainInputChannelSet() == out;
}

hazefi::LofiParams HazeFiProcessor::readParams()
{
    auto get = [this] (const char* id) { return apvts.getRawParameterValue (id)->load(); };

    hazefi::LofiParams p;
    p.amount   = get (ParamIDs::amount);
    p.mix      = get (ParamIDs::mix);
    p.outputDb = get (ParamIDs::output);
   #if HAZE_PRO
    p.depths.bits   = get (ParamIDs::bits);
    p.depths.rate   = get (ParamIDs::rate);
    p.depths.noise  = get (ParamIDs::noise);
    p.depths.tone   = get (ParamIDs::tone);
    p.depths.wobble = get (ParamIDs::wobble);
    p.noiseType = (hazefi::NoiseType) juce::jlimit (0, 2, (int) get (ParamIDs::noiseType));
   #else
    p.depths    = hazefi::defaultDepths();  // 無料版はバランスを固定した1ノブ
    p.noiseType = hazefi::NoiseType::Vinyl;
   #endif
    return p;
}

void HazeFiProcessor::processBlock (juce::AudioBuffer<float>& buffer, juce::MidiBuffer&)
{
    juce::ScopedNoDenormals noDenormals;
    for (int ch = getTotalNumInputChannels(); ch < getTotalNumOutputChannels(); ++ch)
        buffer.clear (ch, 0, buffer.getNumSamples());

    core.setParams (readParams());

    float* l = buffer.getWritePointer (0);
    float* r = buffer.getNumChannels() > 1 ? buffer.getWritePointer (1) : nullptr;
    core.process (l, r, buffer.getNumSamples());
    outLevel.store (buffer.getMagnitude (0, buffer.getNumSamples()));
}

int HazeFiProcessor::getNumPrograms() { return (int) std::size (presets); }

const juce::String HazeFiProcessor::getProgramName (int index)
{
    return juce::isPositiveAndBelow (index, (int) std::size (presets)) ? presets[index].name : "";
}

void HazeFiProcessor::setCurrentProgram (int index)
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
    set (ParamIDs::amount, pr.amount);
    set (ParamIDs::mix, pr.mix);
    set (ParamIDs::bits, pr.bits);
    set (ParamIDs::rate, pr.rate);
    set (ParamIDs::noise, pr.noise);
    set (ParamIDs::tone, pr.tone);
    set (ParamIDs::wobble, pr.wobble);
    set (ParamIDs::noiseType, (float) pr.noiseType);
}

juce::AudioProcessorEditor* HazeFiProcessor::createEditor()
{
    return new HazeFiEditor (*this);
}

void HazeFiProcessor::getStateInformation (juce::MemoryBlock& destData)
{
    if (auto xml = apvts.copyState().createXml())
        copyXmlToBinary (*xml, destData);
}

void HazeFiProcessor::setStateInformation (const void* data, int sizeInBytes)
{
    if (auto xml = getXmlFromBinary (data, sizeInBytes))
        if (xml->hasTagName (apvts.state.getType()))
            apvts.replaceState (juce::ValueTree::fromXml (*xml));
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter()
{
    return new HazeFiProcessor();
}
