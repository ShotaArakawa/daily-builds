#include "PluginEditor.h"

namespace Colours
{
    const juce::Colour bg     { 0xff14121c };
    const juce::Colour panel  { 0xff1f1c2b };
    const juce::Colour accent { 0xffb9a2ff }; // ラベンダー
    const juce::Colour sub    { 0xffffc9a6 }; // ピーチ
    const juce::Colour text   { 0xffefecf6 };
}

HaloLookAndFeel::HaloLookAndFeel()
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

void HaloLookAndFeel::drawRotarySlider (juce::Graphics& g, int x, int y, int w, int h, float pos,
                                        float startAngle, float endAngle, juce::Slider& s)
{
    auto bounds = juce::Rectangle<float> ((float) x, (float) y, (float) w, (float) h).reduced (6.0f);
    const float radius = juce::jmin (bounds.getWidth(), bounds.getHeight()) * 0.5f;
    const auto centre = bounds.getCentre();
    const float angle = startAngle + pos * (endAngle - startAngle);
    const bool big = radius > 50.0f;
    const bool bipolar = s.getProperties().contains ("bipolar");
    const auto base = s.getProperties().contains ("sub") ? Colours::sub : Colours::accent;
    const auto col = s.isEnabled() ? base : Colours::text.withAlpha (0.22f);
    const float stroke = big ? 8.0f : 4.0f;

    juce::Path track, value;
    track.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, startAngle, endAngle, true);
    const float from = bipolar ? (startAngle + endAngle) * 0.5f : startAngle;
    value.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, juce::jmin (from, angle), juce::jmax (from, angle), true);
    g.setColour (Colours::bg.brighter (0.12f));
    g.strokePath (track, juce::PathStrokeType (stroke, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));
    if (big && s.isEnabled())
    {
        // 「後光(halo)」っぽいにじみ
        for (int i = 3; i >= 1; --i)
        {
            g.setColour (col.withAlpha (0.06f * (float) (4 - i)));
            g.strokePath (value, juce::PathStrokeType (stroke * (1.0f + 0.9f * (float) i), juce::PathStrokeType::curved, juce::PathStrokeType::rounded));
        }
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

// ---------------------------------------------------------------------------

void DecayView::update (const halovox::ReverbParams& p, float duckDb, float inDb, float wetDb)
{
    params = p;
    duck = duckDb;
    in  = juce::jmax (juce::jlimit (0.0f, 1.0f, (inDb + 48.0f) / 48.0f), in - 0.04f);
    wet = juce::jmax (juce::jlimit (0.0f, 1.0f, (wetDb + 60.0f) / 60.0f), wet - 0.03f);
    repaint();
}

void DecayView::paint (juce::Graphics& g)
{
    const auto b = getLocalBounds().toFloat().reduced (2.0f);
    g.setColour (Colours::bg);
    g.fillRoundedRectangle (b, 6.0f);

    const auto plot = b.reduced (10.0f, 14.0f).withTrimmedBottom (6.0f);
    const float maxSec = 4.0f;
    // 時間軸は平方根スケール(プリディレイの隙間と残響の長さを両方見せる)
    const auto xOf = [&] (float sec) { return plot.getX() + plot.getWidth() * std::sqrt (juce::jlimit (0.0f, 1.0f, sec / maxSec)); };
    const auto yOf = [&] (float dB)  { return plot.getY() + plot.getHeight() * juce::jlimit (0.0f, 1.0f, -dB / 60.0f); };

    // 目盛り(1秒ごと / 20dB ごと)
    g.setColour (Colours::text.withAlpha (0.07f));
    const float ticks[] = { 0.1f, 0.5f, 1.0f, 2.0f };
    for (float s : ticks) g.drawVerticalLine ((int) xOf (s), plot.getY(), plot.getBottom());
    for (int d = 20; d < 60; d += 20) g.drawHorizontalLine ((int) yOf ((float) -d), plot.getX(), plot.getRight());
    g.setColour (Colours::text.withAlpha (0.35f));
    g.setFont (juce::FontOptions (9.0f));
    for (float s : { 0.1f, 0.5f, 1.0f, 2.0f, 4.0f })
        g.drawText (juce::String (s, s < 1.0f ? 1 : 0) + "s", juce::Rectangle<float> (xOf (s) - 14.0f, plot.getBottom() + 2.0f, 28.0f, 10.0f), juce::Justification::centred);

    const auto m = halovox::macroFor (params.amount);
    if (params.amount <= 0.001f)
    {
        g.setColour (Colours::text.withAlpha (0.4f));
        g.setFont (juce::FontOptions (11.0f));
        g.drawText ("dry", plot, juce::Justification::centred);
        return;
    }
    const float pre = (params.preDelayMs >= 0.0f ? params.preDelayMs : m.preMs) * 0.001f;
    const float rt = m.rt60;
    const float wetDb = juce::Decibels::gainToDecibels (m.wet, -60.0f);

    // 減衰カーブ(ダッキング中はその分だけ下がった形を重ねる)
    auto curve = [&] (float offsetDb)
    {
        juce::Path p;
        p.startNewSubPath (xOf (0.0f), plot.getBottom());
        p.lineTo (xOf (pre), plot.getBottom());
        const float top = wetDb + offsetDb;
        p.lineTo (xOf (pre), yOf (top));
        for (float t = 0.0f; t <= maxSec - pre; t += 0.01f)
            p.lineTo (xOf (pre + t), yOf (top - 60.0f * t / rt));
        p.lineTo (plot.getRight(), plot.getBottom());
        p.closeSubPath();
        return p;
    };
    auto full = curve (0.0f);
    g.setGradientFill (juce::ColourGradient (Colours::accent.withAlpha (0.45f), plot.getTopLeft(),
                                             Colours::accent.withAlpha (0.02f), plot.getBottomRight(), false));
    g.fillPath (full);
    g.setColour (Colours::accent);
    g.strokePath (full, juce::PathStrokeType (1.5f));
    if (duck < -0.3f)
    {
        g.setColour (Colours::sub.withAlpha (0.35f));
        g.fillPath (curve (duck));
    }

    // プリディレイの隙間
    g.setColour (Colours::sub.withAlpha (0.8f));
    g.setFont (juce::FontOptions (9.0f, juce::Font::bold));
    g.drawText ("PRE", juce::Rectangle<float> (xOf (0.0f), plot.getY(), juce::jmax (24.0f, xOf (pre) - xOf (0.0f)), 10.0f), juce::Justification::centredLeft);

    // 今の入力(左端)と残響(右端)のレベル
    g.setColour (Colours::text.withAlpha (0.7f));
    g.fillRect (juce::Rectangle<float> (b.getX() + 3.0f, plot.getBottom() - plot.getHeight() * in, 3.0f, plot.getHeight() * in));
    g.setColour (Colours::accent);
    g.fillRect (juce::Rectangle<float> (b.getRight() - 6.0f, plot.getBottom() - plot.getHeight() * wet, 3.0f, plot.getHeight() * wet));
}

void DuckMeter::update (float db)
{
    shown += 0.3f * (db - shown);
    repaint();
}

void DuckMeter::paint (juce::Graphics& g)
{
    auto b = getLocalBounds().toFloat();
    auto title = b.removeFromTop (16.0f);
    auto label = b.removeFromBottom (16.0f);
    auto bar = b.reduced (2.0f, 6.0f);
    g.setColour (Colours::text.withAlpha (0.55f));
    g.setFont (juce::FontOptions (10.0f, juce::Font::bold));
    g.drawText ("DUCKING", title, juce::Justification::centredLeft);

    g.setColour (Colours::bg);
    g.fillRoundedRectangle (bar, 4.0f);
    const float frac = juce::jlimit (0.0f, 1.0f, -shown / 12.0f);
    g.setColour (Colours::sub.withAlpha (0.85f));
    g.fillRoundedRectangle (bar.withWidth (bar.getWidth() * frac), 4.0f);
    g.setColour (Colours::text.withAlpha (0.35f));
    g.setFont (juce::FontOptions (9.0f));
    g.drawText ("-12 dB", bar.withTrimmedRight (4.0f), juce::Justification::centredRight);

    g.setColour (Colours::text.withAlpha (0.75f));
    g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
    g.drawText (juce::String (shown, 1) + " dB  " + (shown < -1.0f ? "singing" : "tail open"), label, juce::Justification::centredLeft);
}

// ---------------------------------------------------------------------------

HaloVoxEditor::HaloVoxEditor (HaloVoxProcessor& p)
    : AudioProcessorEditor (p), processor (p)
{
    setLookAndFeel (&lnf);

    addKnob (space,    ParamIDs::space,    "SPACE", true);
    addKnob (output,   ParamIDs::output,   "OUTPUT");
    addKnob (preDelay, ParamIDs::preDelay, "PRE-DELAY");
    addKnob (duck,     ParamIDs::duck,     "DUCK");
    addKnob (width,    ParamIDs::width,    "WIDTH");
    for (auto* k : { &preDelay, &duck, &width })
        k->slider.getProperties().set ("sub", true);
    output.slider.getProperties().set ("bipolar", true);

    modeLabel.setText ("MODE", juce::dontSendNotification);
    modeLabel.setJustificationType (juce::Justification::centred);
    modeLabel.setFont (juce::FontOptions (12.0f, juce::Font::bold));
    addAndMakeVisible (modeLabel);
    modeBox.addItemList ({ "Auto", "Room", "Plate", "Hall" }, 1);
    modeBox.setJustificationType (juce::Justification::centred);
    addAndMakeVisible (modeBox);
    modeAtt = std::make_unique<juce::AudioProcessorValueTreeState::ComboBoxAttachment> (processor.apvts, ParamIDs::mode, modeBox);

    for (int i = 0; i < processor.getNumPrograms(); ++i)
        presetBox.addItem (processor.getProgramName (i), i + 1);
    presetBox.setTextWhenNothingSelected ("Preset...");
    presetBox.setSelectedItemIndex (processor.getCurrentProgram(), juce::dontSendNotification);
    presetBox.onChange = [this]
    {
        if (presetBox.getSelectedItemIndex() >= 0)
            processor.setCurrentProgram (presetBox.getSelectedItemIndex());
    };
    addAndMakeVisible (presetBox);
    addAndMakeVisible (decay);
    addAndMakeVisible (duckMeter);
    info.setFont (juce::FontOptions (12.0f, juce::Font::bold));
    info.setColour (juce::Label::textColourId, Colours::text.withAlpha (0.8f));
    addAndMakeVisible (info);

    space.slider.setTooltip ("これ1つで残響の量・長さ・プリディレイ・濁りカット・ダッキングが連動します(部屋 → ホール)");
    modeBox.setTooltip ("響きの種類(Auto / Room / Plate / Hall)");
    preDelay.slider.setTooltip ("歌い出しから残響が始まるまでの時間。長くすると歌が前に出る");
    duck.slider.setTooltip ("歌っている間だけ残響を下げる量。歌の切れ目で残響がふわっと戻る");
    width.slider.setTooltip ("残響の左右の広がり(0% = モノ)");

   #if ! HALOVOX_PRO
    for (auto* k : { &preDelay, &duck, &width })
    {
        k->slider.setEnabled (false);
        k->slider.setTooltip ("個別調整は Pro 版で使えます(無料版は SPACE から自動)");
    }
    modeBox.setEnabled (false);
    modeBox.setTooltip ("モード切替は Pro 版で使えます");
   #endif

    setSize (680, 390);
    startTimerHz (30);
}

HaloVoxEditor::~HaloVoxEditor()
{
    stopTimer();
    setLookAndFeel (nullptr);
}

void HaloVoxEditor::timerCallback()
{
    const auto p = processor.getEffectiveParams();
    decay.update (p, processor.getDuckDb(),
                  juce::Decibels::gainToDecibels (processor.getInputLevel(), -100.0f),
                  juce::Decibels::gainToDecibels (processor.getWetLevel(), -100.0f));
    duckMeter.update (processor.getDuckDb());

    const auto m = halovox::macroFor (p.amount);
    const char* modes[] = { "Auto", "Room", "Plate", "Hall" };
    const float pre = p.preDelayMs >= 0.0f ? p.preDelayMs : m.preMs;
    info.setText (p.amount <= 0.001f ? juce::String ("DRY")
                                     : "RT60 " + juce::String (m.rt60, 1) + " s   PRE " + juce::String (juce::roundToInt (pre)) + " ms   "
                                           + modes[juce::jlimit (0, 3, p.mode)],
                  juce::dontSendNotification);
}

void HaloVoxEditor::addKnob (Knob& k, const char* paramId, const juce::String& name, bool big)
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

void HaloVoxEditor::paint (juce::Graphics& g)
{
    g.fillAll (Colours::bg);
    g.setColour (Colours::accent);
    g.setFont (juce::FontOptions (24.0f, juce::Font::bold));
    g.drawText (JucePlugin_Name, 20, 10, 260, 30, juce::Justification::centredLeft);
    g.setColour (Colours::text.withAlpha (0.5f));
    g.setFont (juce::FontOptions (12.0f));
    g.drawText ("one-knob vocal reverb", 20, 36, 260, 16, juce::Justification::centredLeft);

    auto body = getLocalBounds().toFloat().reduced (12.0f).withTrimmedTop (50.0f);
    g.setColour (Colours::panel);
    g.fillRoundedRectangle (body, 8.0f);

    g.setColour (Colours::text.withAlpha (0.55f));
    g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
   #if HALOVOX_PRO
    g.drawText ("DETAIL", 28, 256, 200, 14, juce::Justification::centredLeft);
   #else
    g.drawText ("DETAIL  -  PRO", 28, 256, 200, 14, juce::Justification::centredLeft);
   #endif
    g.setColour (Colours::text.withAlpha (0.08f));
    g.drawHorizontalLine (250, 28.0f, (float) getWidth() - 28.0f);
}

void HaloVoxEditor::resized()
{
    presetBox.setBounds (getWidth() - 220, 18, 200, 24);

    auto area = getLocalBounds().reduced (24).withTrimmedTop (52);

    // 上段: 残響の形 / 大ノブ / Output / ダッキングメーター+情報
    auto top = area.removeFromTop (172);
    decay.setBounds (top.removeFromLeft (200).reduced (4, 10));
    top.removeFromLeft (8);
    auto big = top.removeFromLeft (170);
    space.label.setBounds (big.removeFromTop (18));
    space.slider.setBounds (big);
    top.removeFromLeft (4);
    auto outCell = top.removeFromLeft (90).withTrimmedTop (36).withTrimmedBottom (14);
    output.label.setBounds (outCell.removeFromTop (16));
    output.slider.setBounds (outCell);
    top.removeFromLeft (8);
    auto right = top.reduced (0, 14);
    duckMeter.setBounds (right.removeFromTop (78));
    right.removeFromTop (14);
    info.setBounds (right.removeFromTop (28));

    // 下段: Pro の詳細
    area.removeFromTop (28);
    auto bottom = area;
    const int w = bottom.getWidth() / 4;
    auto mc = bottom.removeFromLeft (w);
    modeLabel.setBounds (mc.removeFromTop (14));
    modeBox.setBounds (mc.withSizeKeepingCentre (96, 28));
    for (auto* k : { &preDelay, &duck, &width })
    {
        auto cell = bottom.removeFromLeft (w);
        k->label.setBounds (cell.removeFromTop (14));
        k->slider.setBounds (cell);
    }
}
