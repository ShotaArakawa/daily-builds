#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "dsp/LoudnessCore.h"

namespace ParamIDs
{
    inline constexpr auto target    = "target";    // 配信先プリセット(Pro 版のみ切替可。無料版は YouTube / Spotify の -14 LUFS 固定)
    inline constexpr auto autoReset = "autoReset"; // 再生開始で計測をリセット
}

class LoudNaviProcessor : public juce::AudioProcessor
{
public:
    LoudNaviProcessor();
    ~LoudNaviProcessor() override = default;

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

    int getNumPrograms() override { return 1; }
    int getCurrentProgram() override { return 0; }
    void setCurrentProgram (int) override {}
    const juce::String getProgramName (int) override { return "Default"; }
    void changeProgramName (int, const juce::String&) override {}

    void getStateInformation (juce::MemoryBlock& destData) override;
    void setStateInformation (const void* data, int sizeInBytes) override;

    // --- エディタ用(どのスレッドから読んでもよい) ---
    struct Snapshot
    {
        float momentary, shortTerm, integrated, lra, truePeak, momentaryMax, shortTermMax;
        double seconds;
    };
    Snapshot getSnapshot() const;
    const loudnavi::TargetPreset& getTarget() const;
    void requestReset() { resetRequested.store (true); }

    // 100ms ごとのショートターム値の履歴(単一ライタ/単一リーダのリング)
    static constexpr int historySize = 8192;
    uint64_t getHistoryWriteCount() const { return historyWrite.load (std::memory_order_acquire); }
    float getHistoryValue (uint64_t index) const { return history[(size_t) (index % historySize)].load (std::memory_order_relaxed); }

    // リファレンス比較(Pro): いまの計測値を「お手本」として保存し、差を表示する
    struct Reference { bool valid = false; float integrated = 0, lra = 0, truePeak = 0; };
    void captureReference();
    void clearReference();
    Reference getReference() const;

    juce::AudioProcessorValueTreeState apvts;
    static juce::AudioProcessorValueTreeState::ParameterLayout createLayout();

private:
    loudnavi::LoudnessCore core;
    std::atomic<bool> resetRequested { false };
    bool wasPlaying = false;

    std::atomic<float> aMom { loudnavi::kNegInf }, aShort { loudnavi::kNegInf }, aInt { loudnavi::kNegInf },
                       aLra { 0.0f }, aTp { loudnavi::kNegInf }, aMomMax { loudnavi::kNegInf }, aShortMax { loudnavi::kNegInf };
    std::atomic<double> aSeconds { 0.0 };

    std::array<std::atomic<float>, historySize> history {};
    std::atomic<uint64_t> historyWrite { 0 };

    juce::CriticalSection refLock;
    Reference reference;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (LoudNaviProcessor)
};
