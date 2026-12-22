#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "PluginProcessor.h"

class PumpLookAndFeel : public juce::LookAndFeel_V4
{
public:
    PumpLookAndFeel();
    void drawRotarySlider (juce::Graphics&, int x, int y, int w, int h, float pos,
                           float startAngle, float endAngle, juce::Slider&) override;
    void drawButtonBackground (juce::Graphics&, juce::Button&, const juce::Colour&, bool over, bool down) override;
};

// 1周期ぶんの音量カーブ + 今の位置。Pro 版はドラッグで形を描ける(Custom になる)
class CurveView : public juce::Component, public juce::SettableTooltipClient
{
public:
    std::function<void (float release, float tension)> onDraw; // Pro のみ
    std::function<void()> onDrawStart, onDrawEnd;

    void update (const noripump::PumpParams& p, double phase, float gain, double tempo, bool playing);
    void paint (juce::Graphics&) override;
    void mouseDown (const juce::MouseEvent&) override;
    void mouseDrag (const juce::MouseEvent&) override;
    void mouseUp (const juce::MouseEvent&) override;

private:
    juce::Rectangle<float> plotArea() const;
    noripump::PumpParams params;
    double phase = 0.0, tempo = 120.0;
    float gain = 1.0f;
    bool playing = false;
};

class NoriPumpEditor : public juce::AudioProcessorEditor, private juce::Timer
{
public:
    explicit NoriPumpEditor (NoriPumpProcessor&);
    ~NoriPumpEditor() override;

    void paint (juce::Graphics&) override;
    void resized() override;

private:
    void timerCallback() override;
    void setParam (const char* id, float value);

    struct Knob
    {
        juce::Slider slider;
        juce::Label label;
        std::unique_ptr<juce::AudioProcessorValueTreeState::SliderAttachment> attachment;
    };
    void addKnob (Knob& k, const char* paramId, const juce::String& name, bool big = false);

    NoriPumpProcessor& processor;
    PumpLookAndFeel lnf;

    Knob pump, output;
    Knob hold, release, tension, xover;
    juce::TextButton curveButtons[4];
    std::unique_ptr<juce::ParameterAttachment> curveAtt;
    juce::Label rateLabel;
    juce::ComboBox rateBox;
    juce::ToggleButton lowOnly { "LOW ONLY" };
    juce::ComboBox presetBox;
    CurveView curve;
    juce::Label info;
    juce::TooltipWindow tooltips { this, 500 };

    std::unique_ptr<juce::AudioProcessorValueTreeState::ComboBoxAttachment> rateAtt;
    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> lowAtt;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (NoriPumpEditor)
};
