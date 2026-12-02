#include "PluginEditor.h"

namespace Colours
{
    const juce::Colour bg     { 0xff15181d };
    const juce::Colour panel  { 0xff20252c };
    const juce::Colour accent { 0xff7fd6c2 }; // ミント(シルクっぽい柔らかさ)
    const juce::Colour warn   { 0xffff8a7a };
    const juce::Colour text   { 0xffe8edf2 };
}

SilkLookAndFeel::SilkLookAndFeel()
{
    setColour (juce::Slider::textBoxTextColourId, Colours::text);
    setColour (juce::Slider::textBoxOutlineColourId, juce::Colours::transparentBlack);
    setColour (juce::Label::textColourId, Colours::text);
    setColour (juce::ToggleButton::textColourId, Colours::text);
    setColour (juce::ToggleButton::tickColourId, Colours::accent);
    setColour (juce::ComboBox::backgroundColourId, Colours::panel);
    setColour (juce::ComboBox::textColourId, Colours::text);
    setColour (juce::ComboBox::outlineColourId, Colours::accent.withAlpha (0.4f));
    setColour (juce::PopupMenu::backgroundColourId, Colours::panel);
    setColour (juce::PopupMenu::textColourId, Colours::text);
}

void SilkLookAndFeel::drawRotarySlider (juce::Graphics& g, int x, int y, int w, int h, float pos,
                                        float startAngle, float endAngle, juce::Slider& s)
{
    auto bounds = juce::Rectangle<float> ((float) x, (float) y, (float) w, (float) h).reduced (6.0f);
    const float radius = juce::jmin (bounds.getWidth(), bounds.getHeight()) * 0.5f;
    const auto centre = bounds.getCentre();
    const float angle = startAngle + pos * (endAngle - startAngle);
    const auto col = s.isEnabled() ? Colours::accent : Colours::text.withAlpha (0.25f);

    juce::Path track, value;
    track.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, startAngle, endAngle, true);
    value.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, startAngle, angle, true);
    g.setColour (Colours::panel.brighter (0.3f));
    g.strokePath (track, juce::PathStrokeType (4.0f, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));
    g.setColour (col);
    g.strokePath (value, juce::PathStrokeType (4.0f, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));

    g.setColour (Colours::panel.brighter (0.1f));
    g.fillEllipse (juce::Rectangle<float> (radius * 1.4f, radius * 1.4f).withCentre (centre));
    juce::Path pointer;
    pointer.addRoundedRectangle (-1.5f, -radius * 0.7f, 3.0f, radius * 0.35f, 1.5f);
    g.setColour (Colours::text);
    g.fillPath (pointer, juce::AffineTransform::rotation (angle).translated (centre));
}

void GrMeter::paint (juce::Graphics& g)
{
    auto b = getLocalBounds().toFloat();
    auto bar = b.withTrimmedBottom (18.0f);
    g.setColour (Colours::bg);
    g.fillRoundedRectangle (bar, 4.0f);

    const float frac = juce::jlimit (0.0f, 1.0f, value / 24.0f);
    auto fill = bar.reduced (3.0f).removeFromTop (bar.reduced (3.0f).getHeight() * frac);
    g.setColour (value > 12.0f ? Colours::warn : Colours::accent);
    g.fillRoundedRectangle (fill, 3.0f);

    g.setColour (Colours::text.withAlpha (0.7f));
    g.setFont (juce::FontOptions (11.0f));
    g.drawText (value < 0.05f ? juce::String ("0.0") : "-" + juce::String (value, 1), b.removeFromBottom (16.0f), juce::Justification::centred);
}

SilkEssEditor::SilkEssEditor (SilkEssProcessor& p)
    : AudioProcessorEditor (p), processor (p)
{
    setLookAndFeel (&lnf);

    addKnob (freq,      ParamIDs::freq,      "FREQ");
    addKnob (threshold, ParamIDs::threshold, "THRESHOLD");
    addKnob (range,     ParamIDs::range,     "RANGE");
    addKnob (output,    ParamIDs::output,    "OUTPUT");

    modeBox.addItemList ({ "Wide", "Split" }, 1);
    detectBox.addItemList ({ "Manual", "Auto" }, 1);
    for (int i = 0; i < processor.getNumPrograms(); ++i)
        presetBox.addItem (processor.getProgramName (i), i + 1);
    presetBox.setTextWhenNothingSelected ("Preset...");
    presetBox.onChange = [this]
    {
        if (presetBox.getSelectedItemIndex() >= 0)
            processor.setCurrentProgram (presetBox.getSelectedItemIndex());
    };

    for (auto* c : { (juce::Component*) &modeBox, (juce::Component*) &detectBox, (juce::Component*) &presetBox,
                     (juce::Component*) &listenButton, (juce::Component*) &meter })
        addAndMakeVisible (c);

    modeAtt   = std::make_unique<juce::AudioProcessorValueTreeState::ComboBoxAttachment> (processor.apvts, ParamIDs::mode, modeBox);
    detectAtt = std::make_unique<juce::AudioProcessorValueTreeState::ComboBoxAttachment> (processor.apvts, ParamIDs::detect, detectBox);
    listenAtt = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment> (processor.apvts, ParamIDs::listen, listenButton);

    modeBox.setTooltip ("Wide: 全体を下げる / Split: 高域だけ下げる(こもりにくい)");
    detectBox.setTooltip ("Manual: しきい値で判定 / Auto: 声全体との比で判定(音量が変わっても安定)");
    listenButton.setTooltip ("削っている帯域だけを聴いて FREQ を合わせる");

   #if ! SILK_PRO
    modeBox.setEnabled (false);   modeBox.setTooltip ("Split は Pro 版で使えます");
    detectBox.setEnabled (false); detectBox.setTooltip ("Auto 検出は Pro 版で使えます");
   #endif

    setSize (560, 300);
    startTimerHz (30);
}

SilkEssEditor::~SilkEssEditor()
{
    stopTimer();
    setLookAndFeel (nullptr);
}

void SilkEssEditor::timerCallback()
{
    // 表示はピークホールド気味に(上がるのは即、下がるのはゆっくり)
    const float v = processor.getGainReductionDb();
    meterSmoothed = v > meterSmoothed ? v : meterSmoothed * 0.85f + v * 0.15f;
    meter.setValue (meterSmoothed);
}

void SilkEssEditor::addKnob (Knob& k, const char* paramId, const juce::String& name)
{
    k.slider.setSliderStyle (juce::Slider::RotaryHorizontalVerticalDrag);
    k.slider.setTextBoxStyle (juce::Slider::TextBoxBelow, false, 80, 18);
    k.label.setText (name, juce::dontSendNotification);
    k.label.setJustificationType (juce::Justification::centred);
    k.label.setFont (juce::FontOptions (12.0f, juce::Font::bold));
    addAndMakeVisible (k.slider);
    addAndMakeVisible (k.label);
    k.attachment = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment> (processor.apvts, paramId, k.slider);
}

void SilkEssEditor::paint (juce::Graphics& g)
{
    g.fillAll (Colours::bg);
    g.setColour (Colours::accent);
    g.setFont (juce::FontOptions (22.0f, juce::Font::bold));
    g.drawText (JucePlugin_Name, 20, 10, 260, 30, juce::Justification::centredLeft);
    g.setColour (Colours::text.withAlpha (0.5f));
    g.setFont (juce::FontOptions (12.0f));
    g.drawText ("vocal de-esser", 20, 34, 260, 16, juce::Justification::centredLeft);

    g.setColour (Colours::panel);
    g.fillRoundedRectangle (getLocalBounds().toFloat().reduced (12.0f).withTrimmedTop (48.0f), 8.0f);

    g.setColour (Colours::text.withAlpha (0.6f));
    g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
    g.drawText ("GR", getWidth() - 70, 66, 40, 14, juce::Justification::centred);
}

void SilkEssEditor::resized()
{
    auto header = juce::Rectangle<int> (getWidth() - 270, 16, 250, 24);
    presetBox.setBounds (header);

    auto area = getLocalBounds().reduced (24).withTrimmedTop (50);
    meter.setBounds (area.removeFromRight (40).withTrimmedTop (34));
    area.removeFromRight (10);

    auto controls = area.removeFromBottom (32);
    modeBox.setBounds (controls.removeFromLeft (110).reduced (0, 3));
    controls.removeFromLeft (10);
    detectBox.setBounds (controls.removeFromLeft (110).reduced (0, 3));
    controls.removeFromLeft (16);
    listenButton.setBounds (controls.removeFromLeft (150));

    const int w = area.getWidth() / 4;
    for (auto* k : { &freq, &threshold, &range, &output })
    {
        auto cell = area.removeFromLeft (w);
        k->label.setBounds (cell.removeFromTop (16));
        k->slider.setBounds (cell);
    }
}
