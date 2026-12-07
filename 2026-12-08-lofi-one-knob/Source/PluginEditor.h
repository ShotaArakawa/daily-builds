#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "PluginProcessor.h"

class HazeLookAndFeel : public juce::LookAndFeel_V4
{
public:
    HazeLookAndFeel();
    void drawRotarySlider (juce::Graphics&, int x, int y, int w, int h, float pos,
                           float startAngle, float endAngle, juce::Slider&) override;
};

// レコード盤風の表示。Amount に合わせて回転が遅くなり、ほこりが増える
class VinylView : public juce::Component
{
public:
    void update (float amount, float level);
    void paint (juce::Graphics&) override;
private:
    float amount = 0.5f, level = 0.0f, angle = 0.0f;
};

class HazeFiEditor : public juce::AudioProcessorEditor, private juce::Timer
{
public:
    explicit HazeFiEditor (HazeFiProcessor&);
    ~HazeFiEditor() override;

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
    void addKnob (Knob& k, const char* paramId, const juce::String& name, bool big = false);

    HazeFiProcessor& processor;
    HazeLookAndFeel lnf;

    Knob amount, mix, output;
    Knob bits, rate, noise, tone, wobble;
    juce::ComboBox noiseTypeBox, presetBox;
    VinylView vinyl;

    std::unique_ptr<juce::AudioProcessorValueTreeState::ComboBoxAttachment> noiseTypeAtt;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (HazeFiEditor)
};
