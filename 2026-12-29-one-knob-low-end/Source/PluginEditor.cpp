#include "PluginEditor.h"

namespace Colours
{
    const juce::Colour bg     { 0xff100f17 };
    const juce::Colour panel  { 0xff1a1826 };
    const juce::Colour accent { 0xffa98bff }; // 紫(倍音・メイン)
    const juce::Colour sub    { 0xff4fb3ff }; // 青(サブ)
    const juce::Colour warn   { 0xffffb547 }; // 琥珀(リミッター・PHONE)
    const juce::Colour text   { 0xfff0eef8 };
}

ZuunLookAndFeel::ZuunLookAndFeel()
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

void ZuunLookAndFeel::drawRotarySlider (juce::Graphics& g, int x, int y, int w, int h, float pos,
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
    const float stroke = big ? 10.0f : 4.0f;

    juce::Path track, value;
    track.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, startAngle, endAngle, true);
    const float from = bipolar ? (startAngle + endAngle) * 0.5f : startAngle;
    value.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, juce::jmin (from, angle), juce::jmax (from, angle), true);
    g.setColour (Colours::bg.brighter (0.12f));
    g.strokePath (track, juce::PathStrokeType (stroke, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));
    if (big && s.isEnabled())
    {
        // 大ノブは倍音(紫)→サブ(青)のグラデーション
        g.setGradientFill (juce::ColourGradient (Colours::sub, bounds.getBottomLeft(), Colours::accent, bounds.getTopRight(), false));
    }
    else
        g.setColour (col);
    g.strokePath (value, juce::PathStrokeType (stroke, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));

    // 大ノブは低音の大きさに合わせて「ズーン」と揺れるキャップ
    const float wob = big ? (float) s.getProperties().getWithDefault ("wob", 0.0f) : 0.0f;
    const auto cap = juce::Rectangle<float> (radius * (1.45f + 0.08f * wob), radius * (1.45f + 0.08f * wob)).withCentre (centre);
    if (big && s.isEnabled())
    {
        g.setColour (Colours::accent.withAlpha (0.06f + 0.3f * wob));
        g.fillEllipse (cap.expanded (5.0f + 8.0f * wob));
    }
    g.setGradientFill (juce::ColourGradient (Colours::panel.brighter (0.32f), cap.getTopLeft(),
                                             Colours::panel.darker (0.25f), cap.getBottomRight(), false));
    g.fillEllipse (cap);
    juce::Path pointer;
    pointer.addRoundedRectangle (-1.75f, -radius * 0.7f, 3.5f, radius * 0.32f, 1.75f);
    g.setColour (s.isEnabled() ? Colours::text : Colours::text.withAlpha (0.3f));
    g.fillPath (pointer, juce::AffineTransform::rotation (angle).translated (centre));
}

void ZuunLookAndFeel::drawButtonBackground (juce::Graphics& g, juce::Button& b, const juce::Colour&, bool over, bool)
{
    const auto r = b.getLocalBounds().toFloat().reduced (2.0f);
    const auto on = b.getProperties().contains ("warm") ? Colours::warn : Colours::sub;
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
    const auto yOf = [&] (float db) { return plot.getBottom() - plot.getHeight() * juce::jlimit (0.0f, 1.0f, (db + 60.0f) / 60.0f); };

    g.setFont (juce::FontOptions (9.0f));
    for (float d : { -48.0f, -36.0f, -24.0f, -12.0f })
    {
        const float y = yOf (d);
        g.setColour (Colours::text.withAlpha (0.06f));
        g.drawHorizontalLine ((int) y, plot.getX(), plot.getRight());
        g.setColour (Colours::text.withAlpha (0.28f));
        g.drawText (juce::String ((int) d), juce::Rectangle<float> (plot.getRight() - 24.0f, y - 10.0f, 24.0f, 10.0f), juce::Justification::centredRight);
    }

    const int points = 480;
    const int w = processor.getHistoryWriteIndex();
    const float dx = plot.getWidth() / (float) (points - 1);
    const float alpha = isBypassed ? 0.25f : 0.95f;

    // 低域の大きさ(塗り)
    juce::Path low;
    low.startNewSubPath (plot.getX(), plot.getBottom());
    for (int i = 0; i < points; ++i)
        low.lineTo (plot.getX() + dx * (float) i, yOf (processor.getHistory (w - (points - 1) + i).lowDb));
    low.lineTo (plot.getRight(), plot.getBottom());
    low.closeSubPath();
    g.setColour (Colours::text.withAlpha (0.10f));
    g.fillPath (low);

    // 足したサブ(青)と倍音(紫)の線
    auto line = [&] (auto pick, juce::Colour c)
    {
        juce::Path p;
        for (int i = 0; i < points; ++i)
        {
            const float x = plot.getX() + dx * (float) i;
            const float y = yOf (pick (processor.getHistory (w - (points - 1) + i)));
            if (i == 0) p.startNewSubPath (x, y); else p.lineTo (x, y);
        }
        g.setColour (c.withAlpha (alpha));
        g.strokePath (p, juce::PathStrokeType (1.6f));
    };
    line ([] (const ZuunProcessor::HistoryPoint& h) { return h.subDb; }, Colours::sub);
    line ([] (const ZuunProcessor::HistoryPoint& h) { return h.harmDb; }, Colours::accent);

    // リミッター(上から下がる琥珀の帯、0〜−6dB)
    for (int i = 0; i < points; ++i)
    {
        const float gr = processor.getHistory (w - (points - 1) + i).grDb;
        if (gr < -0.05f)
        {
            g.setColour (Colours::warn.withAlpha (0.8f));
            g.drawVerticalLine ((int) (plot.getX() + dx * (float) i), plot.getY(), plot.getY() + plot.getHeight() * juce::jlimit (0.0f, 1.0f, -gr / 6.0f) * 0.35f);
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
        g.setColour (Colours::text.withAlpha (0.45f));
        g.drawText ("LOW IN", head, juce::Justification::centredLeft);
        g.setColour (Colours::accent);
        g.drawText ("+ HARMONICS", head.withTrimmedLeft (48.0f), juce::Justification::centredLeft);
        g.setColour (Colours::sub);
        g.drawText ("+ SUB", head.withTrimmedLeft (124.0f), juce::Justification::centredLeft);
        g.setColour (Colours::warn);
        g.drawText ("LIMIT", head, juce::Justification::centredRight);
    }
    if (isPhone)
    {
        g.setColour (Colours::warn);
        g.drawText ("PHONE SPEAKER PREVIEW", juce::Rectangle<float> (b.getX() + 10.0f, b.getBottom() - 16.0f, b.getWidth() - 20.0f, 14.0f), juce::Justification::centredLeft);
    }
}

// ---------------------------------------------------------------------------

ZuunEditor::ZuunEditor (ZuunProcessor& p)
    : AudioProcessorEditor (p), processor (p), history (p)
{
    setLookAndFeel (&lnf);

    addKnob (amount,    ParamIDs::zuun,      "ZUUN", true);
    addKnob (output,    ParamIDs::output,    "OUTPUT");
    addKnob (freq,      ParamIDs::freq,      "FREQ");
    addKnob (character, ParamIDs::character, "SUB  /  HARM");
    addKnob (mono,      ParamIDs::mono,      "MONO BELOW");
    for (auto* k : { &freq, &mono })
        k->slider.getProperties().set ("sub", true);
    output.slider.getProperties().set ("bipolar", true);
    character.slider.getProperties().set ("bipolar", true);
    character.slider.setTextBoxStyle (juce::Slider::TextBoxBelow, false, 140, 18);
    amount.slider.setDoubleClickReturnValue (true, 0.0);

    addToggle (abButton, abAtt, ParamIDs::before, "BEFORE", "AFTER", false);
    addToggle (phoneButton, phoneAtt, ParamIDs::phone, "PHONE: ON", "PHONE: OFF", true);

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
    for (auto* l : { &info, &limitInfo })
    {
        l->setFont (juce::FontOptions (12.0f, juce::Font::bold));
        l->setColour (juce::Label::textColourId, Colours::text.withAlpha (0.8f));
        l->setJustificationType (juce::Justification::centred);
        addAndMakeVisible (*l);
    }

    amount.slider.setTooltip ("回すほど低音の倍音とサブ(1オクターブ下)が足され、小さいスピーカーでも低音が聞こえるようになります。ダブルクリックで 0");
    abButton.setTooltip ("原音(BEFORE)とかけた音(AFTER)を切り替えて聴き比べ(遅延をそろえ、10ms でなめらかに切替)");
    phoneButton.setTooltip ("スマホのスピーカー相当(220Hz より下を切る)で聴く確認用。書き出す前に OFF にしてください");
    output.slider.setTooltip ("かけた音(AFTER)の音量だけを調整。最後に −0.3dBFS のリミッターが入ります");
    freq.slider.setTooltip ("ここより下を「低音」として倍音とサブを作る(40〜250Hz)");
    character.slider.setTooltip ("左: サブ(大きいスピーカー・イヤホン向けの重さ) / 右: 倍音(スマホ・ノートPCで聞こえる)");
    mono.slider.setTooltip ("ここより下の左右の差を消してセンターにまとめる(OFF で無効)");

   #if ! ZUUN_PRO
    for (auto* k : { &freq, &character, &mono })
    {
        k->slider.setEnabled (false);
        k->slider.setTooltip ("Pro 版で使えます");
    }
   #endif

    setSize (720, 400);
    startTimerHz (30);
}

ZuunEditor::~ZuunEditor()
{
    stopTimer();
    setLookAndFeel (nullptr);
}

void ZuunEditor::addToggle (juce::TextButton& b, std::unique_ptr<juce::ParameterAttachment>& att, const char* paramId,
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

void ZuunEditor::timerCallback()
{
    const auto p = processor.getEffectiveParams();
    if (p.phone != phoneOn) { phoneOn = p.phone; repaint(); }
    history.setState (p.bypass, p.phone);
    history.repaint();

    const auto h = processor.getHistory (processor.getHistoryWriteIndex());
    const float added = juce::jmax (h.harmDb, h.subDb);
    amount.slider.getProperties().set ("wob", p.bypass ? 0.0f : juce::jlimit (0.0f, 1.0f, (added + 40.0f) / 34.0f));
    amount.slider.repaint();

    float minGr = 0.0f;
    const int w = processor.getHistoryWriteIndex();
    for (int i = 0; i < 64; ++i) minGr = juce::jmin (minGr, processor.getHistory (w - i).grDb);

    const int hPct = juce::roundToInt (p.character * 100.0f);
    info.setText (p.bypass ? juce::String ("BYPASSED")
                           : "SUB " + juce::String (100 - hPct) + "  HARM " + juce::String (hPct) + "  < " + juce::String (juce::roundToInt (p.freqHz)) + " Hz",
                  juce::dontSendNotification);
    limitInfo.setText (minGr < -0.05f ? "LIMIT " + juce::String (minGr, 1) + " dB" : juce::String ("LIMIT  -  (ceiling -0.3 dB)"),
                       juce::dontSendNotification);
    limitInfo.setColour (juce::Label::textColourId, minGr < -0.05f ? Colours::warn : Colours::text.withAlpha (0.5f));
}

void ZuunEditor::addKnob (Knob& k, const char* paramId, const juce::String& name, bool big)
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

void ZuunEditor::paint (juce::Graphics& g)
{
    g.fillAll (Colours::bg);
    g.setColour (Colours::accent);
    g.setFont (juce::FontOptions (24.0f, juce::Font::bold));
    g.drawText (JucePlugin_Name, 20, 10, 300, 30, juce::Justification::centredLeft);
    g.setColour (Colours::text.withAlpha (0.5f));
    g.setFont (juce::FontOptions (12.0f));
    g.drawText ("one-knob low end: harmonics + sub, audible on phones", 20, 36, 360, 16, juce::Justification::centredLeft);

    auto body = getLocalBounds().toFloat().reduced (12.0f).withTrimmedTop (50.0f);
    g.setColour (Colours::panel);
    g.fillRoundedRectangle (body, 8.0f);
    if (phoneOn)
    {
        g.setColour (Colours::warn);
        g.drawRoundedRectangle (body, 8.0f, 2.0f);
        g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
        g.drawText ("PHONE PREVIEW ON - turn off before export", getWidth() - 470, 20, 240, 20, juce::Justification::centredRight);
    }

    g.setColour (Colours::text.withAlpha (0.55f));
    g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
   #if ZUUN_PRO
    g.drawText ("DETAIL", 28, 266, 200, 14, juce::Justification::centredLeft);
   #else
    g.drawText ("DETAIL  -  PRO", 28, 266, 200, 14, juce::Justification::centredLeft);
   #endif
    g.setColour (Colours::text.withAlpha (0.08f));
    g.drawHorizontalLine (260, 28.0f, (float) getWidth() - 28.0f);
}

void ZuunEditor::resized()
{
    presetBox.setBounds (getWidth() - 220, 18, 200, 24);

    auto area = getLocalBounds().reduced (24).withTrimmedTop (52);

    // 上段: 流れる表示 / 大ノブ / BEFORE-AFTER・PHONE + OUTPUT
    auto top = area.removeFromTop (182);
    history.setBounds (top.removeFromLeft (310).reduced (2, 6));
    top.removeFromLeft (8);
    auto big = top.removeFromLeft (170);
    amount.label.setBounds (big.removeFromTop (18));
    info.setBounds (big.removeFromBottom (16));
    amount.slider.setBounds (big);
    top.removeFromLeft (8);
    auto right = top.reduced (0, 6);
    abButton.setBounds (right.removeFromTop (34).reduced (4, 0));
    right.removeFromTop (4);
    phoneButton.setBounds (right.removeFromTop (34).reduced (4, 0));
    auto outCell = right.withTrimmedTop (6);
    output.label.setBounds (outCell.removeFromTop (16));
    output.slider.setBounds (outCell);

    // 下段: Pro の詳細 + リミッター表示
    area.removeFromTop (30);
    auto bottom = area;
    limitInfo.setBounds (bottom.removeFromRight (170).withSizeKeepingCentre (170, 20));
    const int w = bottom.getWidth() / 3;
    for (auto* k : { &freq, &character, &mono })
    {
        auto cell = bottom.removeFromLeft (w);
        k->label.setBounds (cell.removeFromTop (14));
        k->slider.setBounds (cell);
    }
}
