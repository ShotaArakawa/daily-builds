#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "PluginProcessor.h"

class SilkLookAndFeel : public juce::LookAndFeel_V4
{
public:
    SilkLookAndFeel();
    void drawRotarySlider (juce::Graphics&, int x, int y, int w, int h, float pos,
                           float startAngle, float endAngle, juce::Slider&) override;
};

// ゲインリダクション・メーター(縦バー、0〜24dB)
class GrMeter : public juce::Component
{
public:
    void setValue (float db) { value = db; repaint(); }
    void paint (juce::Graphics&) override;
private:
    float value = 0.0f;
};

class SilkEssEditor : public juce::AudioProcessorEditor, private juce::Timer
{
public:
    explicit SilkEssEditor (SilkEssProcessor&);
    ~SilkEssEditor() override;

    void paint (juce::Graphics&) override;
    void resized() override;

private:
    void timerCallback() override;

    struct Knob
    {
        juce::Slider slider;
        juce::Label label;
        std::unique_ptr<juce::AudioProcessorValueTreeState::SliderAttachment> attachment;
    };
    void addKnob (Knob& k, const char* paramId, const juce::String& name);

    SilkEssProcessor& processor;
    SilkLookAndFeel lnf;

    Knob freq, threshold, range, output;
    juce::ComboBox modeBox, detectBox, presetBox;
    juce::ToggleButton listenButton { "Listen (S only)" };
    GrMeter meter;
    float meterSmoothed = 0.0f;

    std::unique_ptr<juce::AudioProcessorValueTreeState::ComboBoxAttachment> modeAtt, detectAtt;
    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> listenAtt;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (SilkEssEditor)
};
