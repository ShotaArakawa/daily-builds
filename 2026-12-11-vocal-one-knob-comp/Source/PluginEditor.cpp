#include "PluginEditor.h"

namespace Colours
{
    const juce::Colour bg     { 0xff17141a };
    const juce::Colour panel  { 0xff241f27 };
    const juce::Colour accent { 0xffff7a93 }; // ローズ
    const juce::Colour sub    { 0xffffc6a8 }; // ピーチ
    const juce::Colour text   { 0xfff4ebf0 };
}

MaeLookAndFeel::MaeLookAndFeel()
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

void MaeLookAndFeel::drawRotarySlider (juce::Graphics& g, int x, int y, int w, int h, float pos,
                                       float startAngle, float endAngle, juce::Slider& s)
{
    auto bounds = juce::Rectangle<float> ((float) x, (float) y, (float) w, (float) h).reduced (6.0f);
    const float radius = juce::jmin (bounds.getWidth(), bounds.getHeight()) * 0.5f;
    const auto centre = bounds.getCentre();
    const float angle = startAngle + pos * (endAngle - startAngle);
    const bool big = radius > 50.0f;
    const auto base = s.getProperties().contains ("sub") ? Colours::sub : Colours::accent;
    const auto col = s.isEnabled() ? base : Colours::text.withAlpha (0.22f);
    const float stroke = big ? 8.0f : 4.0f;

    juce::Path track, value;
    track.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, startAngle, endAngle, true);
    value.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, startAngle, angle, true);
    g.setColour (Colours::bg.brighter (0.12f));
    g.strokePath (track, juce::PathStrokeType (stroke, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));
    if (big && s.isEnabled())
    {
        g.setColour (col.withAlpha (0.18f));
        g.strokePath (value, juce::PathStrokeType (stroke * 2.4f, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));
    }
    g.setColour (col);
    g.strokePath (value, juce::PathStrokeType (stroke, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));

    const auto cap = juce::Rectangle<float> (radius * 1.45f, radius * 1.45f).withCentre (centre);
    g.setGradientFill (juce::ColourGradient (Colours::panel.brighter (0.3f), cap.getTopLeft(),
                                             Colours::panel.darker (0.25f), cap.getBottomRight(), false));
    g.fillEllipse (cap);
    juce::Path pointer;
    pointer.addRoundedRectangle (-1.75f, -radius * 0.7f, 3.5f, radius * 0.32f, 1.75f);
    g.setColour (s.isEnabled() ? Colours::text : Colours::text.withAlpha (0.3f));
    g.fillPath (pointer, juce::AffineTransform::rotation (angle).translated (centre));
}

void MaeLookAndFeel::drawToggleButton (juce::Graphics& g, juce::ToggleButton& b, bool highlighted, bool)
{
    auto r = b.getLocalBounds().toFloat().reduced (2.0f);
    const bool on = b.getToggleState();
    const auto col = b.isEnabled() ? Colours::sub : Colours::text.withAlpha (0.22f);
    g.setColour (on && b.isEnabled() ? col.withAlpha (0.22f) : Colours::bg.brighter (highlighted ? 0.12f : 0.06f));
    g.fillRoundedRectangle (r, 6.0f);
    g.setColour (col.withAlpha (on ? 1.0f : 0.5f));
    g.drawRoundedRectangle (r, 6.0f, 1.2f);
    g.fillEllipse (juce::Rectangle<float> (8.0f, 8.0f).withCentre ({ r.getX() + 14.0f, r.getCentreY() }));
    g.setFont (juce::FontOptions (12.0f, juce::Font::bold));
    g.setColour (b.isEnabled() ? Colours::text : Colours::text.withAlpha (0.3f));
    g.drawText (b.getButtonText(), r.withTrimmedLeft (24.0f), juce::Justification::centredLeft);
}

// ---------------------------------------------------------------------------

void CurveView::update (float newPush, float newLevelDb)
{
    push = newPush;
    levelDb = juce::jmax (newLevelDb, levelDb - 1.5f); // 落ちるときはゆっくり
    repaint();
}

void CurveView::paint (juce::Graphics& g)
{
    const auto b = getLocalBounds().toFloat().reduced (2.0f);
    g.setColour (Colours::bg);
    g.fillRoundedRectangle (b, 6.0f);

    constexpr float lo = -48.0f, hi = 0.0f;
    auto toX = [&] (float d) { return b.getX() + (d - lo) / (hi - lo) * b.getWidth(); };
    auto toY = [&] (float d) { return b.getBottom() - (juce::jlimit (lo, hi + 6.0f, d) - lo) / (hi - lo) * b.getHeight(); };

    g.setColour (Colours::text.withAlpha (0.06f));
    for (float d = -36.0f; d < 0.0f; d += 12.0f)
    {
        g.drawVerticalLine ((int) toX (d), b.getY(), b.getBottom());
        g.drawHorizontalLine ((int) toY (d), b.getX(), b.getRight());
    }
    // 1:1 の線
    g.setColour (Colours::text.withAlpha (0.18f));
    g.drawLine (toX (lo), toY (lo), toX (hi), toY (hi), 1.0f);

    // カーブ(圧縮後。メイクアップは定常状態の目安としてスレッショルド付近の GR ぶん)
    const auto c = maevox::curveFor (push);
    const float makeup = maevox::staticReductionDb (-14.0f, c);
    juce::Path p;
    for (int i = 0; i <= 96; ++i)
    {
        const float d = lo + (hi - lo) * (float) i / 96.0f;
        const float out = d - maevox::staticReductionDb (d, c) + makeup;
        if (i == 0) p.startNewSubPath (toX (d), toY (out)); else p.lineTo (toX (d), toY (out));
    }
    g.setColour (Colours::accent.withAlpha (0.25f));
    g.strokePath (p, juce::PathStrokeType (6.0f));
    g.setColour (Colours::accent);
    g.strokePath (p, juce::PathStrokeType (2.0f));

    // スレッショルド
    g.setColour (Colours::sub.withAlpha (0.5f));
    g.drawVerticalLine ((int) toX (c.thresholdDb), b.getY() + 4.0f, b.getBottom() - 4.0f);

    // いまの入力レベル
    if (levelDb > lo)
    {
        const float out = levelDb - maevox::staticReductionDb (levelDb, c) + makeup;
        g.setColour (Colours::text);
        g.fillEllipse (juce::Rectangle<float> (8.0f, 8.0f).withCentre ({ toX (levelDb), toY (out) }));
    }

    g.setColour (Colours::text.withAlpha (0.4f));
    g.setFont (juce::FontOptions (10.0f));
    g.drawText ("IN", b.reduced (6.0f), juce::Justification::bottomRight);
    g.drawText ("OUT", b.reduced (6.0f), juce::Justification::topLeft);
}

void GrMeter::update (float grDb, float makeupDb)
{
    gr = grDb;
    makeup = makeupDb;
    peakHold = juce::jmax (gr, peakHold - 0.3f);
    repaint();
}

void GrMeter::paint (juce::Graphics& g)
{
    auto b = getLocalBounds().toFloat();
    auto label = b.removeFromBottom (16.0f);
    auto bar = b.reduced (12.0f, 2.0f);
    g.setColour (Colours::bg);
    g.fillRoundedRectangle (bar, 4.0f);

    constexpr float range = 20.0f;
    if (isEnabled())
    {
        const float h = juce::jlimit (0.0f, 1.0f, gr / range) * bar.getHeight();
        g.setColour (Colours::accent);
        g.fillRoundedRectangle (bar.withHeight (h), 4.0f);
        const float ph = juce::jlimit (0.0f, 1.0f, peakHold / range) * bar.getHeight();
        g.setColour (Colours::text);
        g.fillRect (bar.getX(), bar.getY() + ph - 1.0f, bar.getWidth(), 2.0f);
    }
    g.setColour (Colours::text.withAlpha (0.25f));
    g.setFont (juce::FontOptions (9.0f));
    for (int d = 0; d <= 20; d += 5)
    {
        const float y = bar.getY() + bar.getHeight() * d / range;
        g.drawText (juce::String (d), juce::Rectangle<float> (0.0f, y - 6.0f, 11.0f, 12.0f), juce::Justification::centredRight);
    }

    g.setColour (Colours::text.withAlpha (isEnabled() ? 0.7f : 0.3f));
    g.setFont (juce::FontOptions (10.0f, juce::Font::bold));
    const juce::String grText = gr < 0.05f ? juce::String ("GR 0.0") : juce::String ("GR -") + juce::String (gr, 1);
    g.drawText (isEnabled() ? grText : juce::String ("GR  PRO"),
                label, juce::Justification::centred);
}

// ---------------------------------------------------------------------------

MaeVoxEditor::MaeVoxEditor (MaeVoxProcessor& p)
    : AudioProcessorEditor (p), processor (p)
{
    setLookAndFeel (&lnf);

    addKnob (push,    ParamIDs::push,    "PUSH", true);
    addKnob (mix,     ParamIDs::mix,     "MIX");
    addKnob (output,  ParamIDs::output,  "OUTPUT");
    addKnob (attack,  ParamIDs::attack,  "ATTACK");
    addKnob (release, ParamIDs::release, "RELEASE");
    addKnob (ceiling, ParamIDs::ceiling, "CEILING");
    for (auto* k : { &attack, &release, &ceiling })
        k->slider.getProperties().set ("sub", true);

    for (int i = 0; i < processor.getNumPrograms(); ++i)
        presetBox.addItem (processor.getProgramName (i), i + 1);
    presetBox.setTextWhenNothingSelected ("Preset...");
    presetBox.onChange = [this]
    {
        if (presetBox.getSelectedItemIndex() >= 0)
            processor.setCurrentProgram (presetBox.getSelectedItemIndex());
    };
    addAndMakeVisible (presetBox);
    addAndMakeVisible (curve);
    addAndMakeVisible (meter);
    addAndMakeVisible (limiterButton);
    limiterAtt = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment> (processor.apvts, ParamIDs::limiter, limiterButton);

    push.slider.setTooltip ("これ1つで圧縮の深さ・音量の自動補正・明るさが連動します");
    mix.slider.setTooltip ("原音と混ぜる(パラレルコンプ)");
    attack.slider.setTooltip ("圧縮がかかり始める速さ");
    release.slider.setTooltip ("圧縮が戻る速さ");
    ceiling.slider.setTooltip ("リミッターの上限");

   #if ! MAEVOX_PRO
    for (auto* k : { &attack, &release, &ceiling })
    {
        k->slider.setEnabled (false);
        k->slider.setTooltip ("個別調整は Pro 版で使えます");
    }
    limiterButton.setEnabled (false);
    limiterButton.setTooltip ("リミッターは Pro 版で使えます");
    meter.setEnabled (false);
   #endif

    setSize (680, 390);
    startTimerHz (30);
}

MaeVoxEditor::~MaeVoxEditor()
{
    stopTimer();
    setLookAndFeel (nullptr);
}

void MaeVoxEditor::timerCallback()
{
    const float pushV = processor.apvts.getRawParameterValue (ParamIDs::push)->load();
    curve.update (pushV, juce::Decibels::gainToDecibels (processor.getOutputLevel(), -100.0f));
    meter.update (processor.getReductionDb(), processor.getMakeupDb());
}

void MaeVoxEditor::addKnob (Knob& k, const char* paramId, const juce::String& name, bool big)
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

void MaeVoxEditor::paint (juce::Graphics& g)
{
    g.fillAll (Colours::bg);
    g.setColour (Colours::accent);
    g.setFont (juce::FontOptions (24.0f, juce::Font::bold));
    g.drawText (JucePlugin_Name, 20, 10, 260, 30, juce::Justification::centredLeft);
    g.setColour (Colours::text.withAlpha (0.5f));
    g.setFont (juce::FontOptions (12.0f));
    g.drawText ("one-knob vocal comp", 20, 36, 260, 16, juce::Justification::centredLeft);

    auto body = getLocalBounds().toFloat().reduced (12.0f).withTrimmedTop (50.0f);
    g.setColour (Colours::panel);
    g.fillRoundedRectangle (body, 8.0f);

    g.setColour (Colours::text.withAlpha (0.55f));
    g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
   #if MAEVOX_PRO
    g.drawText ("DETAIL", 28, 256, 200, 14, juce::Justification::centredLeft);
   #else
    g.drawText ("DETAIL  -  PRO", 28, 256, 200, 14, juce::Justification::centredLeft);
   #endif
    g.setColour (Colours::text.withAlpha (0.08f));
    g.drawHorizontalLine (250, 28.0f, (float) getWidth() - 28.0f);
}

void MaeVoxEditor::resized()
{
    presetBox.setBounds (getWidth() - 220, 18, 200, 24);

    auto area = getLocalBounds().reduced (24).withTrimmedTop (52);

    // 上段: カーブ表示 / 大ノブ / Mix・Output / GR メーター
    auto top = area.removeFromTop (172);
    meter.setBounds (top.removeFromRight (56));
    curve.setBounds (top.removeFromLeft (160).reduced (4, 10));
    top.removeFromLeft (12);
    auto big = top.removeFromLeft (180);
    push.label.setBounds (big.removeFromTop (18));
    push.slider.setBounds (big);
    top.removeFromLeft (8);
    const int sw = top.getWidth() / 2;
    for (auto* k : { &mix, &output })
    {
        auto cell = top.removeFromLeft (sw).withTrimmedTop (36).withTrimmedBottom (14);
        k->label.setBounds (cell.removeFromTop (16));
        k->slider.setBounds (cell);
    }

    // 下段: Pro の詳細
    area.removeFromTop (28);
    auto bottom = area;
    auto toggleCol = bottom.removeFromRight (150);
    limiterButton.setBounds (toggleCol.withSizeKeepingCentre (120, 30).translated (0, 6));
    const int w = bottom.getWidth() / 3;
    for (auto* k : { &attack, &release, &ceiling })
    {
        auto cell = bottom.removeFromLeft (w);
        k->label.setBounds (cell.removeFromTop (14));
        k->slider.setBounds (cell);
    }
}
