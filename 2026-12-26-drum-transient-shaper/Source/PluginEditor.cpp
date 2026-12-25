#include "PluginEditor.h"

namespace Colours
{
    const juce::Colour bg     { 0xff15110f };
    const juce::Colour panel  { 0xff211a17 };
    const juce::Colour accent { 0xffff6b57 }; // 朱色(持ち上げ)
    const juce::Colour sub    { 0xff5ab8ff }; // 青(下げ・Pro の詳細)
    const juce::Colour text   { 0xfff4eee9 };
}

HajikiLookAndFeel::HajikiLookAndFeel()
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
}

void HajikiLookAndFeel::drawRotarySlider (juce::Graphics& g, int x, int y, int w, int h, float pos,
                                          float startAngle, float endAngle, juce::Slider& s)
{
    auto bounds = juce::Rectangle<float> ((float) x, (float) y, (float) w, (float) h).reduced (6.0f);
    const float radius = juce::jmin (bounds.getWidth(), bounds.getHeight()) * 0.5f;
    const auto centre = bounds.getCentre();
    const float angle = startAngle + pos * (endAngle - startAngle);
    const bool big = radius > 50.0f;
    const bool bipolar = s.getProperties().contains ("bipolar");
    auto base = s.getProperties().contains ("sub") ? Colours::sub : Colours::accent;
    if (bipolar && big && pos < 0.5f) base = Colours::sub; // 大ノブは丸める側で青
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

    // 大ノブは今のゲインの動きに合わせて「はじく」キャップ
    const float kick = big ? (float) s.getProperties().getWithDefault ("kick", 0.0f) : 0.0f;
    const auto cap = juce::Rectangle<float> (radius * (1.45f + 0.10f * kick), radius * (1.45f + 0.10f * kick)).withCentre (centre);
    if (big && s.isEnabled())
    {
        g.setColour (col.withAlpha (0.08f + 0.3f * std::abs (kick)));
        g.fillEllipse (cap.expanded (6.0f + 6.0f * std::abs (kick)));
    }
    g.setGradientFill (juce::ColourGradient (Colours::panel.brighter (0.3f), cap.getTopLeft(),
                                             Colours::panel.darker (0.25f), cap.getBottomRight(), false));
    g.fillEllipse (cap);
    juce::Path pointer;
    pointer.addRoundedRectangle (-1.75f, -radius * 0.7f, 3.5f, radius * 0.32f, 1.75f);
    g.setColour (s.isEnabled() ? Colours::text : Colours::text.withAlpha (0.3f));
    g.fillPath (pointer, juce::AffineTransform::rotation (angle).translated (centre));
}

void HajikiLookAndFeel::drawButtonBackground (juce::Graphics& g, juce::Button& b, const juce::Colour&, bool over, bool)
{
    const auto r = b.getLocalBounds().toFloat().reduced (2.0f);
    const auto on = b.getProperties().contains ("subOn") ? Colours::sub : Colours::accent;
    if (b.getToggleState())
        g.setColour (b.isEnabled() ? on : Colours::text.withAlpha (0.25f));
    else
        g.setColour (Colours::bg.brighter (over && b.isEnabled() ? 0.18f : 0.08f));
    g.fillRoundedRectangle (r, 5.0f);
    g.setColour (on.withAlpha (b.isEnabled() ? 0.35f : 0.1f));
    g.drawRoundedRectangle (r, 5.0f, 1.0f);
}

// ---------------------------------------------------------------------------

void HistoryView::paint (juce::Graphics& g)
{
    const auto b = getLocalBounds().toFloat().reduced (2.0f);
    g.setColour (Colours::bg);
    g.fillRoundedRectangle (b, 6.0f);

    const auto plot = b.reduced (10.0f, 18.0f);
    const float range = 15.0f; // ゲイン表示 ±15dB
    const float midY = plot.getCentreY();
    const auto yOfGain = [&] (float db) { return midY - plot.getHeight() * 0.5f * juce::jlimit (-1.0f, 1.0f, db / range); };

    // 目盛り
    g.setFont (juce::FontOptions (9.0f));
    for (float d : { -10.0f, -5.0f, 5.0f, 10.0f })
    {
        const float y = yOfGain (d);
        g.setColour (Colours::text.withAlpha (0.06f));
        g.drawHorizontalLine ((int) y, plot.getX(), plot.getRight());
        g.setColour (Colours::text.withAlpha (0.28f));
        g.drawText ((d > 0 ? "+" : "") + juce::String ((int) d), juce::Rectangle<float> (plot.getRight() - 22.0f, y - 10.0f, 22.0f, 10.0f), juce::Justification::centredRight);
    }
    g.setColour (Colours::text.withAlpha (0.18f));
    g.drawHorizontalLine ((int) midY, plot.getX(), plot.getRight());

    const int points = 480;
    const int w = processor.getHistoryWriteIndex();
    const float dx = plot.getWidth() / (float) (points - 1);

    // 入力の大きさ(中央から上下対称の薄い帯、−60〜0dB)
    juce::Path input;
    input.startNewSubPath (plot.getX(), midY);
    for (int i = 0; i < points; ++i)
    {
        const auto h = processor.getHistory (w - (points - 1) + i);
        const float a = juce::jlimit (0.0f, 1.0f, (h.peakDb + 60.0f) / 60.0f);
        input.lineTo (plot.getX() + dx * (float) i, midY - plot.getHeight() * 0.5f * a);
    }
    for (int i = points - 1; i >= 0; --i)
    {
        const auto h = processor.getHistory (w - (points - 1) + i);
        const float a = juce::jlimit (0.0f, 1.0f, (h.peakDb + 60.0f) / 60.0f);
        input.lineTo (plot.getX() + dx * (float) i, midY + plot.getHeight() * 0.5f * a);
    }
    input.closeSubPath();
    g.setColour (Colours::text.withAlpha (0.08f));
    g.fillPath (input);

    // ゲイン(持ち上げ = 朱色 / 下げ = 青)
    for (int i = 0; i < points; ++i)
    {
        const auto h = processor.getHistory (w - (points - 1) + i);
        const float x = plot.getX() + dx * (float) i;
        if (h.maxDb > 0.05f)
        {
            g.setColour (Colours::accent.withAlpha (bypassed ? 0.25f : 0.9f));
            g.drawVerticalLine ((int) x, yOfGain (h.maxDb), midY);
        }
        if (h.minDb < -0.05f)
        {
            g.setColour (Colours::sub.withAlpha (bypassed ? 0.25f : 0.9f));
            g.drawVerticalLine ((int) x, midY, yOfGain (h.minDb));
        }
    }

    g.setColour (Colours::text.withAlpha (0.45f));
    g.setFont (juce::FontOptions (9.0f, juce::Font::bold));
    const auto head = juce::Rectangle<float> (b.getX() + 10.0f, b.getY() + 2.0f, b.getWidth() - 20.0f, 14.0f);
    g.drawText (bypassed ? "GAIN  (BEFORE: listening to the dry signal)" : "GAIN  + attack/sustain up   - down", head, juce::Justification::centredLeft);
}

// ---------------------------------------------------------------------------

HajikiEditor::HajikiEditor (HajikiProcessor& p)
    : AudioProcessorEditor (p), processor (p), history (p)
{
    setLookAndFeel (&lnf);

    addKnob (punch,   ParamIDs::punch,   "PUNCH", true);
    addKnob (output,  ParamIDs::output,  "OUTPUT");
    addKnob (attack,  ParamIDs::attack,  "ATTACK");
    addKnob (sustain, ParamIDs::sustain, "SUSTAIN");
    addKnob (speed,   ParamIDs::speed,   "SPEED");
    addKnob (focusHz, ParamIDs::focusHz, "FREQ");
    addKnob (mix,     ParamIDs::mix,     "MIX");
    for (auto* k : { &attack, &sustain, &speed, &focusHz, &mix })
        k->slider.getProperties().set ("sub", true);
    for (auto* k : { &punch, &output, &attack, &sustain })
        k->slider.getProperties().set ("bipolar", true);
    punch.slider.setDoubleClickReturnValue (true, 0.0);

    // Before / After
    abButton.setClickingTogglesState (false);
    abButton.onClick = [this]
    {
        if (abAtt) abAtt->setValueAsCompleteGesture (abButton.getToggleState() ? 0.0f : 1.0f);
    };
    abButton.getProperties().set ("subOn", true);
    addAndMakeVisible (abButton);
    abAtt = std::make_unique<juce::ParameterAttachment> (*processor.apvts.getParameter (ParamIDs::before),
        [this] (float v)
        {
            const bool before = v > 0.5f;
            abButton.setToggleState (before, juce::dontSendNotification);
            abButton.setButtonText (before ? "BEFORE" : "AFTER");
        });
    abAtt->sendInitialUpdate();

    // FOCUS
    const char* names[] = { "FULL", "LOW", "HIGH" };
    for (int i = 0; i < 3; ++i)
    {
        auto& b = focusButtons[i];
        b.setButtonText (names[i]);
        b.setClickingTogglesState (false);
        b.getProperties().set ("subOn", true);
        b.onClick = [this, i] { if (focusAtt) focusAtt->setValueAsCompleteGesture ((float) i); };
        addAndMakeVisible (b);
    }
    focusAtt = std::make_unique<juce::ParameterAttachment> (*processor.apvts.getParameter (ParamIDs::focus),
        [this] (float v)
        {
            for (int i = 0; i < 3; ++i)
                focusButtons[i].setToggleState (juce::roundToInt (v) == i, juce::dontSendNotification);
        });
    focusAtt->sendInitialUpdate();
    focusLabel.setText ("FOCUS", juce::dontSendNotification);
    focusLabel.setJustificationType (juce::Justification::centred);
    focusLabel.setFont (juce::FontOptions (12.0f, juce::Font::bold));
    addAndMakeVisible (focusLabel);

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
    addAndMakeVisible (history);
    info.setFont (juce::FontOptions (12.0f, juce::Font::bold));
    info.setColour (juce::Label::textColourId, Colours::text.withAlpha (0.8f));
    info.setJustificationType (juce::Justification::centred);
    addAndMakeVisible (info);

    punch.slider.setTooltip ("右に回すとアタックが立ち(余韻は少し締まる)、左に回すと丸まります。ダブルクリックで 0");
    abButton.setTooltip ("原音(BEFORE)とかけた音(AFTER)を切り替えて聴き比べ(10ms でなめらかに切替)");
    output.slider.setTooltip ("かけた音(AFTER)の音量だけを調整。BEFORE は原音のまま");
    attack.slider.setTooltip ("PUNCH に足すアタックの量(+ で立てる / − で丸める)");
    sustain.slider.setTooltip ("PUNCH に足す余韻の量(+ で伸ばす / − で締める。ルームやタムの鳴りに)");
    speed.slider.setTooltip ("アタックとみなす長さ。短いほどクリック、長いほど胴鳴りまで持ち上がる");
    focusButtons[1].setTooltip ("FREQ より下だけにかける(キックの胴・ベースの頭)");
    focusButtons[2].setTooltip ("FREQ より上だけにかける(スネアのスナッピー・キックのクリック)");
    mix.slider.setTooltip ("原音と混ぜる割合(パラレル処理)");

   #if ! HAJIKI_PRO
    for (auto* k : { &attack, &sustain, &speed, &focusHz, &mix })
    {
        k->slider.setEnabled (false);
        k->slider.setTooltip ("Pro 版で使えます");
    }
    for (auto& b : focusButtons)
    {
        b.setEnabled (false);
        b.setTooltip ("低域だけ/高域だけは Pro 版で使えます");
    }
   #endif

    setSize (720, 400);
    startTimerHz (30);
}

HajikiEditor::~HajikiEditor()
{
    stopTimer();
    setLookAndFeel (nullptr);
}

void HajikiEditor::timerCallback()
{
    const auto p = processor.getEffectiveParams();
    history.setBypassed (p.bypass);
    history.repaint();

    const auto h = processor.getHistory (processor.getHistoryWriteIndex());
    const float g = std::abs (h.maxDb) > std::abs (h.minDb) ? h.maxDb : h.minDb;
    punch.slider.getProperties().set ("kick", p.bypass ? 0.0f : juce::jlimit (-1.0f, 1.0f, g / 10.0f));
    punch.slider.repaint();

    focusHz.slider.setAlpha (p.focus != hajiki::Full ? 1.0f : 0.45f);

    auto pctText = [] (float v) { const int i = juce::roundToInt (v * 100.0f); return (i > 0 ? "+" : "") + juce::String (i); };
    info.setText (p.bypass ? juce::String ("BYPASSED")
                           : "ATK " + pctText (p.attack) + "  SUS " + pctText (p.sustain),
                  juce::dontSendNotification);
}

void HajikiEditor::addKnob (Knob& k, const char* paramId, const juce::String& name, bool big)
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

void HajikiEditor::paint (juce::Graphics& g)
{
    g.fillAll (Colours::bg);
    g.setColour (Colours::accent);
    g.setFont (juce::FontOptions (24.0f, juce::Font::bold));
    g.drawText (JucePlugin_Name, 20, 10, 300, 30, juce::Justification::centredLeft);
    g.setColour (Colours::text.withAlpha (0.5f));
    g.setFont (juce::FontOptions (12.0f));
    g.drawText ("one-knob drum transient shaper", 20, 36, 300, 16, juce::Justification::centredLeft);

    auto body = getLocalBounds().toFloat().reduced (12.0f).withTrimmedTop (50.0f);
    g.setColour (Colours::panel);
    g.fillRoundedRectangle (body, 8.0f);

    g.setColour (Colours::text.withAlpha (0.55f));
    g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
   #if HAJIKI_PRO
    g.drawText ("DETAIL", 28, 266, 200, 14, juce::Justification::centredLeft);
   #else
    g.drawText ("DETAIL  -  PRO", 28, 266, 200, 14, juce::Justification::centredLeft);
   #endif
    g.setColour (Colours::text.withAlpha (0.08f));
    g.drawHorizontalLine (260, 28.0f, (float) getWidth() - 28.0f);
}

void HajikiEditor::resized()
{
    presetBox.setBounds (getWidth() - 220, 18, 200, 24);

    auto area = getLocalBounds().reduced (24).withTrimmedTop (52);

    // 上段: ゲイン表示 / 大ノブ / BEFORE-AFTER + OUTPUT
    auto top = area.removeFromTop (182);
    history.setBounds (top.removeFromLeft (310).reduced (2, 6));
    top.removeFromLeft (8);
    auto big = top.removeFromLeft (170);
    punch.label.setBounds (big.removeFromTop (18));
    info.setBounds (big.removeFromBottom (16));
    punch.slider.setBounds (big);
    top.removeFromLeft (8);
    auto right = top.reduced (0, 6);
    abButton.setBounds (right.removeFromTop (40).reduced (4, 0));
    auto outCell = right.withTrimmedTop (8);
    output.label.setBounds (outCell.removeFromTop (16));
    output.slider.setBounds (outCell);

    // 下段: Pro の詳細
    area.removeFromTop (30);
    auto bottom = area;
    const int w = bottom.getWidth() / 6;
    for (auto* k : { &attack, &sustain, &speed })
    {
        auto cell = bottom.removeFromLeft (w);
        k->label.setBounds (cell.removeFromTop (14));
        k->slider.setBounds (cell);
    }
    auto fc = bottom.removeFromLeft (w);
    focusLabel.setBounds (fc.removeFromTop (14));
    auto btns = fc.withSizeKeepingCentre (w - 8, 84);
    for (int i = 0; i < 3; ++i)
        focusButtons[i].setBounds (btns.getX(), btns.getY() + i * 28, btns.getWidth(), 28);
    for (auto* k : { &focusHz, &mix })
    {
        auto cell = bottom.removeFromLeft (w);
        k->label.setBounds (cell.removeFromTop (14));
        k->slider.setBounds (cell);
    }
}
