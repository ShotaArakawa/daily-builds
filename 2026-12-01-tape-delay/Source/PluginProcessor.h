#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "dsp/TapeDelayCore.h"

namespace ParamIDs
{
    inline constexpr auto time     = "time";
    inline constexpr auto sync     = "sync";
    inline constexpr auto division = "division";
    inline constexpr auto feedback = "feedback";
    inline constexpr auto mix      = "mix";
    inline constexpr auto wow      = "wow";
    inline constexpr auto flutter  = "flutter";
    inline constexpr auto drive    = "drive";
    inline constexpr auto tone     = "tone";
    inline constexpr auto lowCut   = "lowcut";
    inline constexpr auto pingPong = "pingpong";
    inline constexpr auto width    = "width";
}

class DriftDelayProcessor : public juce::AudioProcessor
{
public:
    DriftDelayProcessor();
    ~DriftDelayProcessor() override = default;

    void prepareToPlay (double sampleRate, int samplesPerBlock) override;
    void releaseResources() override {}
    bool isBusesLayoutSupported (const BusesLayout& layouts) const override;
    using AudioProcessor::processBlock;
    void processBlock (juce::AudioBuffer<float>&, juce::MidiBuffer&) override;

    juce::AudioProcessorEditor* createEditor() override;
    bool hasEditor() const override { return true; }

    const juce::String getName() const override { return JucePlugin_Name; }
    bool acceptsMidi() const override { return false; }
    bool producesMidi() const override { return false; }
    bool isMidiEffect() const override { return false; }
    double getTailLengthSeconds() const override { return 8.0; }

    int getNumPrograms() override { return 1; }
    int getCurrentProgram() override { return 0; }
    void setCurrentProgram (int) override {}
    const juce::String getProgramName (int) override { return {}; }
    void changeProgramName (int, const juce::String&) override {}

    void getStateInformation (juce::MemoryBlock& destData) override;
    void setStateInformation (const void* data, int sizeInBytes) override;

    juce::AudioProcessorValueTreeState apvts;
    static juce::AudioProcessorValueTreeState::ParameterLayout createLayout();
    static const juce::StringArray& divisionNames();

private:
    drift::TapeDelayParams readParams();

    drift::TapeDelayCore core;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (DriftDelayProcessor)
};
