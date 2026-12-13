#pragma once

#include <juce_audio_processors/juce_audio_processors.h>
#include "PluginProcessor.h"

class NaviLookAndFeel : public juce::LookAndFeel_V4
{
public:
    NaviLookAndFeel();
    void drawButtonBackground (juce::Graphics&, juce::Button&, const juce::Colour&, bool highlighted, bool down) override;
    void drawToggleButton (juce::Graphics&, juce::ToggleButton&, bool highlighted, bool down) override;
    juce::Font getTextButtonFont (juce::TextButton&, int) override { return juce::FontOptions (12.5f, juce::Font::bold); }
    juce::Font getComboBoxFont (juce::ComboBox&) override { return juce::FontOptions (13.0f); }
};

// 目標値まわりを横バーで表示(ショートターム / インテグレーテッドの位置)
class TargetBar : public juce::Component
{
public:
    void update (float shortTerm, float integrated, float targetLufs);
    void paint (juce::Graphics&) override;
private:
    float st = loudnavi::kNegInf, in = loudnavi::kNegInf, target = -14.0f;
};

// ショートタームの履歴グラフ(Pro 版のみ)
class HistoryGraph : public juce::Component
{
public:
    static constexpr int visiblePoints = 1200; // 100ms x 1200 = 2分
    void pull (const LoudNaviProcessor&);
    void setTarget (float t) { target = t; }
    void paint (juce::Graphics&) override;
private:
    std::vector<float> points;
    uint64_t readPos = 0;
    float target = -14.0f;
};

class LoudNaviEditor : public juce::AudioProcessorEditor, private juce::Timer
{
public:
    explicit LoudNaviEditor (LoudNaviProcessor&);
    ~LoudNaviEditor() override;

    void paint (juce::Graphics&) override;
    void resized() override;

private:
    void timerCallback() override;
    void drawReadout (juce::Graphics&, juce::Rectangle<int> r, const juce::String& label, float value,
                      const juce::String& unit, juce::Colour colour, bool enabled = true);

    LoudNaviProcessor& processor;
    NaviLookAndFeel lnf;

    juce::ComboBox targetBox;
    juce::TextButton resetButton { "RESET" }, refButton { "SET REF" }, refClearButton { "CLEAR" };
    juce::ToggleButton autoResetButton { "AUTO RESET" };
    std::unique_ptr<juce::AudioProcessorValueTreeState::ComboBoxAttachment> targetAtt;
    std::unique_ptr<juce::AudioProcessorValueTreeState::ButtonAttachment> autoResetAtt;

    TargetBar bar;
    HistoryGraph graph;
    LoudNaviProcessor::Snapshot snap {};
    float intHold = loudnavi::kNegInf;

    juce::Rectangle<int> bigArea, readoutArea, refArea;

    JUCE_DECLARE_NON_COPYABLE_WITH_LEAK_DETECTOR (LoudNaviEditor)
};
