#include "PluginEditor.h"

namespace Colours
{
    const juce::Colour bg     { 0xff10171b };
    const juce::Colour panel  { 0xff1a252b };
    const juce::Colour accent { 0xff4fd8e0 }; // シアン
    const juce::Colour sub    { 0xffa7f0c4 }; // ミント
    const juce::Colour warn   { 0xffff8a7a };
    const juce::Colour text   { 0xffe9f3f5 };
}

WingLookAndFeel::WingLookAndFeel()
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

void WingLookAndFeel::drawRotarySlider (juce::Graphics& g, int x, int y, int w, int h, float pos,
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

void WingLookAndFeel::drawToggleButton (juce::Graphics& g, juce::ToggleButton& b, bool highlighted, bool)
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

void FieldView::update (const wingvox::DoublerParams& p, const std::array<float, wingvox::kMaxVoices>& mods, float levelDb)
{
    params = p;
    mod = mods;
    level = juce::jmax (juce::jlimit (0.0f, 1.0f, (levelDb + 48.0f) / 48.0f), level - 0.04f);
    repaint();
}

void FieldView::paint (juce::Graphics& g)
{
    const auto b = getLocalBounds().toFloat().reduced (2.0f);
    g.setColour (Colours::bg);
    g.fillRoundedRectangle (b, 6.0f);

    const auto inner = b.reduced (14.0f, 18.0f);
    const float cx = inner.getCentreX();
    const auto m = wingvox::macroFor (params.amount);
    const float spread = params.spread >= 0.0f ? params.spread : m.spread;
    const int nv = juce::jlimit (1, wingvox::kMaxVoices, params.voices);

    // 左右の目盛り
    g.setColour (Colours::text.withAlpha (0.08f));
    g.drawHorizontalLine ((int) inner.getCentreY(), inner.getX(), inner.getRight());
    for (int i = 0; i <= 4; ++i)
    {
        const float x = inner.getX() + inner.getWidth() * (float) i / 4.0f;
        g.drawVerticalLine ((int) x, inner.getY() + 8.0f, inner.getBottom() - 8.0f);
    }
    g.setColour (Colours::text.withAlpha (0.4f));
    g.setFont (juce::FontOptions (10.0f, juce::Font::bold));
    g.drawText ("L", b.reduced (6.0f), juce::Justification::topLeft);
    g.drawText ("R", b.reduced (6.0f), juce::Justification::topRight);

    // 原音(中央)
    const float dryR = 9.0f + 6.0f * level;
    g.setColour (Colours::text.withAlpha (0.15f));
    g.fillEllipse (juce::Rectangle<float> (dryR * 2.6f, dryR * 2.6f).withCentre ({ cx, inner.getCentreY() }));
    g.setColour (Colours::text);
    g.fillEllipse (juce::Rectangle<float> (dryR, dryR).withCentre ({ cx, inner.getCentreY() }));

    if (params.amount <= 0.001f)
        return;

    // ダブル(声部ごと)。縦位置は遅れ時間、横はパン、揺れで少し動く
    const float alpha = juce::jlimit (0.25f, 1.0f, 0.3f + m.wetGain);
    for (int k = 0; k < nv; ++k)
    {
        const auto& spec = wingvox::kVoiceSpecs[(size_t) k];
        const float pan = spec.pan * spread;
        const float x = cx + pan * inner.getWidth() * 0.5f;
        const float ms = spec.baseMs * m.timeScale + m.depthMs * mod[(size_t) k];
        const float y = juce::jmap (ms, 5.0f, 45.0f, inner.getY() + 6.0f, inner.getBottom() - 6.0f);
        const float rr = 7.0f + 5.0f * level * m.wetGain;
        const auto col = (k % 2 == 0 ? Colours::accent : Colours::sub).withAlpha (alpha);
        g.setColour (col.withAlpha (alpha * 0.25f));
        g.drawLine (cx, inner.getCentreY(), x, y, 1.0f);
        g.setColour (col.withAlpha (alpha * 0.3f));
        g.fillEllipse (juce::Rectangle<float> (rr * 2.4f, rr * 2.4f).withCentre ({ x, y }));
        g.setColour (col);
        g.fillEllipse (juce::Rectangle<float> (rr, rr).withCentre ({ x, y }));
    }

    g.setColour (Colours::text.withAlpha (0.4f));
    g.setFont (juce::FontOptions (10.0f));
    juce::String info = juce::String (nv) + " voices";
    if (params.shiftSemis != 0)
        info << "  " << (params.shiftSemis > 0 ? "+" : "") << params.shiftSemis << " st";
    g.drawText (info, b.reduced (6.0f), juce::Justification::bottomRight);
}

void CorrelationMeter::update (float corr)
{
    value = corr;
    shown += 0.25f * (value - shown);
    repaint();
}

void CorrelationMeter::paint (juce::Graphics& g)
{
    auto b = getLocalBounds().toFloat();
    auto title = b.removeFromTop (16.0f);
    auto label = b.removeFromBottom (16.0f);
    auto bar = b.reduced (2.0f, 6.0f);
    g.setColour (Colours::text.withAlpha (0.55f));
    g.setFont (juce::FontOptions (10.0f, juce::Font::bold));
    g.drawText ("MONO COMPAT", title, juce::Justification::centredLeft);

    g.setColour (Colours::bg);
    g.fillRoundedRectangle (bar, 4.0f);
    // -1 .. +1。0 より左は赤(モノで打ち消しが出る)
    const auto toX = [&] (float c) { return bar.getX() + (c + 1.0f) * 0.5f * bar.getWidth(); };
    g.setColour (Colours::warn.withAlpha (0.15f));
    g.fillRoundedRectangle (bar.withRight (toX (0.0f)), 4.0f);
    g.setColour (Colours::text.withAlpha (0.2f));
    g.drawVerticalLine ((int) toX (0.0f), bar.getY(), bar.getBottom());

    const float x = toX (juce::jlimit (-1.0f, 1.0f, shown));
    const auto col = shown < 0.0f ? Colours::warn : (shown < 0.3f ? Colours::sub : Colours::accent);
    g.setColour (col.withAlpha (0.35f));
    g.fillRect (juce::Rectangle<float> (juce::jmin (x, toX (1.0f)), bar.getY() + 3.0f, std::abs (toX (1.0f) - x), bar.getHeight() - 6.0f));
    g.setColour (col);
    g.fillRoundedRectangle (juce::Rectangle<float> (4.0f, bar.getHeight() + 4.0f).withCentre ({ x, bar.getCentreY() }), 2.0f);

    g.setColour (Colours::text.withAlpha (0.35f));
    g.setFont (juce::FontOptions (9.0f));
    g.drawText ("-1", bar.withTrimmedLeft (4.0f), juce::Justification::centredLeft);
    g.drawText ("+1", bar.withTrimmedRight (4.0f), juce::Justification::centredRight);

    g.setColour (Colours::text.withAlpha (0.75f));
    g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
    const juce::String verdict = shown < 0.0f ? "phase risk" : (shown > 0.9f ? "narrow" : "OK");
    g.drawText (juce::String (shown, 2) + "  " + verdict, label, juce::Justification::centredLeft);
}

// ---------------------------------------------------------------------------

WingVoxEditor::WingVoxEditor (WingVoxProcessor& p)
    : AudioProcessorEditor (p), processor (p)
{
    setLookAndFeel (&lnf);

    addKnob (width,  ParamIDs::width,  "WIDTH", true);
    addKnob (output, ParamIDs::output, "OUTPUT");
    addKnob (shift,  ParamIDs::shift,  "SHIFT");
    addKnob (lowCut, ParamIDs::lowCut, "LOW CUT");
    addKnob (spread, ParamIDs::spread, "SPREAD");
    for (auto* k : { &shift, &lowCut, &spread })
        k->slider.getProperties().set ("sub", true);
    shift.slider.getProperties().set ("bipolar", true);
    output.slider.getProperties().set ("bipolar", true);

    voicesLabel.setText ("VOICES", juce::dontSendNotification);
    voicesLabel.setJustificationType (juce::Justification::centred);
    voicesLabel.setFont (juce::FontOptions (12.0f, juce::Font::bold));
    addAndMakeVisible (voicesLabel);
    voicesBox.addItemList ({ "2", "4", "6" }, 1);
    voicesBox.setJustificationType (juce::Justification::centred);
    addAndMakeVisible (voicesBox);
    voicesAtt = std::make_unique<juce::AudioProcessorValueTreeState::ComboBoxAttachment> (processor.apvts, ParamIDs::voices, voicesBox);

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
    addAndMakeVisible (field);
    addAndMakeVisible (corrMeter);
    addAndMakeVisible (monoButton);
    monoAtt = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment> (processor.apvts, ParamIDs::mono, monoButton);

    width.slider.setTooltip ("これ1つでダブルの音量・揺れ・ズレ時間・左右の広がりが連動します");
    monoButton.setTooltip ("モノラルにまとめて聴く(スマホ・クラブなどで声が痩せないか確認)");
    shift.slider.setTooltip ("ダブルの音程をずらす(半音)。オクターブ下・3度上のハモり風に");
    lowCut.slider.setTooltip ("ダブルの低域をカット(こもり・音量感の増えすぎを防ぐ)");
    spread.slider.setTooltip ("ダブルを左右どこまで振るか");
    voicesBox.setTooltip ("ダブルの数(2 / 4 / 6)");

   #if ! WINGVOX_PRO
    for (auto* k : { &shift, &lowCut, &spread })
    {
        k->slider.setEnabled (false);
        k->slider.setTooltip ("個別調整は Pro 版で使えます");
    }
    voicesBox.setEnabled (false);
    voicesBox.setTooltip ("声部数の変更は Pro 版で使えます");
   #endif

    setSize (680, 390);
    startTimerHz (30);
}

WingVoxEditor::~WingVoxEditor()
{
    stopTimer();
    setLookAndFeel (nullptr);
}

void WingVoxEditor::timerCallback()
{
    std::array<float, wingvox::kMaxVoices> mods {};
    for (int k = 0; k < wingvox::kMaxVoices; ++k)
        mods[(size_t) k] = processor.getVoiceMod (k);
    field.update (processor.getEffectiveParams(), mods, juce::Decibels::gainToDecibels (processor.getOutputLevel(), -100.0f));
    corrMeter.update (processor.getCorrelation());
}

void WingVoxEditor::addKnob (Knob& k, const char* paramId, const juce::String& name, bool big)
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

void WingVoxEditor::paint (juce::Graphics& g)
{
    g.fillAll (Colours::bg);
    g.setColour (Colours::accent);
    g.setFont (juce::FontOptions (24.0f, juce::Font::bold));
    g.drawText (JucePlugin_Name, 20, 10, 260, 30, juce::Justification::centredLeft);
    g.setColour (Colours::text.withAlpha (0.5f));
    g.setFont (juce::FontOptions (12.0f));
    g.drawText ("one-knob vocal doubler", 20, 36, 260, 16, juce::Justification::centredLeft);

    auto body = getLocalBounds().toFloat().reduced (12.0f).withTrimmedTop (50.0f);
    g.setColour (Colours::panel);
    g.fillRoundedRectangle (body, 8.0f);

    g.setColour (Colours::text.withAlpha (0.55f));
    g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
   #if WINGVOX_PRO
    g.drawText ("DETAIL", 28, 256, 200, 14, juce::Justification::centredLeft);
   #else
    g.drawText ("DETAIL  -  PRO", 28, 256, 200, 14, juce::Justification::centredLeft);
   #endif
    g.setColour (Colours::text.withAlpha (0.08f));
    g.drawHorizontalLine (250, 28.0f, (float) getWidth() - 28.0f);
}

void WingVoxEditor::resized()
{
    presetBox.setBounds (getWidth() - 220, 18, 200, 24);

    auto area = getLocalBounds().reduced (24).withTrimmedTop (52);

    // 上段: 定位表示 / 大ノブ / Output / 相関メーター+MONO
    auto top = area.removeFromTop (172);
    field.setBounds (top.removeFromLeft (200).reduced (4, 10));
    top.removeFromLeft (8);
    auto big = top.removeFromLeft (170);
    width.label.setBounds (big.removeFromTop (18));
    width.slider.setBounds (big);
    top.removeFromLeft (4);
    auto outCell = top.removeFromLeft (90).withTrimmedTop (36).withTrimmedBottom (14);
    output.label.setBounds (outCell.removeFromTop (16));
    output.slider.setBounds (outCell);
    top.removeFromLeft (8);
    auto right = top.reduced (0, 14);
    corrMeter.setBounds (right.removeFromTop (78));
    right.removeFromTop (12);
    monoButton.setBounds (right.removeFromTop (32));

    // 下段: Pro の詳細
    area.removeFromTop (28);
    auto bottom = area;
    const int w = bottom.getWidth() / 4;
    auto vc = bottom.removeFromLeft (w);
    voicesLabel.setBounds (vc.removeFromTop (14));
    voicesBox.setBounds (vc.withSizeKeepingCentre (80, 28));
    for (auto* k : { &shift, &lowCut, &spread })
    {
        auto cell = bottom.removeFromLeft (w);
        k->label.setBounds (cell.removeFromTop (14));
        k->slider.setBounds (cell);
    }
}
