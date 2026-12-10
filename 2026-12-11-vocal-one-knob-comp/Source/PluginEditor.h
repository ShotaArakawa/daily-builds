#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "PluginProcessor.h"

class MaeLookAndFeel : public juce::LookAndFeel_V4
{
public:
    MaeLookAndFeel();
    void drawRotarySlider (juce::Graphics&, int x, int y, int w, int h, float pos,
                           float startAngle, float endAngle, juce::Slider&) override;
    void drawToggleButton (juce::Graphics&, juce::ToggleButton&, bool highlighted, bool down) override;
};

// 入力レベル → 出力レベルのカーブ表示(Push に合わせて形が変わる)
class CurveView : public juce::Component
{
public:
    void update (float push, float levelDb);
    void paint (juce::Graphics&) override;
private:
    float push = 0.5f, levelDb = -100.0f;
};

// ゲインリダクションのメーター(Pro 版のみ動く)
class GrMeter : public juce::Component
{
public:
    void update (float grDb, float makeupDb);
    void paint (juce::Graphics&) override;
private:
    float gr = 0.0f, makeup = 0.0f, peakHold = 0.0f;
};

class MaeVoxEditor : public juce::AudioProcessorEditor, private juce::Timer
{
public:
    explicit MaeVoxEditor (MaeVoxProcessor&);
    ~MaeVoxEditor() override;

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

    MaeVoxProcessor& processor;
    MaeLookAndFeel lnf;

    Knob push, mix, output;
    Knob attack, release, ceiling;
    juce::ToggleButton limiterButton { "LIMITER" };
    juce::ComboBox presetBox;
    CurveView curve;
    GrMeter meter;

    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> limiterAtt;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (MaeVoxEditor)
};
