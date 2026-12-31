#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "PluginProcessor.h"

class AtsuLookAndFeel : public juce::LookAndFeel_V4
{
public:
    AtsuLookAndFeel();
    void drawRotarySlider (juce::Graphics&, int x, int y, int w, int h, float pos,
                           float startAngle, float endAngle, juce::Slider&) override;
    void drawButtonBackground (juce::Graphics&, juce::Button&, const juce::Colour&, bool over, bool down) override;
};

// 直近 約1.4秒の「入力」「出力」「リミッター」「クリップ」の流れる表示
class HistoryView : public juce::Component
{
public:
    HistoryView (AtsuProcessor& p) : processor (p) {}
    void setState (bool bypassed, float ceilingDb) { isBypassed = bypassed; ceiling = ceilingDb; }
    void paint (juce::Graphics&) override;

private:
    AtsuProcessor& processor;
    bool isBypassed = false;
    float ceiling = -1.0f;
};

// 出力のラウドネスと目標との差(色で知らせる)
class LoudPanel : public juce::Component
{
public:
    void setValues (const AtsuProcessor::Loudness& l, float targetLufs, float ceilingDb, bool matchOn)
    {
        loud = l; target = targetLufs; ceiling = ceilingDb; match = matchOn;
    }
    void paint (juce::Graphics&) override;
    static juce::Colour colourFor (float shortTerm, float target);

private:
    AtsuProcessor::Loudness loud { -100.0f, -100.0f, -100.0f, 0.0f };
    float target = -14.0f, ceiling = -1.0f;
    bool match = false;
};

class AtsuEditor : public juce::AudioProcessorEditor, private juce::Timer
{
public:
    explicit AtsuEditor (AtsuProcessor&);
    ~AtsuEditor() override;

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

    AtsuProcessor& processor;
    AtsuLookAndFeel lnf;

    Knob amount;
    Knob ceiling, release, width;
    juce::TextButton abButton, matchButton, resetButton, learnButton;
    std::unique_ptr<juce::ParameterAttachment> abAtt, matchAtt, styleAtt;
    std::array<juce::TextButton, 3> styleButtons;
    juce::ComboBox presetBox, targetBox;
    std::unique_ptr<juce::AudioProcessorValueTreeState::ComboBoxAttachment> targetAtt;
    HistoryView history;
    LoudPanel loudPanel;
    juce::Label info, learnInfo, styleLabel;
    bool matchOn = false;
    juce::TooltipWindow tooltips { this, 500 };

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (AtsuEditor)
};
