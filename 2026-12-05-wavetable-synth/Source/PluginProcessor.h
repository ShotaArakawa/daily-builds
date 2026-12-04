#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include <juce_audio_utils/juce_audio_utils.h>
#include "dsp/SynthCore.h"

namespace ParamIDs
{
    inline constexpr auto bank      = "bank";
    inline constexpr auto position  = "position";
    inline constexpr auto lfoRate   = "lfoRate";
    inline constexpr auto lfoDepth  = "lfoDepth";
    inline constexpr auto sub       = "sub";
    inline constexpr auto unison    = "unison";
    inline constexpr auto detune    = "detune";
    inline constexpr auto spread    = "spread";
    inline constexpr auto cutoff    = "cutoff";
    inline constexpr auto resonance = "resonance";
    inline constexpr auto filterEnv = "filterEnv";
    inline constexpr auto keyTrack  = "keyTrack";
    inline constexpr auto ampA = "ampA", ampD = "ampD", ampS = "ampS", ampR = "ampR";
    inline constexpr auto fltA = "fltA", fltD = "fltD", fltS = "fltS", fltR = "fltR";
    inline constexpr auto velocity  = "velocity";
    inline constexpr auto glide     = "glide";
    inline constexpr auto gain      = "gain";
}

// Free版で使えるか(バンク・ユニゾン)
namespace Edition
{
   #if PW_PRO
    inline constexpr bool isPro = true;
   #else
    inline constexpr bool isPro = false;
   #endif
    inline bool bankAllowed (int b) { return isPro || b == pocketwave::Wavetables::Classic || b == pocketwave::Wavetables::Vocal; }
    inline int maxUnison() { return isPro ? 4 : 1; }
}

class PocketWaveProcessor : public juce::AudioProcessor
{
public:
    PocketWaveProcessor();
    ~PocketWaveProcessor() override = default;

    void prepareToPlay (double sampleRate, int samplesPerBlock) override;
    void releaseResources() override {}
    bool isBusesLayoutSupported (const BusesLayout& layouts) const override;
    using AudioProcessor::processBlock;
    void processBlock (juce::AudioBuffer<float>&, juce::MidiBuffer&) override;

    juce::AudioProcessorEditor* createEditor() override;
    bool hasEditor() const override { return true; }

    const juce::String getName() const override { return JucePlugin_Name; }
    bool acceptsMidi() const override { return true; }
    bool producesMidi() const override { return false; }
    bool isMidiEffect() const override { return false; }
    double getTailLengthSeconds() const override { return 2.0; }

    int getNumPrograms() override;
    int getCurrentProgram() override { return currentPreset; }
    void setCurrentProgram (int index) override;
    const juce::String getProgramName (int index) override;
    void changeProgramName (int, const juce::String&) override {}

    void getStateInformation (juce::MemoryBlock& destData) override;
    void setStateInformation (const void* data, int sizeInBytes) override;

    // ユーザープリセット(.pwpreset = APVTS の XML)。プリセットパック販売用
    bool savePresetFile (const juce::File& file);
    bool loadPresetFile (const juce::File& file);
    static juce::File userPresetFolder();

    float getDisplayPosition() const;
    int getDisplayBank() const;

    juce::AudioProcessorValueTreeState apvts;
    juce::MidiKeyboardState keyboardState;   // 画面鍵盤(Standalone で音出し確認用)
    static juce::AudioProcessorValueTreeState::ParameterLayout createLayout();

private:
    pocketwave::SynthParams readParams();
    void handleMidi (const juce::MidiMessage&);

    pocketwave::SynthCore core;
    std::atomic<float> displayPosition { 0.0f };
    std::atomic<int> displayVoices { 0 };
    int currentPreset = 0;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (PocketWaveProcessor)
};
