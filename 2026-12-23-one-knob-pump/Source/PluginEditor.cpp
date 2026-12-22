#include "PluginEditor.h"

namespace Colours
{
    const juce::Colour bg     { 0xff10140f };
    const juce::Colour panel  { 0xff1a2019 };
    const juce::Colour accent { 0xffb6f25a }; // ライム
    const juce::Colour sub    { 0xff5ad8f2 }; // シアン
    const juce::Colour text   { 0xffeef3ea };
}

PumpLookAndFeel::PumpLookAndFeel()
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
    setColour (juce::TextButton::textColourOffId, Colours::text.withAlpha (0.7f));
    setColour (juce::TextButton::textColourOnId, Colours::bg);
    setColour (juce::ToggleButton::textColourId, Colours::text);
    setColour (juce::ToggleButton::tickColourId, Colours::sub);
    setColour (juce::ToggleButton::tickDisabledColourId, Colours::text.withAlpha (0.25f));
}

void PumpLookAndFeel::drawRotarySlider (juce::Graphics& g, int x, int y, int w, int h, float pos,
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
    const float stroke = big ? 9.0f : 4.0f;

    juce::Path track, value;
    track.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, startAngle, endAngle, true);
    const float from = bipolar ? (startAngle + endAngle) * 0.5f : startAngle;
    value.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, juce::jmin (from, angle), juce::jmax (from, angle), true);
    g.setColour (Colours::bg.brighter (0.12f));
    g.strokePath (track, juce::PathStrokeType (stroke, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));
    g.setColour (col);
    g.strokePath (value, juce::PathStrokeType (stroke, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));

    // 大ノブは今のダッキング量に合わせて「脈打つ」キャップ
    const float pulse = big ? (float) s.getProperties().getWithDefault ("pulse", 0.0f) : 0.0f;
    const auto cap = juce::Rectangle<float> (radius * (1.45f - 0.12f * pulse), radius * (1.45f - 0.12f * pulse)).withCentre (centre);
    if (big && s.isEnabled())
    {
        g.setColour (col.withAlpha (0.10f + 0.25f * pulse));
        g.fillEllipse (cap.expanded (6.0f + 6.0f * pulse));
    }
    g.setGradientFill (juce::ColourGradient (Colours::panel.brighter (0.3f), cap.getTopLeft(),
                                             Colours::panel.darker (0.25f), cap.getBottomRight(), false));
    g.fillEllipse (cap);
    juce::Path pointer;
    pointer.addRoundedRectangle (-1.75f, -radius * 0.7f, 3.5f, radius * 0.32f, 1.75f);
    g.setColour (s.isEnabled() ? Colours::text : Colours::text.withAlpha (0.3f));
    g.fillPath (pointer, juce::AffineTransform::rotation (angle).translated (centre));
}

void PumpLookAndFeel::drawButtonBackground (juce::Graphics& g, juce::Button& b, const juce::Colour&, bool over, bool)
{
    const auto r = b.getLocalBounds().toFloat().reduced (2.0f);
    if (b.getToggleState())
        g.setColour (b.isEnabled() ? Colours::accent : Colours::text.withAlpha (0.25f));
    else
        g.setColour (Colours::bg.brighter (over && b.isEnabled() ? 0.18f : 0.08f));
    g.fillRoundedRectangle (r, 5.0f);
    g.setColour (Colours::accent.withAlpha (b.isEnabled() ? 0.35f : 0.1f));
    g.drawRoundedRectangle (r, 5.0f, 1.0f);
}

// ---------------------------------------------------------------------------

void CurveView::update (const noripump::PumpParams& p, double ph, float g, double bpm, bool isPlaying)
{
    params = p;
    phase = ph;
    gain = g;
    tempo = bpm;
    playing = isPlaying;
    repaint();
}

juce::Rectangle<float> CurveView::plotArea() const
{
    return getLocalBounds().toFloat().reduced (2.0f).reduced (12.0f, 16.0f).withTrimmedBottom (4.0f);
}

void CurveView::paint (juce::Graphics& g)
{
    const auto b = getLocalBounds().toFloat().reduced (2.0f);
    g.setColour (Colours::bg);
    g.fillRoundedRectangle (b, 6.0f);

    const auto plot = plotArea();
    const float floorDb = -30.0f;
    const auto yOf = [&] (float gainLin)
    {
        const float d = juce::Decibels::gainToDecibels (gainLin, floorDb);
        return plot.getY() + plot.getHeight() * juce::jlimit (0.0f, 1.0f, d / floorDb);
    };

    // 目盛り: 拍を4分割 / −6・−12・−24dB
    g.setColour (Colours::text.withAlpha (0.07f));
    for (int i = 1; i < 4; ++i) g.drawVerticalLine ((int) (plot.getX() + plot.getWidth() * (float) i / 4.0f), plot.getY(), plot.getBottom());
    g.setFont (juce::FontOptions (9.0f));
    for (float d : { -6.0f, -12.0f, -24.0f })
    {
        const float y = yOf (juce::Decibels::decibelsToGain (d));
        g.setColour (Colours::text.withAlpha (0.07f));
        g.drawHorizontalLine ((int) y, plot.getX(), plot.getRight());
        g.setColour (Colours::text.withAlpha (0.3f));
        g.drawText (juce::String ((int) d), juce::Rectangle<float> (plot.getRight() - 24.0f, y - 10.0f, 24.0f, 10.0f), juce::Justification::centredRight);
    }

    const auto shape = noripump::shapeFor (params);
    const double periodSec = noripump::rates[params.rate].beats * 60.0 / tempo;
    const float depth = noripump::depthFor (params.amount);

    juce::Path fill, line;
    fill.startNewSubPath (plot.getX(), plot.getY());
    for (int i = 0; i <= 240; ++i)
    {
        const double ph = (double) i / 240.0;
        const float gl = 1.0f - depth * noripump::envelopeAt (shape, ph, periodSec);
        const float x = plot.getX() + plot.getWidth() * (float) ph, y = yOf (gl);
        if (i == 0) line.startNewSubPath (x, y); else line.lineTo (x, y);
        fill.lineTo (x, y);
    }
    fill.lineTo (plot.getRight(), plot.getY());
    fill.closeSubPath();
    g.setGradientFill (juce::ColourGradient (Colours::accent.withAlpha (0.05f), plot.getTopLeft(),
                                             Colours::accent.withAlpha (0.4f), plot.getBottomLeft(), false));
    g.fillPath (fill);
    g.setColour (Colours::accent);
    g.strokePath (line, juce::PathStrokeType (2.0f));

    // 今の位置
    const float px = plot.getX() + plot.getWidth() * (float) phase;
    g.setColour (Colours::sub.withAlpha (0.5f));
    g.drawVerticalLine ((int) px, plot.getY(), plot.getBottom());
    g.setColour (Colours::sub);
    g.fillEllipse (juce::Rectangle<float> (9.0f, 9.0f).withCentre ({ px, yOf (gain) }));

    // Custom の操作点(戻りきる位置)
    if (params.curve == noripump::Custom)
    {
        const float rx = plot.getX() + plot.getWidth() * juce::jlimit (0.0f, 1.0f, shape.hold + shape.release);
        const float ry = plot.getCentreY() - plot.getHeight() * 0.4f * shape.tension;
        g.setColour (Colours::text.withAlpha (0.8f));
        g.drawEllipse (juce::Rectangle<float> (12.0f, 12.0f).withCentre ({ rx, ry }), 1.5f);
    }

    g.setColour (Colours::text.withAlpha (0.45f));
    g.setFont (juce::FontOptions (9.0f, juce::Font::bold));
    g.drawText (juce::String (noripump::rates[params.rate].name) + "  " + juce::String (tempo, 1) + " BPM" + (playing ? "" : "  (free run)"),
                juce::Rectangle<float> (b.getX() + 10.0f, b.getY() + 2.0f, b.getWidth() - 20.0f, 14.0f), juce::Justification::centredLeft);
    g.drawText (juce::String (juce::Decibels::gainToDecibels (gain, -60.0f), 1) + " dB",
                juce::Rectangle<float> (b.getX() + 10.0f, b.getY() + 2.0f, b.getWidth() - 20.0f, 14.0f), juce::Justification::centredRight);
}

void CurveView::mouseDown (const juce::MouseEvent& e)
{
    if (onDraw == nullptr) return;
    if (onDrawStart) onDrawStart();
    mouseDrag (e);
}

void CurveView::mouseDrag (const juce::MouseEvent& e)
{
    if (onDraw == nullptr) return;
    // 横: 戻りきる位置(HOLD を引いた長さが RELEASE)、縦: 上ほど粘る(TENSION +)
    const auto plot = plotArea();
    const float x = juce::jlimit (0.05f, 0.98f, (e.position.x - plot.getX()) / plot.getWidth());
    const float t = juce::jlimit (-1.0f, 1.0f, (plot.getCentreY() - e.position.y) / (plot.getHeight() * 0.4f));
    onDraw (x, t);
}

void CurveView::mouseUp (const juce::MouseEvent&)
{
    if (onDraw != nullptr && onDrawEnd) onDrawEnd();
}

// ---------------------------------------------------------------------------

NoriPumpEditor::NoriPumpEditor (NoriPumpProcessor& p)
    : AudioProcessorEditor (p), processor (p)
{
    setLookAndFeel (&lnf);

    addKnob (pump,    ParamIDs::pump,    "PUMP", true);
    addKnob (output,  ParamIDs::output,  "OUTPUT");
    addKnob (hold,    ParamIDs::hold,    "HOLD");
    addKnob (release, ParamIDs::release, "RELEASE");
    addKnob (tension, ParamIDs::tension, "TENSION");
    addKnob (xover,   ParamIDs::xover,   "FREQ");
    for (auto* k : { &hold, &release, &tension, &xover })
        k->slider.getProperties().set ("sub", true);
    output.slider.getProperties().set ("bipolar", true);
    tension.slider.getProperties().set ("bipolar", true);

    // カーブの切替ボタン
    const char* names[] = { "SMOOTH", "PUNCH", "HARD", "CUSTOM" };
    for (int i = 0; i < 4; ++i)
    {
        auto& b = curveButtons[i];
        b.setButtonText (names[i]);
        b.setClickingTogglesState (false);
        b.onClick = [this, i] { if (curveAtt) curveAtt->setValueAsCompleteGesture ((float) i); };
        addAndMakeVisible (b);
    }
    curveAtt = std::make_unique<juce::ParameterAttachment> (*processor.apvts.getParameter (ParamIDs::curve),
        [this] (float v)
        {
            for (int i = 0; i < 4; ++i)
                curveButtons[i].setToggleState (juce::roundToInt (v) == i, juce::dontSendNotification);
        });
    curveAtt->sendInitialUpdate();

    rateLabel.setText ("RATE", juce::dontSendNotification);
    rateLabel.setJustificationType (juce::Justification::centred);
    rateLabel.setFont (juce::FontOptions (12.0f, juce::Font::bold));
    addAndMakeVisible (rateLabel);
    for (int i = 0; i < noripump::numRates; ++i)
        rateBox.addItem (noripump::rates[i].name, i + 1);
    rateBox.setJustificationType (juce::Justification::centred);
    addAndMakeVisible (rateBox);
    rateAtt = std::make_unique<juce::AudioProcessorValueTreeState::ComboBoxAttachment> (processor.apvts, ParamIDs::rate, rateBox);

    addAndMakeVisible (lowOnly);
    lowAtt = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment> (processor.apvts, ParamIDs::lowOnly, lowOnly);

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
    addAndMakeVisible (curve);
    info.setFont (juce::FontOptions (12.0f, juce::Font::bold));
    info.setColour (juce::Label::textColourId, Colours::text.withAlpha (0.8f));
    info.setJustificationType (juce::Justification::centred);
    addAndMakeVisible (info);

    pump.slider.setTooltip ("これ1つでダッキングの深さと戻りの長さが連動します(50% で約 −6dB)");
    curveButtons[0].setTooltip ("なめらかに戻る(Future Bass・Lo-fi 向け)");
    curveButtons[1].setTooltip ("すぐ戻り始める、キックのサイドチェインらしい形(EDM 向け)");
    curveButtons[2].setTooltip ("下がったまま粘ってから戻る(ゲート・刻み向け)");
    rateBox.setTooltip ("ダッキングをくり返す長さ(1/4 = 1拍ごと)");
    lowOnly.setTooltip ("FREQ より下の帯域だけダッキング(ベースだけ揺らしてボーカル・ハイハットは残す)");

   #if NORIPUMP_PRO
    curve.onDrawStart = [this]
    {
        for (auto* id : { ParamIDs::curve, ParamIDs::release, ParamIDs::tension })
            if (auto* prm = processor.apvts.getParameter (id)) prm->beginChangeGesture();
    };
    curve.onDraw = [this] (float end, float t)
    {
        const float h = processor.apvts.getRawParameterValue (ParamIDs::hold)->load();
        setParam (ParamIDs::curve, (float) noripump::Custom);
        setParam (ParamIDs::release, juce::jlimit (0.05f, 0.95f, end - h));
        setParam (ParamIDs::tension, t);
    };
    curve.onDrawEnd = [this]
    {
        for (auto* id : { ParamIDs::curve, ParamIDs::release, ParamIDs::tension })
            if (auto* prm = processor.apvts.getParameter (id)) prm->endChangeGesture();
    };
    curve.setTooltip ("ドラッグでカーブを描けます(横: 戻りきる位置 / 縦: 上ほど粘る)");
    curve.setMouseCursor (juce::MouseCursor::CrosshairCursor);
   #else
    for (auto* k : { &hold, &release, &tension, &xover })
    {
        k->slider.setEnabled (false);
        k->slider.setTooltip ("Pro 版で使えます");
    }
    curveButtons[3].setEnabled (false);
    curveButtons[3].setTooltip ("カーブ描画(Custom)は Pro 版で使えます");
    rateBox.setEnabled (false);
    rateBox.setTooltip ("拍の長さの選択は Pro 版で使えます(無料版は 1/4 固定)");
    lowOnly.setEnabled (false);
    lowOnly.setTooltip ("低域だけダッキングは Pro 版で使えます");
   #endif

    setSize (720, 400);
    startTimerHz (30);
}

NoriPumpEditor::~NoriPumpEditor()
{
    stopTimer();
    setLookAndFeel (nullptr);
}

void NoriPumpEditor::setParam (const char* id, float value)
{
    if (auto* prm = processor.apvts.getParameter (id))
        prm->setValueNotifyingHost (prm->convertTo0to1 (value));
}

void NoriPumpEditor::timerCallback()
{
    const auto p = processor.getEffectiveParams();
    const float g = processor.getGain();
    curve.update (p, processor.getPhase(), g, processor.getTempo(), processor.isHostPlaying());

    const float depth = noripump::depthFor (p.amount);
    pump.slider.getProperties().set ("pulse", depth > 0.0f ? (1.0f - g) / depth : 0.0f);
    pump.slider.repaint();

    const bool custom = p.curve == noripump::Custom;
    for (auto* k : { &hold, &release, &tension })
        k->slider.setAlpha (custom ? 1.0f : 0.45f);
    xover.slider.setAlpha (p.lowOnly ? 1.0f : 0.45f);

    info.setText (p.amount <= 0.001f ? juce::String ("OFF")
                                     : "DEPTH " + juce::String (noripump::depthDb (p.amount), 1) + " dB" + (p.lowOnly ? "  (LOW)" : ""),
                  juce::dontSendNotification);
}

void NoriPumpEditor::addKnob (Knob& k, const char* paramId, const juce::String& name, bool big)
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

void NoriPumpEditor::paint (juce::Graphics& g)
{
    g.fillAll (Colours::bg);
    g.setColour (Colours::accent);
    g.setFont (juce::FontOptions (24.0f, juce::Font::bold));
    g.drawText (JucePlugin_Name, 20, 10, 300, 30, juce::Justification::centredLeft);
    g.setColour (Colours::text.withAlpha (0.5f));
    g.setFont (juce::FontOptions (12.0f));
    g.drawText ("one-knob tempo-synced pump", 20, 36, 300, 16, juce::Justification::centredLeft);

    auto body = getLocalBounds().toFloat().reduced (12.0f).withTrimmedTop (50.0f);
    g.setColour (Colours::panel);
    g.fillRoundedRectangle (body, 8.0f);

    g.setColour (Colours::text.withAlpha (0.55f));
    g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
   #if NORIPUMP_PRO
    g.drawText ("DETAIL", 28, 266, 200, 14, juce::Justification::centredLeft);
   #else
    g.drawText ("DETAIL  -  PRO", 28, 266, 200, 14, juce::Justification::centredLeft);
   #endif
    g.setColour (Colours::text.withAlpha (0.08f));
    g.drawHorizontalLine (260, 28.0f, (float) getWidth() - 28.0f);
}

void NoriPumpEditor::resized()
{
    presetBox.setBounds (getWidth() - 220, 18, 200, 24);

    auto area = getLocalBounds().reduced (24).withTrimmedTop (52);

    // 上段: カーブ表示 / 大ノブ / カーブ切替+OUTPUT
    auto top = area.removeFromTop (182);
    curve.setBounds (top.removeFromLeft (290).reduced (2, 6));
    top.removeFromLeft (8);
    auto big = top.removeFromLeft (170);
    pump.label.setBounds (big.removeFromTop (18));
    info.setBounds (big.removeFromBottom (16));
    pump.slider.setBounds (big);
    top.removeFromLeft (8);
    auto right = top.reduced (0, 6);
    auto grid = right.removeFromTop (64); // 2×2 のカーブ切替
    const int bw = grid.getWidth() / 2;
    for (int i = 0; i < 4; ++i)
        curveButtons[i].setBounds (grid.getX() + (i % 2) * bw, grid.getY() + (i / 2) * 32, bw, 32);
    auto outCell = right.withTrimmedTop (4);
    output.label.setBounds (outCell.removeFromTop (16));
    output.slider.setBounds (outCell);

    // 下段: Pro の詳細
    area.removeFromTop (30);
    auto bottom = area;
    const int w = bottom.getWidth() / 6;
    auto rc = bottom.removeFromLeft (w);
    rateLabel.setBounds (rc.removeFromTop (14));
    rateBox.setBounds (rc.withSizeKeepingCentre (90, 28));
    for (auto* k : { &hold, &release, &tension })
    {
        auto cell = bottom.removeFromLeft (w);
        k->label.setBounds (cell.removeFromTop (14));
        k->slider.setBounds (cell);
    }
    auto lc = bottom.removeFromLeft (w);
    lowOnly.setBounds (lc.withSizeKeepingCentre (100, 28));
    auto xc = bottom;
    xover.label.setBounds (xc.removeFromTop (14));
    xover.slider.setBounds (xc);
}
