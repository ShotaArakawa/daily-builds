#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "dsp/DoublerCore.h"

namespace ParamIDs
{
    inline constexpr auto width   = "width";    // 1ノブ(Amount)
    inline constexpr auto output  = "output";
    inline constexpr auto mono    = "mono";     // モノ互換チェック(無料版も使える)
    // ここから下は Pro 版のみ有効(無料版では固定値)
    inline constexpr auto voices  = "voices";   // 2 / 4 / 6
    inline constexpr auto shift   = "shift";    // 半音
    inline constexpr auto lowCut  = "lowcut";
    inline constexpr auto spread  = "spread";
}

class WingVoxProcessor : public juce::AudioProcessor
{
public:
    WingVoxProcessor();
    ~WingVoxProcessor() override = default;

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
    double getTailLengthSeconds() const override { return 0.1; }

    int getNumPrograms() override;
    int getCurrentProgram() override { return currentPreset; }
    void setCurrentProgram (int index) override;
    const juce::String getProgramName (int index) override;
    void changeProgramName (int, const juce::String&) override {}

    void getStateInformation (juce::MemoryBlock& destData) override;
    void setStateInformation (const void* data, int sizeInBytes) override;

    // エディタの表示用
    float getCorrelation() const { return correlation.load(); }
    float getVoiceMod (int k) const { return voiceMod[(size_t) k].load(); }
    float getOutputLevel() const { return outLevel.load(); }
    wingvox::DoublerParams getEffectiveParams() { return readParams(); }

    juce::AudioProcessorValueTreeState apvts;
    static juce::AudioProcessorValueTreeState::ParameterLayout createLayout();

private:
    wingvox::DoublerParams readParams();

    wingvox::DoublerCore core;
    std::atomic<float> correlation { 1.0f }, outLevel { 0.0f };
    std::array<std::atomic<float>, wingvox::kMaxVoices> voiceMod {};
    int currentPreset = 0;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (WingVoxProcessor)
};
