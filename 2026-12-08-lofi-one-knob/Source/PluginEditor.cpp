#include "PluginEditor.h"

namespace Colours
{
    const juce::Colour bg     { 0xff1b1714 };
    const juce::Colour panel  { 0xff2a2420 };
    const juce::Colour accent { 0xffe9b872 }; // 色あせたアンバー
    const juce::Colour sub    { 0xff9fb8a0 }; // くすんだグリーン
    const juce::Colour text   { 0xfff1e7da };
}

HazeLookAndFeel::HazeLookAndFeel()
{
    setColour (juce::Slider::textBoxTextColourId, Colours::text);
    setColour (juce::Slider::textBoxOutlineColourId, juce::Colours::transparentBlack);
    setColour (juce::Label::textColourId, Colours::text);
    setColour (juce::ComboBox::backgroundColourId, Colours::panel.brighter (0.08f));
    setColour (juce::ComboBox::textColourId, Colours::text);
    setColour (juce::ComboBox::outlineColourId, Colours::accent.withAlpha (0.35f));
    setColour (juce::ComboBox::arrowColourId, Colours::accent);
    setColour (juce::PopupMenu::backgroundColourId, Colours::panel);
    setColour (juce::PopupMenu::textColourId, Colours::text);
    setColour (juce::PopupMenu::highlightedBackgroundColourId, Colours::accent.withAlpha (0.3f));
}

void HazeLookAndFeel::drawRotarySlider (juce::Graphics& g, int x, int y, int w, int h, float pos,
                                        float startAngle, float endAngle, juce::Slider& s)
{
    auto bounds = juce::Rectangle<float> ((float) x, (float) y, (float) w, (float) h).reduced (6.0f);
    const float radius = juce::jmin (bounds.getWidth(), bounds.getHeight()) * 0.5f;
    const auto centre = bounds.getCentre();
    const float angle = startAngle + pos * (endAngle - startAngle);
    const bool big = radius > 50.0f;
    const auto base = s.getProperties().contains ("sub") ? Colours::sub : Colours::accent;
    const auto col = s.isEnabled() ? base : Colours::text.withAlpha (0.22f);
    const float stroke = big ? 7.0f : 4.0f;

    juce::Path track, value;
    track.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, startAngle, endAngle, true);
    value.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, startAngle, angle, true);
    g.setColour (Colours::bg.brighter (0.12f));
    g.strokePath (track, juce::PathStrokeType (stroke, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));
    g.setColour (col);
    g.strokePath (value, juce::PathStrokeType (stroke, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));

    const auto cap = juce::Rectangle<float> (radius * 1.45f, radius * 1.45f).withCentre (centre);
    g.setGradientFill (juce::ColourGradient (Colours::panel.brighter (0.25f), cap.getTopLeft(),
                                             Colours::panel.darker (0.2f), cap.getBottomRight(), false));
    g.fillEllipse (cap);
    juce::Path pointer;
    pointer.addRoundedRectangle (-1.75f, -radius * 0.7f, 3.5f, radius * 0.32f, 1.75f);
    g.setColour (s.isEnabled() ? Colours::text : Colours::text.withAlpha (0.3f));
    g.fillPath (pointer, juce::AffineTransform::rotation (angle).translated (centre));
}

void VinylView::update (float newAmount, float newLevel)
{
    amount = newAmount;
    level = level * 0.8f + newLevel * 0.2f;
    angle += 0.06f * (1.0f - 0.6f * amount); // かけるほど回転がもたつく
    repaint();
}

void VinylView::paint (juce::Graphics& g)
{
    const auto b = getLocalBounds().toFloat().reduced (4.0f);
    const float r = juce::jmin (b.getWidth(), b.getHeight()) * 0.5f;
    const auto c = b.getCentre();

    g.setColour (juce::Colour (0xff121010));
    g.fillEllipse (juce::Rectangle<float> (r * 2, r * 2).withCentre (c));
    g.setColour (Colours::text.withAlpha (0.06f));
    for (float rr = r * 0.42f; rr < r * 0.97f; rr += 3.0f)
        g.drawEllipse (juce::Rectangle<float> (rr * 2, rr * 2).withCentre (c), 0.8f);

    // ラベル(回転)
    const float lr = r * 0.34f;
    g.setColour (Colours::accent.withAlpha (0.85f));
    g.fillEllipse (juce::Rectangle<float> (lr * 2, lr * 2).withCentre (c));
    juce::Path mark; mark.addRectangle (-1.5f, -lr * 0.9f, 3.0f, lr * 0.5f);
    g.setColour (Colours::bg);
    g.fillPath (mark, juce::AffineTransform::rotation (angle).translated (c));
    g.fillEllipse (juce::Rectangle<float> (5.0f, 5.0f).withCentre (c));

    // ほこり(Amount に応じて増える。位置は固定の疑似乱数)
    juce::Random rnd (1234);
    const int specks = (int) (8 + 70 * amount);
    for (int i = 0; i < specks; ++i)
    {
        const float a = rnd.nextFloat() * juce::MathConstants<float>::twoPi + angle * 0.5f;
        const float d = r * (0.4f + 0.55f * rnd.nextFloat());
        const float s = 1.0f + 1.5f * rnd.nextFloat();
        g.setColour (Colours::text.withAlpha (0.15f + 0.5f * rnd.nextFloat() * (0.3f + level)));
        g.fillEllipse (c.x + d * std::cos (a) - s * 0.5f, c.y + d * std::sin (a) - s * 0.5f, s, s);
    }
}

HazeFiEditor::HazeFiEditor (HazeFiProcessor& p)
    : AudioProcessorEditor (p), processor (p)
{
    setLookAndFeel (&lnf);

    addKnob (amount, ParamIDs::amount, "AMOUNT", true);
    addKnob (mix,    ParamIDs::mix,    "MIX");
    addKnob (output, ParamIDs::output, "OUTPUT");
    addKnob (bits,   ParamIDs::bits,   "BITS");
    addKnob (rate,   ParamIDs::rate,   "RATE");
    addKnob (noise,  ParamIDs::noise,  "NOISE");
    addKnob (tone,   ParamIDs::tone,   "TONE");
    addKnob (wobble, ParamIDs::wobble, "WOBBLE");
    for (auto* k : { &bits, &rate, &noise, &tone, &wobble })
        k->slider.getProperties().set ("sub", true);

    noiseTypeBox.addItemList ({ "Vinyl", "Tape", "Hum" }, 1);
    for (int i = 0; i < processor.getNumPrograms(); ++i)
        presetBox.addItem (processor.getProgramName (i), i + 1);
    presetBox.setTextWhenNothingSelected ("Preset...");
    presetBox.onChange = [this]
    {
        if (presetBox.getSelectedItemIndex() >= 0)
            processor.setCurrentProgram (presetBox.getSelectedItemIndex());
    };
    addAndMakeVisible (noiseTypeBox);
    addAndMakeVisible (presetBox);
    addAndMakeVisible (vinyl);
    noiseTypeAtt = std::make_unique<juce::AudioProcessorValueTreeState::ComboBoxAttachment> (processor.apvts, ParamIDs::noiseType, noiseTypeBox);

    amount.slider.setTooltip ("これ1つで全部かかります");
    bits.slider.setTooltip ("ビット数を落とす(ザラつき)");
    rate.slider.setTooltip ("サンプルレートを落とす(古いサンプラー感)");
    noise.slider.setTooltip ("レコード/テープ/ハムのノイズ");
    tone.slider.setTooltip ("高域を落として丸く・こもらせる");
    wobble.slider.setTooltip ("テープの揺れ(ワウ/フラッター)");

   #if ! HAZE_PRO
    for (auto* k : { &bits, &rate, &noise, &tone, &wobble })
    {
        k->slider.setEnabled (false);
        k->slider.setTooltip ("個別調整は Pro 版で使えます");
    }
    noiseTypeBox.setEnabled (false);
    noiseTypeBox.setTooltip ("ノイズの種類切替は Pro 版で使えます");
   #endif

    setSize (640, 380);
    startTimerHz (30);
}

HazeFiEditor::~HazeFiEditor()
{
    stopTimer();
    setLookAndFeel (nullptr);
}

void HazeFiEditor::timerCallback()
{
    vinyl.update (processor.apvts.getRawParameterValue (ParamIDs::amount)->load(), processor.getOutputLevel());
}

void HazeFiEditor::addKnob (Knob& k, const char* paramId, const juce::String& name, bool big)
{
    k.slider.setSliderStyle (juce::Slider::RotaryHorizontalVerticalDrag);
    k.slider.setTextBoxStyle (juce::Slider::TextBoxBelow, false, 80, 18);
    k.slider.setColour (juce::Slider::textBoxOutlineColourId, juce::Colours::transparentBlack);
    k.label.setText (name, juce::dontSendNotification);
    k.label.setJustificationType (juce::Justification::centred);
    k.label.setFont (juce::FontOptions (big ? 15.0f : 12.0f, juce::Font::bold));
    addAndMakeVisible (k.slider);
    addAndMakeVisible (k.label);
    k.attachment = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment> (processor.apvts, paramId, k.slider);
}

void HazeFiEditor::paint (juce::Graphics& g)
{
    g.fillAll (Colours::bg);
    g.setColour (Colours::accent);
    g.setFont (juce::FontOptions (24.0f, juce::Font::bold));
    g.drawText (JucePlugin_Name, 20, 10, 260, 30, juce::Justification::centredLeft);
    g.setColour (Colours::text.withAlpha (0.5f));
    g.setFont (juce::FontOptions (12.0f));
    g.drawText ("one-knob lo-fi", 20, 36, 260, 16, juce::Justification::centredLeft);

    auto body = getLocalBounds().toFloat().reduced (12.0f).withTrimmedTop (50.0f);
    g.setColour (Colours::panel);
    g.fillRoundedRectangle (body, 8.0f);

    // 下段(個別調整)の見出し
    g.setColour (Colours::text.withAlpha (0.55f));
    g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
   #if HAZE_PRO
    g.drawText ("SECTION DEPTH", 28, 244, 200, 14, juce::Justification::centredLeft);
   #else
    g.drawText ("SECTION DEPTH  -  PRO", 28, 244, 200, 14, juce::Justification::centredLeft);
   #endif
    g.setColour (Colours::text.withAlpha (0.08f));
    g.drawHorizontalLine (238, 28.0f, (float) getWidth() - 28.0f);
}

void HazeFiEditor::resized()
{
    presetBox.setBounds (getWidth() - 220, 18, 200, 24);

    auto area = getLocalBounds().reduced (24).withTrimmedTop (52);

    // 上段: レコード表示 / 大ノブ / Mix・Output
    auto top = area.removeFromTop (160);
    vinyl.setBounds (top.removeFromLeft (160).reduced (4));
    top.removeFromLeft (16);
    auto big = top.removeFromLeft (180);
    amount.label.setBounds (big.removeFromTop (18));
    amount.slider.setBounds (big);
    top.removeFromLeft (16);
    const int sw = top.getWidth() / 2;
    for (auto* k : { &mix, &output })
    {
        auto cell = top.removeFromLeft (sw).withTrimmedTop (34).withTrimmedBottom (10);
        k->label.setBounds (cell.removeFromTop (16));
        k->slider.setBounds (cell);
    }

    // 下段: 個別の深さ(Pro)+ ノイズの種類
    area.removeFromTop (28);
    auto bottom = area;
    auto typeCol = bottom.removeFromRight (100);
    noiseTypeBox.setBounds (typeCol.withSizeKeepingCentre (96, 24).translated (0, 4));
    const int w = bottom.getWidth() / 5;
    for (auto* k : { &bits, &rate, &noise, &tone, &wobble })
    {
        auto cell = bottom.removeFromLeft (w);
        k->label.setBounds (cell.removeFromTop (14));
        k->slider.setBounds (cell);
    }
}
