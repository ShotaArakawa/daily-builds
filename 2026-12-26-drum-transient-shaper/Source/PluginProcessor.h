#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "dsp/ShaperCore.h"
#include <array>

namespace ParamIDs
{
    inline constexpr auto punch   = "punch";    // 1ノブ(−100% 丸める 〜 +100% 立てる)
    inline constexpr auto before  = "before";   // Before/After(true = 原音を聴く)
    inline constexpr auto output  = "output";
    // ここから下は Pro 版のみ有効
    inline constexpr auto attack  = "attack";
    inline constexpr auto sustain = "sustain";
    inline constexpr auto speed   = "speed";
    inline constexpr auto focus   = "focus";
    inline constexpr auto focusHz = "focushz";
    inline constexpr auto mix     = "mix";
}

class HajikiProcessor : public juce::AudioProcessor
{
public:
    HajikiProcessor();
    ~HajikiProcessor() override = default;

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

    // 表示用の履歴(約 2.7ms ごとに1点: 入力ピーク[dB] とゲインの最小/最大[dB])
    static constexpr int historySize = 512;
    struct HistoryPoint { float peakDb, minDb, maxDb; };
    int getHistoryWriteIndex() const { return histWrite.load(); }
    HistoryPoint getHistory (int index) const
    {
        const auto i = (size_t) ((index % historySize + historySize) % historySize);
        return { histPeak[i].load(), histMin[i].load(), histMax[i].load() };
    }
    hajiki::ShaperParams getEffectiveParams() { return readParams(); }

    juce::AudioProcessorValueTreeState apvts;
    static juce::AudioProcessorValueTreeState::ParameterLayout createLayout();

private:
    hajiki::ShaperParams readParams();

    hajiki::ShaperCore core;
    std::array<std::atomic<float>, historySize> histPeak {}, histMin {}, histMax {};
    std::atomic<int> histWrite { 0 };
    int currentPreset = 0;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (HajikiProcessor)
};
