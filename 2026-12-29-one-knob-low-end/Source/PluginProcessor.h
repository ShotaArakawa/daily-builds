#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "dsp/LowCore.h"
#include <array>

namespace ParamIDs
{
    inline constexpr auto zuun      = "zuun";      // 1ノブ(0〜100%)
    inline constexpr auto before    = "before";    // Before/After(true = 原音を聴く)
    inline constexpr auto phone     = "phone";     // スマホ相当で聴く(モニター用)
    inline constexpr auto output    = "output";
    // ここから下は Pro 版のみ有効
    inline constexpr auto freq      = "freq";
    inline constexpr auto character = "character";
    inline constexpr auto mono      = "mono";
}

class ZuunProcessor : public juce::AudioProcessor
{
public:
    ZuunProcessor();
    ~ZuunProcessor() override = default;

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

    // 表示用の履歴(128 サンプルごとに1点: 低域の大きさ・足した倍音・足したサブ・リミッター[dB])
    static constexpr int historySize = 512;
    struct HistoryPoint { float lowDb, harmDb, subDb, grDb; };
    int getHistoryWriteIndex() const { return histWrite.load(); }
    HistoryPoint getHistory (int index) const
    {
        const auto i = (size_t) ((index % historySize + historySize) % historySize);
        return { histLow[i].load(), histHarm[i].load(), histSub[i].load(), histGr[i].load() };
    }
    zuun::LowParams getEffectiveParams() { return readParams(); }

    juce::AudioProcessorValueTreeState apvts;
    static juce::AudioProcessorValueTreeState::ParameterLayout createLayout();

private:
    zuun::LowParams readParams();

    zuun::LowCore core;
    std::array<std::atomic<float>, historySize> histLow {}, histHarm {}, histSub {}, histGr {};
    std::atomic<int> histWrite { 0 };
    int currentPreset = 0;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (ZuunProcessor)
};
