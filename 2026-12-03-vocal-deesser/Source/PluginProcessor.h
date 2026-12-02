#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "dsp/DeEsserCore.h"

namespace ParamIDs
{
    inline constexpr auto freq      = "freq";
    inline constexpr auto threshold = "threshold";
    inline constexpr auto range     = "range";
    inline constexpr auto output    = "output";
    inline constexpr auto mode      = "mode";     // Wide / Split(Pro)
    inline constexpr auto detect    = "detect";   // Manual / Auto(Pro)
    inline constexpr auto listen    = "listen";
}

class SilkEssProcessor : public juce::AudioProcessor
{
public:
    SilkEssProcessor();
    ~SilkEssProcessor() override = default;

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

    // メーター用(エディタのタイマーから読む)
    float getGainReductionDb() const { return grDb.load(); }

    juce::AudioProcessorValueTreeState apvts;
    static juce::AudioProcessorValueTreeState::ParameterLayout createLayout();

private:
    silkess::DeEsserParams readParams();

    silkess::DeEsserCore core;
    std::atomic<float> grDb { 0.0f };
    int currentPreset = 0;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (SilkEssProcessor)
};
