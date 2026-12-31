#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include <juce_events/juce_events.h>
#include "dsp/AtsuCore.h"
#include <array>
#include <atomic>
#include <thread>

namespace ParamIDs
{
    inline constexpr auto atsu    = "atsu";     // 1ノブ(0〜100% = +0〜+18dB)
    inline constexpr auto before  = "before";   // BEFORE/AFTER(true = 原音)
    inline constexpr auto match   = "match";    // 同じ音量で聴き比べ
    inline constexpr auto target  = "target";   // 目標(表示と自動合わせ用)
    // ここから下は Pro 版のみ有効
    inline constexpr auto ceiling = "ceiling";
    inline constexpr auto release = "release";
    inline constexpr auto style   = "style";
    inline constexpr auto width   = "width";
}

// 目標ラウドネス(配信サービスの公開されている推奨値・ノーマライズ基準の目安)
struct LoudTarget { const char* name; float lufs; };
inline constexpr LoudTarget loudTargets[] = {
    { "YouTube  -14 LUFS",      -14.0f },
    { "Spotify  -14 LUFS",      -14.0f },
    { "Apple Music  -16 LUFS",  -16.0f },
    { "Amazon Music  -14 LUFS", -14.0f },
    { "Loud Master  -9 LUFS",    -9.0f },
};
inline constexpr int numLoudTargets = (int) (sizeof (loudTargets) / sizeof (loudTargets[0]));

class AtsuProcessor : public juce::AudioProcessor, private juce::Timer
{
public:
    AtsuProcessor();
    ~AtsuProcessor() override;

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

    // 表示用の履歴(128 サンプルごとに1点: 入力ピーク・出力ピーク・リミッター・クリップ[dB])
    static constexpr int historySize = 512;
    struct HistoryPoint { float inDb, outDb, grDb, clipDb; };
    int getHistoryWriteIndex() const { return histWrite.load(); }
    HistoryPoint getHistory (int index) const
    {
        const auto i = (size_t) ((index % historySize + historySize) % historySize);
        return { histIn[i].load(), histOut[i].load(), histGr[i].load(), histClip[i].load() };
    }

    struct Loudness { float shortTerm, integrated, truePeak, matchDb; };
    Loudness getLoudness() const { return { lShort.load(), lInt.load(), lTp.load(), lMatch.load() }; }
    void requestLoudnessReset() { resetRequested = true; }
    float getTargetLufs();

    atsu::AtsuParams getEffectiveParams() { return readParams(); }

    // --- LUFS 自動合わせ(Pro) ---
    enum class LearnState { idle, recording, analyzing, done };
    static constexpr double learnSeconds = 8.0;
    void startLearning();
    void cancelLearning();
    LearnState getLearnState() const { return learnState.load(); }
    float getLearnProgress() const;
    atsu::AutoResult getLearnResult() const { return { learnAmount.load(), learnLufs.load(), learnReached.load() }; }
    void acknowledgeLearnResult() { learnState = LearnState::idle; }

    juce::AudioProcessorValueTreeState apvts;
    static juce::AudioProcessorValueTreeState::ParameterLayout createLayout();

private:
    atsu::AtsuParams readParams();
    void joinLearnThread();
    void timerCallback() override;

    atsu::AtsuCore core;
    double currentRate = 48000.0;
    std::array<std::atomic<float>, historySize> histIn {}, histOut {}, histGr {}, histClip {};
    std::atomic<int> histWrite { 0 };
    std::atomic<float> lShort { -100.0f }, lInt { -100.0f }, lTp { -100.0f }, lMatch { 0.0f };
    std::atomic<bool> resetRequested { false };
    int currentPreset = 0;

    std::vector<float> learnL, learnR;
    std::atomic<int> learnPos { 0 };
    std::atomic<LearnState> learnState { LearnState::idle };
    std::atomic<float> learnAmount { 0.0f }, learnLufs { 0.0f };
    std::atomic<bool> learnReached { false };
    std::thread learnThread;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (AtsuProcessor)
};
