#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "PluginProcessor.h"

class DriftLookAndFeel : public juce::LookAndFeel_V4
{
public:
    DriftLookAndFeel();
    void drawRotarySlider (juce::Graphics&, int x, int y, int w, int h, float pos,
                           float startAngle, float endAngle, juce::Slider&) override;
};

class DriftDelayEditor : public juce::AudioProcessorEditor
{
public:
    explicit DriftDelayEditor (DriftDelayProcessor&);
    ~DriftDelayEditor() override;

    void paint (juce::Graphics&) override;
    void resized() override;

private:
    struct Knob
    {
        juce::Slider slider;
        juce::Label label;
        std::unique_ptr<juce::AudioProcessorValueTreeState::SliderAttachment> attachment;
    };

    void addKnob (Knob& k, const char* paramId, const juce::String& name);

    DriftDelayProcessor& processor;
    DriftLookAndFeel lnf;

    Knob time, feedback, mix, wow, flutter, drive, tone, lowCut, width;
    juce::ToggleButton syncButton { "Sync" }, pingPongButton { "Ping-Pong" };
    juce::ComboBox divisionBox;
    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> syncAtt, pingAtt;
    std::unique_ptr<juce::AudioProcessorValueTreeState::ComboBoxAttachment> divAtt;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (DriftDelayEditor)
};
