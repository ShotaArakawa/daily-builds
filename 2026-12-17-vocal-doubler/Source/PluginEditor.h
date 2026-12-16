#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "PluginProcessor.h"

class WingLookAndFeel : public juce::LookAndFeel_V4
{
public:
    WingLookAndFeel();
    void drawRotarySlider (juce::Graphics&, int x, int y, int w, int h, float pos,
                           float startAngle, float endAngle, juce::Slider&) override;
    void drawToggleButton (juce::Graphics&, juce::ToggleButton&, bool highlighted, bool down) override;
};

// 左右のどこにダブルが置かれているかを見せる(真ん中=原音、左右の点=ダブル、揺れに合わせて動く)
class FieldView : public juce::Component
{
public:
    void update (const wingvox::DoublerParams& p, const std::array<float, wingvox::kMaxVoices>& mods, float levelDb);
    void paint (juce::Graphics&) override;
private:
    wingvox::DoublerParams params;
    std::array<float, wingvox::kMaxVoices> mod {};
    float level = 0.0f;
};

// L/R の相関メーター(+1 = モノ、0 = 広い、マイナス = モノで打ち消しが出る)
class CorrelationMeter : public juce::Component
{
public:
    void update (float corr);
    void paint (juce::Graphics&) override;
private:
    float value = 1.0f, shown = 1.0f;
};

class WingVoxEditor : public juce::AudioProcessorEditor, private juce::Timer
{
public:
    explicit WingVoxEditor (WingVoxProcessor&);
    ~WingVoxEditor() override;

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

    WingVoxProcessor& processor;
    WingLookAndFeel lnf;

    Knob width, output;
    Knob shift, lowCut, spread;
    juce::Label voicesLabel;
    juce::ComboBox voicesBox;
    juce::ToggleButton monoButton { "MONO CHECK" };
    juce::ComboBox presetBox;
    FieldView field;
    CorrelationMeter corrMeter;

    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> monoAtt;
    std::unique_ptr<juce::AudioProcessorValueTreeState::ComboBoxAttachment> voicesAtt;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (WingVoxEditor)
};
