#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "dsp/VocalCompCore.h"

namespace ParamIDs
{
    inline constexpr auto push    = "push";     // 1ノブ(Amount)
    inline constexpr auto mix     = "mix";
    inline constexpr auto output  = "output";
    // ここから下は Pro 版のみ有効(無料版では固定値)
    inline constexpr auto attack  = "attack";
    inline constexpr auto release = "release";
    inline constexpr auto limiter = "limiter";
    inline constexpr auto ceiling = "ceiling";
}

class MaeVoxProcessor : public juce::AudioProcessor
{
public:
    MaeVoxProcessor();
    ~MaeVoxProcessor() override = default;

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
    double getTailLengthSeconds() const override { return 0.0; }

    int getNumPrograms() override;
    int getCurrentProgram() override { return currentPreset; }
    void setCurrentProgram (int index) override;
    const juce::String getProgramName (int index) override;
    void changeProgramName (int, const juce::String&) override {}

    void getStateInformation (juce::MemoryBlock& destData) override;
    void setStateInformation (const void* data, int sizeInBytes) override;

    // エディタのメーター用
    float getReductionDb() const { return grDb.load(); }
    float getMakeupDb() const    { return makeupDb.load(); }
    float getOutputLevel() const { return outLevel.load(); }

    juce::AudioProcessorValueTreeState apvts;
    static juce::AudioProcessorValueTreeState::ParameterLayout createLayout();

private:
    maevox::VocalCompParams readParams();

    maevox::VocalCompCore core;
    std::atomic<float> grDb { 0.0f }, makeupDb { 0.0f }, outLevel { 0.0f };
    int currentPreset = 0;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (MaeVoxProcessor)
};
