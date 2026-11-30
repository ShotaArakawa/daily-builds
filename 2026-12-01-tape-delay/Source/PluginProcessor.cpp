#include "PluginProcessor.h"
#include "PluginEditor.h"

namespace
{
    // 拍数(四分音符 = 1.0)
    constexpr double divisionBeats[] = { 0.25, 1.0 / 3.0, 0.375, 0.5, 2.0 / 3.0, 0.75, 1.0, 1.5, 2.0 };
}

const juce::StringArray& DriftDelayProcessor::divisionNames()
{
    static const juce::StringArray names { "1/16", "1/8T", "1/16D", "1/8", "1/4T", "1/8D", "1/4", "1/4D", "1/2" };
    return names;
}

DriftDelayProcessor::DriftDelayProcessor()
    : AudioProcessor (BusesProperties()
                          .withInput  ("Input",  juce::AudioChannelSet::stereo(), true)
                          .withOutput ("Output", juce::AudioChannelSet::stereo(), true)),
      apvts (*this, nullptr, "PARAMS", createLayout())
{
}

juce::AudioProcessorValueTreeState::ParameterLayout DriftDelayProcessor::createLayout()
{
    using namespace juce;
    AudioProcessorValueTreeState::ParameterLayout layout;

    auto pct = AudioParameterFloatAttributes().withLabel ("%")
                   .withStringFromValueFunction ([] (float v, int) { return String (roundToInt (v * 100.0f)) + "%"; });
    auto hz  = AudioParameterFloatAttributes().withLabel ("Hz")
                   .withStringFromValueFunction ([] (float v, int) { return v >= 1000.0f ? String (v / 1000.0f, 1) + "k" : String (roundToInt (v)); });

    NormalisableRange<float> timeRange (10.0f, 2000.0f, 0.1f); timeRange.setSkewForCentre (350.0f);
    NormalisableRange<float> toneRange (500.0f, 18000.0f, 1.0f); toneRange.setSkewForCentre (4000.0f);
    NormalisableRange<float> cutRange  (20.0f, 1000.0f, 1.0f);   cutRange.setSkewForCentre (150.0f);

    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::time, 1 }, "Time", timeRange, 375.0f,
                                                       AudioParameterFloatAttributes().withLabel ("ms")));
    layout.add (std::make_unique<AudioParameterBool>  (ParameterID { ParamIDs::sync, 1 }, "Sync", false));
    layout.add (std::make_unique<AudioParameterChoice>(ParameterID { ParamIDs::division, 1 }, "Division", divisionNames(), 5));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::feedback, 1 }, "Feedback", NormalisableRange<float> (0.0f, 0.95f), 0.45f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::mix, 1 }, "Mix", NormalisableRange<float> (0.0f, 1.0f), 0.35f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::wow, 1 }, "Wow", NormalisableRange<float> (0.0f, 1.0f), 0.25f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::flutter, 1 }, "Flutter", NormalisableRange<float> (0.0f, 1.0f), 0.15f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::drive, 1 }, "Drive", NormalisableRange<float> (0.0f, 1.0f), 0.3f, pct));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::tone, 1 }, "Tone", toneRange, 6000.0f, hz));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::lowCut, 1 }, "Low Cut", cutRange, 120.0f, hz));
    layout.add (std::make_unique<AudioParameterBool>  (ParameterID { ParamIDs::pingPong, 1 }, "Ping-Pong", true));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::width, 1 }, "Width", NormalisableRange<float> (0.0f, 1.0f), 1.0f, pct));
    return layout;
}

void DriftDelayProcessor::prepareToPlay (double sampleRate, int)
{
    core.prepare (sampleRate);
    core.setParams (readParams());
}

bool DriftDelayProcessor::isBusesLayoutSupported (const BusesLayout& layouts) const
{
    const auto out = layouts.getMainOutputChannelSet();
    if (out != juce::AudioChannelSet::stereo() && out != juce::AudioChannelSet::mono())
        return false;
    return layouts.getMainInputChannelSet() == out;
}

drift::TapeDelayParams DriftDelayProcessor::readParams()
{
    auto get = [this] (const char* id) { return apvts.getRawParameterValue (id)->load(); };

    drift::TapeDelayParams p;
    p.timeMs   = get (ParamIDs::time);
    p.feedback = get (ParamIDs::feedback);
    p.mix      = get (ParamIDs::mix);
    p.wow      = get (ParamIDs::wow);
    p.flutter  = get (ParamIDs::flutter);
    p.drive    = get (ParamIDs::drive);
    p.toneHz   = get (ParamIDs::tone);
    p.lowCutHz = get (ParamIDs::lowCut);
    p.pingPong = get (ParamIDs::pingPong) > 0.5f;
    p.width    = get (ParamIDs::width);

   #if DRIFT_PRO
    if (get (ParamIDs::sync) > 0.5f)
    {
        double bpm = 120.0;
        if (auto* ph = getPlayHead())
            if (auto pos = ph->getPosition())
                if (auto b = pos->getBpm())
                    bpm = *b;
        const int idx = juce::jlimit (0, (int) std::size (divisionBeats) - 1, (int) get (ParamIDs::division));
        p.timeMs = drift::TapeDelayCore::syncedTimeMs (bpm, divisionBeats[idx]);
    }
   #else
    p.width = 1.0f; // 無料版は幅固定・同期なし
   #endif
    return p;
}

void DriftDelayProcessor::processBlock (juce::AudioBuffer<float>& buffer, juce::MidiBuffer&)
{
    juce::ScopedNoDenormals noDenormals;
    for (int ch = getTotalNumInputChannels(); ch < getTotalNumOutputChannels(); ++ch)
        buffer.clear (ch, 0, buffer.getNumSamples());

    core.setParams (readParams());

    float* l = buffer.getWritePointer (0);
    float* r = buffer.getNumChannels() > 1 ? buffer.getWritePointer (1) : nullptr;
    core.process (l, r, buffer.getNumSamples());
}

juce::AudioProcessorEditor* DriftDelayProcessor::createEditor()
{
    return new DriftDelayEditor (*this);
}

void DriftDelayProcessor::getStateInformation (juce::MemoryBlock& destData)
{
    if (auto xml = apvts.copyState().createXml())
        copyXmlToBinary (*xml, destData);
}

void DriftDelayProcessor::setStateInformation (const void* data, int sizeInBytes)
{
    if (auto xml = getXmlFromBinary (data, sizeInBytes))
        if (xml->hasTagName (apvts.state.getType()))
            apvts.replaceState (juce::ValueTree::fromXml (*xml));
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter()
{
    return new DriftDelayProcessor();
}
