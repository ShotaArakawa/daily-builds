#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "PluginProcessor.h"

class HaloLookAndFeel : public juce::LookAndFeel_V4
{
public:
    HaloLookAndFeel();
    void drawRotarySlider (juce::Graphics&, int x, int y, int w, int h, float pos,
                           float startAngle, float endAngle, juce::Slider&) override;
};

// 残響の形を見せる(プリディレイの隙間 → 減衰カーブ。ダッキング中は持ち上がりが抑えられる)
class DecayView : public juce::Component
{
public:
    void update (const halovox::ReverbParams& p, float duckDb, float inDb, float wetDb);
    void paint (juce::Graphics&) override;
private:
    halovox::ReverbParams params;
    float duck = 0.0f, in = 0.0f, wet = 0.0f;
};

// ダッキング量のメーター(0 〜 -12dB)
class DuckMeter : public juce::Component
{
public:
    void update (float db);
    void paint (juce::Graphics&) override;
private:
    float shown = 0.0f;
};

class HaloVoxEditor : public juce::AudioProcessorEditor, private juce::Timer
{
public:
    explicit HaloVoxEditor (HaloVoxProcessor&);
    ~HaloVoxEditor() override;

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

    HaloVoxProcessor& processor;
    HaloLookAndFeel lnf;

    Knob space, output;
    Knob preDelay, duck, width;
    juce::Label modeLabel;
    juce::ComboBox modeBox;
    juce::ComboBox presetBox;
    DecayView decay;
    DuckMeter duckMeter;
    juce::Label info;

    std::unique_ptr<juce::AudioProcessorValueTreeState::ComboBoxAttachment> modeAtt;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (HaloVoxEditor)
};
