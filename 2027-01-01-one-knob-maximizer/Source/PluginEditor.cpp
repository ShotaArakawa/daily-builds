#include "PluginEditor.h"

namespace Colours
{
    const juce::Colour bg     { 0xff120f14 };
    const juce::Colour panel  { 0xff1d1820 };
    const juce::Colour accent { 0xffff5f7e }; // ローズ(メイン・出力)
    const juce::Colour good   { 0xff4fe08a }; // 緑(目標どおり)
    const juce::Colour low    { 0xff4fb3ff }; // 青(目標より小さい)
    const juce::Colour warn   { 0xffffb547 }; // 琥珀(目標より大きい・リミッター)
    const juce::Colour clip   { 0xffb48cff }; // 紫(クリップ)
    const juce::Colour text   { 0xfff4eef2 };
}

AtsuLookAndFeel::AtsuLookAndFeel()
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

void AtsuLookAndFeel::drawRotarySlider (juce::Graphics& g, int x, int y, int w, int h, float pos,
                                        float startAngle, float endAngle, juce::Slider& s)
{
    auto bounds = juce::Rectangle<float> ((float) x, (float) y, (float) w, (float) h).reduced (6.0f);
    const float radius = juce::jmin (bounds.getWidth(), bounds.getHeight()) * 0.5f;
    const auto centre = bounds.getCentre();
    const float angle = startAngle + pos * (endAngle - startAngle);
    const bool big = radius > 50.0f;
    const bool bipolar = s.getProperties().contains ("bipolar");
    const auto col = s.isEnabled() ? Colours::accent : Colours::text.withAlpha (0.22f);
    const float stroke = big ? 10.0f : 4.0f;

    juce::Path track, value;
    track.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, startAngle, endAngle, true);
    const float from = bipolar ? (startAngle + endAngle) * 0.5f : startAngle;
    value.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, juce::jmin (from, angle), juce::jmax (from, angle), true);
    g.setColour (Colours::bg.brighter (0.12f));
    g.strokePath (track, juce::PathStrokeType (stroke, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));
    if (big && s.isEnabled())
    {
        // 大ノブはリング自体を目標との差の色に(緑 = 目標どおり)
        const auto ring = (juce::Colour) (juce::uint32) (int) s.getProperties().getWithDefault ("ring", (int) Colours::accent.getARGB());
        g.setGradientFill (juce::ColourGradient (Colours::accent, bounds.getBottomLeft(), ring, bounds.getTopRight(), false));
    }
    else
        g.setColour (col);
    g.strokePath (value, juce::PathStrokeType (stroke, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));

    // 大ノブはリミッターがかかるほど「押しつぶされる」キャップ
    const float squash = big ? (float) s.getProperties().getWithDefault ("squash", 0.0f) : 0.0f;
    const auto cap = juce::Rectangle<float> (radius * (1.45f + 0.06f * squash), radius * (1.45f - 0.08f * squash)).withCentre (centre);
    if (big && s.isEnabled())
    {
        g.setColour (Colours::accent.withAlpha (0.06f + 0.25f * squash));
        g.fillEllipse (cap.expanded (5.0f + 6.0f * squash));
    }
    g.setGradientFill (juce::ColourGradient (Colours::panel.brighter (0.32f), cap.getTopLeft(),
                                             Colours::panel.darker (0.25f), cap.getBottomRight(), false));
    g.fillEllipse (cap);
    juce::Path pointer;
    pointer.addRoundedRectangle (-1.75f, -radius * 0.7f, 3.5f, radius * 0.32f, 1.75f);
    g.setColour (s.isEnabled() ? Colours::text : Colours::text.withAlpha (0.3f));
    g.fillPath (pointer, juce::AffineTransform::rotation (angle).translated (centre));
}

void AtsuLookAndFeel::drawButtonBackground (juce::Graphics& g, juce::Button& b, const juce::Colour&, bool over, bool)
{
    const auto r = b.getLocalBounds().toFloat().reduced (2.0f);
    const auto on = b.getProperties().contains ("warm") ? Colours::warn : Colours::accent;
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

    const auto plot = b.reduced (10.0f, 18.0f).withTrimmedBottom (4.0f);
    const auto yOf = [&] (float db) { return plot.getBottom() - plot.getHeight() * juce::jlimit (0.0f, 1.0f, (db + 36.0f) / 36.0f); };

    g.setFont (juce::FontOptions (9.0f));
    for (float d : { -30.0f, -24.0f, -18.0f, -12.0f, -6.0f })
    {
        const float y = yOf (d);
        g.setColour (Colours::text.withAlpha (0.06f));
        g.drawHorizontalLine ((int) y, plot.getX(), plot.getRight());
        g.setColour (Colours::text.withAlpha (0.28f));
        g.drawText (juce::String ((int) d), juce::Rectangle<float> (plot.getRight() - 24.0f, y - 10.0f, 24.0f, 10.0f), juce::Justification::centredRight);
    }
    // 天井の線
    {
        const float y = yOf (ceiling);
        g.setColour (Colours::accent.withAlpha (0.55f));
        const float dashes[] = { 4.0f, 3.0f };
        g.drawDashedLine (juce::Line<float> (plot.getX(), y, plot.getRight(), y), dashes, 2, 1.0f);
        g.setFont (juce::FontOptions (9.0f, juce::Font::bold));
        g.drawText ("CEILING " + juce::String (ceiling, 1), juce::Rectangle<float> (plot.getX() + 2.0f, y + 2.0f, 90.0f, 10.0f), juce::Justification::centredLeft);
    }

    const int points = 480;
    const int w = processor.getHistoryWriteIndex();
    const float dx = plot.getWidth() / (float) (points - 1);
    auto at = [&] (int i) { return processor.getHistory (w - (points - 1) + i); };

    // 出力(塗り)
    juce::Path out;
    out.startNewSubPath (plot.getX(), plot.getBottom());
    for (int i = 0; i < points; ++i)
        out.lineTo (plot.getX() + dx * (float) i, yOf (at (i).outDb));
    out.lineTo (plot.getRight(), plot.getBottom());
    out.closeSubPath();
    g.setColour ((isBypassed ? Colours::text : Colours::accent).withAlpha (0.35f));
    g.fillPath (out);

    // 入力(線)
    juce::Path in;
    for (int i = 0; i < points; ++i)
    {
        const float x = plot.getX() + dx * (float) i, y = yOf (at (i).inDb);
        if (i == 0) in.startNewSubPath (x, y); else in.lineTo (x, y);
    }
    g.setColour (Colours::text.withAlpha (0.45f));
    g.strokePath (in, juce::PathStrokeType (1.2f));

    // リミッター(上から下がる琥珀の帯、0〜−12dB)とクリップ(紫の点)
    for (int i = 0; i < points; ++i)
    {
        const auto h = at (i);
        const float x = plot.getX() + dx * (float) i;
        if (h.grDb < -0.05f)
        {
            g.setColour (Colours::warn.withAlpha (0.8f));
            g.drawVerticalLine ((int) x, plot.getY(), plot.getY() + plot.getHeight() * juce::jlimit (0.0f, 1.0f, -h.grDb / 12.0f) * 0.4f);
        }
        if (h.clipDb > 0.01f)
        {
            g.setColour (Colours::clip.withAlpha (juce::jlimit (0.2f, 1.0f, h.clipDb * 4.0f)));
            g.fillRect (x - 0.5f, plot.getBottom() + 2.0f, 1.5f, 3.0f);
        }
    }

    g.setFont (juce::FontOptions (9.0f, juce::Font::bold));
    const auto head = juce::Rectangle<float> (b.getX() + 10.0f, b.getY() + 2.0f, b.getWidth() - 20.0f, 14.0f);
    if (isBypassed)
    {
        g.setColour (Colours::text.withAlpha (0.45f));
        g.drawText ("BEFORE: listening to the dry signal", head, juce::Justification::centredLeft);
    }
    else
    {
        g.setColour (Colours::text.withAlpha (0.55f));
        g.drawText ("IN", head, juce::Justification::centredLeft);
        g.setColour (Colours::accent);
        g.drawText ("OUT", head.withTrimmedLeft (22.0f), juce::Justification::centredLeft);
        g.setColour (Colours::clip);
        g.drawText ("CLIP", head.withTrimmedLeft (52.0f), juce::Justification::centredLeft);
        g.setColour (Colours::warn);
        g.drawText ("LIMIT", head, juce::Justification::centredRight);
    }
}

// ---------------------------------------------------------------------------

juce::Colour LoudPanel::colourFor (float shortTerm, float target)
{
    if (shortTerm < -60.0f) return Colours::text.withAlpha (0.4f);
    const float d = shortTerm - target;
    if (std::abs (d) <= 1.0f) return Colours::good;
    return d < 0.0f ? Colours::low : Colours::warn;
}

void LoudPanel::paint (juce::Graphics& g)
{
    const auto b = getLocalBounds().toFloat().reduced (2.0f);
    g.setColour (Colours::bg);
    g.fillRoundedRectangle (b, 6.0f);
    auto r = b.reduced (12.0f, 8.0f);

    const bool has = loud.shortTerm > -60.0f;
    const auto col = colourFor (loud.shortTerm, target);
    g.setColour (col.withAlpha (0.5f));
    g.drawRoundedRectangle (b, 6.0f, 1.5f);

    g.setColour (Colours::text.withAlpha (0.5f));
    g.setFont (juce::FontOptions (10.0f, juce::Font::bold));
    g.drawText ("SHORT-TERM LUFS (OUT)", r.removeFromTop (14.0f), juce::Justification::centredLeft);

    g.setColour (col);
    g.setFont (juce::FontOptions (40.0f, juce::Font::bold));
    g.drawText (has ? juce::String (loud.shortTerm, 1) : juce::String ("--.-"), r.removeFromTop (44.0f), juce::Justification::centredLeft);

    // 目標との差のバー(−6〜+6 LU)
    auto bar = r.removeFromTop (10.0f).reduced (0.0f, 2.0f);
    g.setColour (Colours::text.withAlpha (0.08f));
    g.fillRoundedRectangle (bar, 3.0f);
    const float cx = bar.getCentreX();
    g.setColour (Colours::good.withAlpha (0.25f));
    g.fillRect (juce::Rectangle<float> (cx - bar.getWidth() / 12.0f, bar.getY(), bar.getWidth() / 6.0f, bar.getHeight()));
    if (has)
    {
        const float d = juce::jlimit (-6.0f, 6.0f, loud.shortTerm - target);
        const float x = cx + d / 6.0f * bar.getWidth() * 0.5f;
        g.setColour (col);
        g.fillRoundedRectangle (juce::Rectangle<float> (x - 3.0f, bar.getY() - 2.0f, 6.0f, bar.getHeight() + 4.0f), 2.0f);
    }
    r.removeFromTop (4.0f);

    g.setFont (juce::FontOptions (12.0f, juce::Font::bold));
    juce::String msg;
    if (! has) msg = "play your song...";
    else
    {
        const float d = loud.shortTerm - target;
        if (std::abs (d) <= 1.0f) msg = "ON TARGET";
        else if (d < 0.0f) msg = juce::String (d, 1) + " LU  -  turn ATSU up";
        else msg = "+" + juce::String (d, 1) + " LU  -  will be turned down";
    }
    g.setColour (col);
    g.drawText (msg, r.removeFromTop (18.0f), juce::Justification::centredLeft);

    g.setFont (juce::FontOptions (11.0f));
    g.setColour (Colours::text.withAlpha (0.7f));
    auto row = [&] (const juce::String& k, const juce::String& v, juce::Colour c)
    {
        auto line = r.removeFromTop (16.0f);
        g.setColour (Colours::text.withAlpha (0.5f));
        g.drawText (k, line, juce::Justification::centredLeft);
        g.setColour (c);
        g.drawText (v, line, juce::Justification::centredRight);
    };
    row ("TARGET", juce::String (target, 0) + " LUFS", Colours::text.withAlpha (0.85f));
    row ("INTEGRATED", loud.integrated > -60.0f ? juce::String (loud.integrated, 1) + " LUFS" : juce::String ("-"), Colours::text.withAlpha (0.85f));
    const bool over = loud.truePeak > ceiling + 0.1f;
    row ("TRUE PEAK MAX", loud.truePeak > -90.0f ? juce::String (loud.truePeak, 1) + " dBTP" : juce::String ("-"),
         over ? Colours::warn : Colours::text.withAlpha (0.85f));
    if (match)
        row ("MATCH (listening)", juce::String (loud.matchDb, 1) + " dB", Colours::warn);
}

// ---------------------------------------------------------------------------

AtsuEditor::AtsuEditor (AtsuProcessor& p)
    : AudioProcessorEditor (p), processor (p), history (p)
{
    setLookAndFeel (&lnf);

    addKnob (amount,  ParamIDs::atsu,    "ATSU", true);
    addKnob (ceiling, ParamIDs::ceiling, "CEILING");
    addKnob (release, ParamIDs::release, "RELEASE");
    addKnob (width,   ParamIDs::width,   "WIDTH");
    width.slider.getProperties().set ("bipolar", true);
    amount.slider.setTextBoxStyle (juce::Slider::TextBoxBelow, false, 140, 18);
    amount.slider.setDoubleClickReturnValue (true, 0.0);

    addToggle (abButton, abAtt, ParamIDs::before, "BEFORE", "AFTER", false);
    addToggle (matchButton, matchAtt, ParamIDs::match, "MATCH: ON", "MATCH: OFF", true);

    // スタイル(3つのボタン)
    const char* names[] = { "CLEAN", "SMOOTH", "LOUD" };
    for (int i = 0; i < 3; ++i)
    {
        auto& b = styleButtons[(size_t) i];
        b.setButtonText (names[i]);
        b.setClickingTogglesState (false);
        b.onClick = [this, i] { if (styleAtt) styleAtt->setValueAsCompleteGesture ((float) i); };
        addAndMakeVisible (b);
    }
    styleAtt = std::make_unique<juce::ParameterAttachment> (*processor.apvts.getParameter (ParamIDs::style),
        [this] (float v)
        {
            for (int i = 0; i < 3; ++i)
                styleButtons[(size_t) i].setToggleState (juce::roundToInt (v) == i, juce::dontSendNotification);
        });
    styleAtt->sendInitialUpdate();
    styleLabel.setText ("STYLE", juce::dontSendNotification);
    styleLabel.setJustificationType (juce::Justification::centred);
    styleLabel.setFont (juce::FontOptions (12.0f, juce::Font::bold));
    addAndMakeVisible (styleLabel);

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

    for (int i = 0; i < numLoudTargets; ++i)
        targetBox.addItem (loudTargets[i].name, i + 1);
    targetAtt = std::make_unique<juce::AudioProcessorValueTreeState::ComboBoxAttachment> (processor.apvts, ParamIDs::target, targetBox);
    addAndMakeVisible (targetBox);

    resetButton.setButtonText ("RESET");
    resetButton.onClick = [this] { processor.requestLoudnessReset(); };
    addAndMakeVisible (resetButton);

    learnButton.setButtonText ("AUTO TARGET");
    learnButton.onClick = [this]
    {
        if (processor.getLearnState() == AtsuProcessor::LearnState::recording) processor.cancelLearning();
        else processor.startLearning();
    };
    addAndMakeVisible (learnButton);

    addAndMakeVisible (history);
    addAndMakeVisible (loudPanel);
    for (auto* l : { &info, &learnInfo })
    {
        l->setFont (juce::FontOptions (12.0f, juce::Font::bold));
        l->setColour (juce::Label::textColourId, Colours::text.withAlpha (0.8f));
        l->setJustificationType (juce::Justification::centred);
        addAndMakeVisible (*l);
    }
    learnInfo.setFont (juce::FontOptions (11.0f));
    learnInfo.setJustificationType (juce::Justification::centredLeft);

    amount.slider.setTooltip ("回すほど音圧が上がります(+0〜+18dB)。天井(初期値 -1dBTP)は超えません。ダブルクリックで 0");
    abButton.setTooltip ("原音(BEFORE)とかけた音(AFTER)を切り替えて聴き比べ(遅延をそろえ、10ms でなめらかに切替)");
    matchButton.setTooltip ("かけた音を原音と同じ大きさまで下げて聴く確認用(大きい方が良く聞こえる錯覚を防ぐ)。書き出す前に OFF にしてください");
    targetBox.setTooltip ("目標のラウドネス。メーターの色(緑 = 目標どおり)と AUTO TARGET に使います");
    resetButton.setTooltip ("INTEGRATED と TRUE PEAK MAX を測り直す");
    ceiling.slider.setTooltip ("天井(トゥルーピーク)。配信向けは -1dBTP が目安");
    release.slider.setTooltip ("リミッターの戻りの速さ。短いほど大きく、長いほど自然");
    width.slider.setTooltip ("ステレオの広がり(0% = モノ、100% = そのまま、200% = 2倍)");
    learnButton.setTooltip ("曲のいちばん盛り上がる所を 8 秒流すと、目標のラウドネスになる ATSU を自動で探して合わせます");

   #if ! ATSU_PRO
    for (auto* k : { &ceiling, &release, &width })
    {
        k->slider.setEnabled (false);
        k->slider.setTooltip ("Pro 版で使えます");
    }
    for (auto& b : styleButtons) { b.setEnabled (false); b.setTooltip ("Pro 版で使えます(無料版は SMOOTH)"); }
    learnButton.setEnabled (false);
    learnButton.setTooltip ("Pro 版で使えます");
   #endif

    setSize (800, 440);
    startTimerHz (30);
}

AtsuEditor::~AtsuEditor()
{
    stopTimer();
    setLookAndFeel (nullptr);
}

void AtsuEditor::addToggle (juce::TextButton& b, std::unique_ptr<juce::ParameterAttachment>& att, const char* paramId,
                            const juce::String& onText, const juce::String& offText, bool warm)
{
    b.setClickingTogglesState (false);
    if (warm) b.getProperties().set ("warm", true);
    addAndMakeVisible (b);
    auto* bp = &b;
    auto* ap = &att;
    b.onClick = [bp, ap] { if (*ap) (*ap)->setValueAsCompleteGesture (bp->getToggleState() ? 0.0f : 1.0f); };
    att = std::make_unique<juce::ParameterAttachment> (*processor.apvts.getParameter (paramId),
        [bp, onText, offText] (float v)
        {
            const bool on = v > 0.5f;
            bp->setToggleState (on, juce::dontSendNotification);
            bp->setButtonText (on ? onText : offText);
        });
    att->sendInitialUpdate();
}

void AtsuEditor::timerCallback()
{
    const auto p = processor.getEffectiveParams();
    if (p.match != matchOn) { matchOn = p.match; repaint(); }
    history.setState (p.bypass, p.ceilingDb);
    history.repaint();

    const auto loud = processor.getLoudness();
    const float target = processor.getTargetLufs();
    loudPanel.setValues (loud, target, p.ceilingDb, p.match);
    loudPanel.repaint();

    float minGr = 0.0f;
    const int w = processor.getHistoryWriteIndex();
    for (int i = 0; i < 16; ++i) minGr = juce::jmin (minGr, processor.getHistory (w - i).grDb);
    amount.slider.getProperties().set ("squash", p.bypass ? 0.0f : juce::jlimit (0.0f, 1.0f, -minGr / 10.0f));
    amount.slider.getProperties().set ("ring", (int) LoudPanel::colourFor (loud.shortTerm, target).getARGB());
    amount.slider.repaint();

    info.setText (p.bypass ? juce::String ("BYPASSED")
                           : (minGr < -0.05f ? "LIMIT " + juce::String (minGr, 1) + " dB" : juce::String ("LIMIT  -")),
                  juce::dontSendNotification);
    info.setColour (juce::Label::textColourId, minGr < -0.05f && ! p.bypass ? Colours::warn : Colours::text.withAlpha (0.5f));

    // AUTO TARGET の状態
    switch (processor.getLearnState())
    {
        case AtsuProcessor::LearnState::recording:
            learnButton.setButtonText ("LISTENING " + juce::String (juce::roundToInt (processor.getLearnProgress() * 100.0f)) + "%");
            learnInfo.setText ("play the loudest part (8 s). click to cancel", juce::dontSendNotification);
            break;
        case AtsuProcessor::LearnState::analyzing:
            learnButton.setButtonText ("ANALYZING...");
            break;
        case AtsuProcessor::LearnState::done:
        {
            const auto r = processor.getLearnResult();
            if (auto* a = processor.apvts.getParameter (ParamIDs::atsu))
                a->setValueNotifyingHost (a->convertTo0to1 (r.amount));
            learnInfo.setText (r.reached ? "ATSU " + juce::String (juce::roundToInt (r.amount * 100.0f)) + "%  ->  " + juce::String (r.lufs, 1) + " LUFS"
                                         : (r.amount >= 1.0f ? "max ATSU reaches " + juce::String (r.lufs, 1) + " LUFS (try LOUD)"
                                                             : "already louder than target (" + juce::String (r.lufs, 1) + " LUFS)"),
                               juce::dontSendNotification);
            processor.acknowledgeLearnResult();
            learnButton.setButtonText ("AUTO TARGET");
            break;
        }
        case AtsuProcessor::LearnState::idle:
        default:
            learnButton.setButtonText ("AUTO TARGET");
            break;
    }
}

void AtsuEditor::addKnob (Knob& k, const char* paramId, const juce::String& name, bool big)
{
    k.slider.setSliderStyle (juce::Slider::RotaryHorizontalVerticalDrag);
    k.slider.setTextBoxStyle (juce::Slider::TextBoxBelow, false, 90, 18);
    k.slider.setColour (juce::Slider::textBoxOutlineColourId, juce::Colours::transparentBlack);
    k.label.setText (name, juce::dontSendNotification);
    k.label.setJustificationType (juce::Justification::centred);
    k.label.setFont (juce::FontOptions (big ? 15.0f : 12.0f, juce::Font::bold));
    addAndMakeVisible (k.slider);
    addAndMakeVisible (k.label);
    k.attachment = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment> (processor.apvts, paramId, k.slider);
}

void AtsuEditor::paint (juce::Graphics& g)
{
    g.fillAll (Colours::bg);
    g.setColour (Colours::accent);
    g.setFont (juce::FontOptions (24.0f, juce::Font::bold));
    g.drawText (JucePlugin_Name, 20, 10, 300, 30, juce::Justification::centredLeft);
    g.setColour (Colours::text.withAlpha (0.5f));
    g.setFont (juce::FontOptions (12.0f));
    g.drawText ("one-knob maximizer: louder, never over the ceiling", 20, 36, 360, 16, juce::Justification::centredLeft);

    auto body = getLocalBounds().toFloat().reduced (12.0f).withTrimmedTop (50.0f);
    g.setColour (Colours::panel);
    g.fillRoundedRectangle (body, 8.0f);
    if (matchOn)
    {
        g.setColour (Colours::warn);
        g.drawRoundedRectangle (body, 8.0f, 2.0f);
        g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
        g.drawText ("MATCH ON - turn off before export", getWidth() - 470, 20, 240, 20, juce::Justification::centredRight);
    }

    g.setColour (Colours::text.withAlpha (0.55f));
    g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
   #if ATSU_PRO
    g.drawText ("DETAIL", 28, 292, 200, 14, juce::Justification::centredLeft);
   #else
    g.drawText ("DETAIL  -  PRO   (free: -1 dBTP / 80 ms / SMOOTH / 100%)", 28, 292, 420, 14, juce::Justification::centredLeft);
   #endif
    g.setColour (Colours::text.withAlpha (0.08f));
    g.drawHorizontalLine (286, 28.0f, (float) getWidth() - 28.0f);
}

void AtsuEditor::resized()
{
    presetBox.setBounds (getWidth() - 220, 18, 200, 24);

    auto area = getLocalBounds().reduced (24).withTrimmedTop (52);

    // 上段: 流れる表示 / 大ノブ + BEFORE-AFTER・MATCH / ラウドネス
    auto top = area.removeFromTop (208);
    history.setBounds (top.removeFromLeft (270).reduced (2, 4));
    top.removeFromLeft (8);
    auto mid = top.removeFromLeft (190);
    amount.label.setBounds (mid.removeFromTop (18));
    auto btns = mid.removeFromBottom (30);
    abButton.setBounds (btns.removeFromLeft (btns.getWidth() / 2).reduced (2, 0));
    matchButton.setBounds (btns.reduced (2, 0));
    info.setBounds (mid.removeFromBottom (16));
    amount.slider.setBounds (mid);
    top.removeFromLeft (8);
    auto right = top.reduced (0, 4);
    auto tgt = right.removeFromTop (26);
    resetButton.setBounds (tgt.removeFromRight (64).reduced (2, 0));
    targetBox.setBounds (tgt.reduced (2, 0));
    right.removeFromTop (4);
    loudPanel.setBounds (right);

    // 下段: Pro の詳細
    area.removeFromTop (34);
    auto bottom = area;
    auto learn = bottom.removeFromRight (190);
    learnButton.setBounds (learn.removeFromTop (34).reduced (4, 2));
    learnInfo.setBounds (learn.removeFromTop (40).reduced (4, 0));
    const int w = bottom.getWidth() / 4;
    for (auto* k : { &ceiling, &release })
    {
        auto cell = bottom.removeFromLeft (w);
        k->label.setBounds (cell.removeFromTop (14));
        k->slider.setBounds (cell);
    }
    auto st = bottom.removeFromLeft (w + 10);
    styleLabel.setBounds (st.removeFromTop (14));
    st = st.withSizeKeepingCentre (st.getWidth() - 8, 84);
    for (auto& b : styleButtons)
        b.setBounds (st.removeFromTop (28).reduced (0, 2));
    auto cell = bottom;
    width.label.setBounds (cell.removeFromTop (14));
    width.slider.setBounds (cell);
}
