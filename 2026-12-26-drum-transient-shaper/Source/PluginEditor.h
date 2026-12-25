#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "PluginProcessor.h"

class HajikiLookAndFeel : public juce::LookAndFeel_V4
{
public:
    HajikiLookAndFeel();
    void drawRotarySlider (juce::Graphics&, int x, int y, int w, int h, float pos,
                           float startAngle, float endAngle, juce::Slider&) override;
    void drawButtonBackground (juce::Graphics&, juce::Button&, const juce::Colour&, bool over, bool down) override;
};

// 直近 約1.3秒の「入力の大きさ」と「かかっているゲイン(+ 持ち上げ / − 下げ)」の流れる表示
class HistoryView : public juce::Component
{
public:
    explicit HistoryView (HajikiProcessor& p) : processor (p) {}
    void setBypassed (bool b) { bypassed = b; }
    void paint (juce::Graphics&) override;

private:
    HajikiProcessor& processor;
    bool bypassed = false;
};

class HajikiEditor : public juce::AudioProcessorEditor, private juce::Timer
{
public:
    explicit HajikiEditor (HajikiProcessor&);
    ~HajikiEditor() override;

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

    HajikiProcessor& processor;
    HajikiLookAndFeel lnf;

    Knob punch, output;
    Knob attack, sustain, speed, focusHz, mix;
    juce::TextButton abButton;
    std::unique_ptr<juce::ParameterAttachment> abAtt;
    juce::TextButton focusButtons[3];
    std::unique_ptr<juce::ParameterAttachment> focusAtt;
    juce::Label focusLabel;
    juce::ComboBox presetBox;
    HistoryView history;
    juce::Label info;
    juce::TooltipWindow tooltips { this, 500 };

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (HajikiEditor)
};
