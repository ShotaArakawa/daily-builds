#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include <juce_audio_utils/juce_audio_utils.h>
#include "PluginProcessor.h"

class PocketLookAndFeel : public juce::LookAndFeel_V4
{
public:
    PocketLookAndFeel();
    void drawRotarySlider (juce::Graphics&, int x, int y, int w, int h, float pos,
                           float startAngle, float endAngle, juce::Slider&) override;
};

// 全フレームを奥行き付きで描き、現在の Position(LFO込み)の波形を強調表示
class WaveDisplay : public juce::Component
{
public:
    void setState (int bank, float position);
    void paint (juce::Graphics&) override;
private:
    int bank = 0;
    float position = 0.0f;
};

class PocketWaveEditor : public juce::AudioProcessorEditor, private juce::Timer
{
public:
    explicit PocketWaveEditor (PocketWaveProcessor&);
    ~PocketWaveEditor() override;

    void paint (juce::Graphics&) override;
    void resized() override;

private:
    void timerCallback() override;
    void refreshPresetBox();

    struct Knob
    {
        juce::Slider slider;
        juce::Label label;
        std::unique_ptr<juce::AudioProcessorValueTreeState::SliderAttachment> attachment;
    };
    void addKnob (Knob& k, const char* paramId, const juce::String& name);
    void placeKnobs (juce::Rectangle<int> area, std::initializer_list<Knob*> knobs);

    PocketWaveProcessor& processor;
    PocketLookAndFeel lnf;

    WaveDisplay waveDisplay;
    juce::ComboBox bankBox, presetBox;
    juce::TextButton saveButton { "Save" }, loadButton { "Load" };
    std::unique_ptr<juce::FileChooser> chooser;
    std::unique_ptr<juce::AudioProcessorValueTreeState::ComboBoxAttachment> bankAtt;

    Knob position, sub, unison, detune, spread, lfoRate, lfoDepth;
    Knob cutoff, resonance, filterEnv, keyTrack;
    Knob fltA, fltD, fltS, fltR, ampA, ampD, ampS, ampR;
    Knob velocity, glide, gain;

    juce::MidiKeyboardComponent keyboard;

    // セクション枠(paint で描く)
    struct Section { juce::String title; juce::Rectangle<int> bounds; };
    std::vector<Section> sections;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (PocketWaveEditor)
};
