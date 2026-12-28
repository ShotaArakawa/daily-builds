#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "PluginProcessor.h"

class ZuunLookAndFeel : public juce::LookAndFeel_V4
{
public:
    ZuunLookAndFeel();
    void drawRotarySlider (juce::Graphics&, int x, int y, int w, int h, float pos,
                           float startAngle, float endAngle, juce::Slider&) override;
    void drawButtonBackground (juce::Graphics&, juce::Button&, const juce::Colour&, bool over, bool down) override;
};

// 直近 約1.4秒の「低域の大きさ」「足した倍音」「足したサブ」「リミッター」の流れる表示
class HistoryView : public juce::Component
{
public:
    explicit HistoryView (ZuunProcessor& p) : processor (p) {}
    void setState (bool bypassed, bool phone) { isBypassed = bypassed; isPhone = phone; }
    void paint (juce::Graphics&) override;

private:
    ZuunProcessor& processor;
    bool isBypassed = false, isPhone = false;
};

class ZuunEditor : public juce::AudioProcessorEditor, private juce::Timer
{
public:
    explicit ZuunEditor (ZuunProcessor&);
    ~ZuunEditor() override;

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
    void addToggle (juce::TextButton& b, std::unique_ptr<juce::ParameterAttachment>& att, const char* paramId,
                    const juce::String& onText, const juce::String& offText, bool warm);

    ZuunProcessor& processor;
    ZuunLookAndFeel lnf;

    Knob amount, output;
    Knob freq, character, mono;
    juce::TextButton abButton, phoneButton;
    std::unique_ptr<juce::ParameterAttachment> abAtt, phoneAtt;
    juce::ComboBox presetBox;
    HistoryView history;
    juce::Label info, limitInfo;
    bool phoneOn = false;
    juce::TooltipWindow tooltips { this, 500 };

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (ZuunEditor)
};
