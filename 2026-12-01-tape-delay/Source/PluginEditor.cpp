#include "PluginEditor.h"

namespace Colours
{
    const juce::Colour bg     { 0xff1d1a17 }; // ダークブラウン(テープ機材っぽく)
    const juce::Colour panel  { 0xff2a2622 };
    const juce::Colour accent { 0xffe8a33d }; // アンバー
    const juce::Colour text   { 0xffefe6d8 };
}

DriftLookAndFeel::DriftLookAndFeel()
{
    setColour (juce::Slider::textBoxTextColourId, Colours::text);
    setColour (juce::Slider::textBoxOutlineColourId, juce::Colours::transparentBlack);
    setColour (juce::Label::textColourId, Colours::text);
    setColour (juce::ToggleButton::textColourId, Colours::text);
    setColour (juce::ToggleButton::tickColourId, Colours::accent);
    setColour (juce::ComboBox::backgroundColourId, Colours::panel);
    setColour (juce::ComboBox::textColourId, Colours::text);
    setColour (juce::ComboBox::outlineColourId, Colours::accent.withAlpha (0.4f));
}

void DriftLookAndFeel::drawRotarySlider (juce::Graphics& g, int x, int y, int w, int h, float pos,
                                         float startAngle, float endAngle, juce::Slider&)
{
    auto bounds = juce::Rectangle<float> ((float) x, (float) y, (float) w, (float) h).reduced (6.0f);
    const float radius = juce::jmin (bounds.getWidth(), bounds.getHeight()) * 0.5f;
    const auto centre = bounds.getCentre();
    const float angle = startAngle + pos * (endAngle - startAngle);

    juce::Path track, value;
    track.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, startAngle, endAngle, true);
    value.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, startAngle, angle, true);
    g.setColour (Colours::panel.brighter (0.3f));
    g.strokePath (track, juce::PathStrokeType (4.0f, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));
    g.setColour (Colours::accent);
    g.strokePath (value, juce::PathStrokeType (4.0f, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));

    g.setColour (Colours::panel.brighter (0.1f));
    g.fillEllipse (juce::Rectangle<float> (radius * 1.4f, radius * 1.4f).withCentre (centre));
    juce::Path pointer;
    pointer.addRoundedRectangle (-1.5f, -radius * 0.7f, 3.0f, radius * 0.35f, 1.5f);
    g.setColour (Colours::text);
    g.fillPath (pointer, juce::AffineTransform::rotation (angle).translated (centre));
}

DriftDelayEditor::DriftDelayEditor (DriftDelayProcessor& p)
    : AudioProcessorEditor (p), processor (p)
{
    setLookAndFeel (&lnf);

    addKnob (time,     ParamIDs::time,     "TIME");
    addKnob (feedback, ParamIDs::feedback, "FEEDBACK");
    addKnob (mix,      ParamIDs::mix,      "MIX");
    addKnob (wow,      ParamIDs::wow,      "WOW");
    addKnob (flutter,  ParamIDs::flutter,  "FLUTTER");
    addKnob (drive,    ParamIDs::drive,    "DRIVE");
    addKnob (tone,     ParamIDs::tone,     "TONE");
    addKnob (lowCut,   ParamIDs::lowCut,   "LOW CUT");
    addKnob (width,    ParamIDs::width,    "WIDTH");

    divisionBox.addItemList (DriftDelayProcessor::divisionNames(), 1);
    addAndMakeVisible (syncButton);
    addAndMakeVisible (pingPongButton);
    addAndMakeVisible (divisionBox);
    syncAtt = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment> (processor.apvts, ParamIDs::sync, syncButton);
    pingAtt = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment> (processor.apvts, ParamIDs::pingPong, pingPongButton);
    divAtt  = std::make_unique<juce::AudioProcessorValueTreeState::ComboBoxAttachment> (processor.apvts, ParamIDs::division, divisionBox);

   #if ! DRIFT_PRO
    // 無料版: テンポ同期とステレオ幅はPro版のみ
    syncButton.setEnabled (false);   syncButton.setTooltip ("Pro版で使えます");
    divisionBox.setEnabled (false);  divisionBox.setTooltip ("Pro版で使えます");
    width.slider.setEnabled (false); width.slider.setTooltip ("Pro版で使えます");
   #endif

    setSize (620, 340);
}

DriftDelayEditor::~DriftDelayEditor()
{
    setLookAndFeel (nullptr);
}

void DriftDelayEditor::addKnob (Knob& k, const char* paramId, const juce::String& name)
{
    k.slider.setSliderStyle (juce::Slider::RotaryHorizontalVerticalDrag);
    k.slider.setTextBoxStyle (juce::Slider::TextBoxBelow, false, 70, 18);
    k.label.setText (name, juce::dontSendNotification);
    k.label.setJustificationType (juce::Justification::centred);
    k.label.setFont (juce::FontOptions (12.0f, juce::Font::bold));
    addAndMakeVisible (k.slider);
    addAndMakeVisible (k.label);
    k.attachment = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment> (processor.apvts, paramId, k.slider);
}

void DriftDelayEditor::paint (juce::Graphics& g)
{
    g.fillAll (Colours::bg);
    g.setColour (Colours::accent);
    g.setFont (juce::FontOptions (22.0f, juce::Font::bold));
    g.drawText (JucePlugin_Name, 20, 10, 300, 30, juce::Justification::centredLeft);
    g.setColour (Colours::text.withAlpha (0.5f));
    g.setFont (juce::FontOptions (12.0f));
    g.drawText ("tape / ping-pong delay", 20, 34, 300, 16, juce::Justification::centredLeft);

    g.setColour (Colours::panel);
    g.fillRoundedRectangle (getLocalBounds().toFloat().reduced (12.0f).withTrimmedTop (48.0f), 8.0f);
}

void DriftDelayEditor::resized()
{
    auto area = getLocalBounds().reduced (20).withTrimmedTop (50);

    auto header = juce::Rectangle<int> (getWidth() - 340, 14, 320, 26);
    pingPongButton.setBounds (header.removeFromLeft (110));
    syncButton.setBounds (header.removeFromLeft (80));
    divisionBox.setBounds (header.removeFromLeft (90));

    auto row1 = area.removeFromTop (area.getHeight() / 2);
    auto row2 = area;

    auto place = [] (juce::Rectangle<int>& row, Knob& k, int w)
    {
        auto cell = row.removeFromLeft (w);
        k.label.setBounds (cell.removeFromTop (16));
        k.slider.setBounds (cell);
    };

    const int w1 = row1.getWidth() / 5;
    place (row1, time, w1); place (row1, feedback, w1); place (row1, mix, w1);
    place (row1, tone, w1); place (row1, lowCut, w1);

    const int w2 = row2.getWidth() / 5;
    place (row2, wow, w2); place (row2, flutter, w2); place (row2, drive, w2); place (row2, width, w2);
}
