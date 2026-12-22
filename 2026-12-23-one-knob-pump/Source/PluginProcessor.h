#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "dsp/PumpCore.h"

namespace ParamIDs
{
    inline constexpr auto pump    = "pump";     // 1ノブ(深さ+戻りの長さ)
    inline constexpr auto curve   = "curve";    // Smooth / Punch / Hard / Custom(Custom は Pro)
    inline constexpr auto output  = "output";
    // ここから下は Pro 版のみ有効(無料版は 1/4 固定・全帯域)
    inline constexpr auto rate    = "rate";
    inline constexpr auto hold    = "hold";
    inline constexpr auto release = "release";
    inline constexpr auto tension = "tension";
    inline constexpr auto lowOnly = "lowonly";
    inline constexpr auto xover   = "xover";
}

class NoriPumpProcessor : public juce::AudioProcessor
{
public:
    NoriPumpProcessor();
    ~NoriPumpProcessor() override = default;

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

    // エディタの表示用
    float getGain() const { return gainNow.load(); }
    double getPhase() const { return phaseNow.load(); }
    double getTempo() const { return tempoNow.load(); }
    bool isHostPlaying() const { return playingNow.load(); }
    noripump::PumpParams getEffectiveParams() { return readParams(); }

    juce::AudioProcessorValueTreeState apvts;
    static juce::AudioProcessorValueTreeState::ParameterLayout createLayout();

private:
    noripump::PumpParams readParams();

    noripump::PumpCore core;
    std::atomic<float> gainNow { 1.0f };
    std::atomic<double> phaseNow { 0.0 }, tempoNow { 120.0 };
    std::atomic<bool> playingNow { false };
    int currentPreset = 0;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (NoriPumpProcessor)
};
