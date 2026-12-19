#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "dsp/ReverbCore.h"

namespace ParamIDs
{
    inline constexpr auto space    = "space";    // 1ノブ
    inline constexpr auto output   = "output";
    // ここから下は Pro 版のみ有効(無料版は SPACE から自動)
    inline constexpr auto mode     = "mode";     // Auto / Room / Plate / Hall
    inline constexpr auto preDelay = "predelay";
    inline constexpr auto duck     = "duck";
    inline constexpr auto width    = "width";
}

class HaloVoxProcessor : public juce::AudioProcessor
{
public:
    HaloVoxProcessor();
    ~HaloVoxProcessor() override = default;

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
    double getTailLengthSeconds() const override { return 5.0; }

    int getNumPrograms() override;
    int getCurrentProgram() override { return currentPreset; }
    void setCurrentProgram (int index) override;
    const juce::String getProgramName (int index) override;
    void changeProgramName (int, const juce::String&) override {}

    void getStateInformation (juce::MemoryBlock& destData) override;
    void setStateInformation (const void* data, int sizeInBytes) override;

    // エディタの表示用
    float getDuckDb() const { return duckDb.load(); }
    float getWetLevel() const { return wetLevel.load(); }
    float getInputLevel() const { return inLevel.load(); }
    halovox::ReverbParams getEffectiveParams() { return readParams(); }

    juce::AudioProcessorValueTreeState apvts;
    static juce::AudioProcessorValueTreeState::ParameterLayout createLayout();

private:
    halovox::ReverbParams readParams();

    halovox::ReverbCore core;
    std::atomic<float> duckDb { 0.0f }, wetLevel { 0.0f }, inLevel { 0.0f };
    int currentPreset = 0;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (HaloVoxProcessor)
};
