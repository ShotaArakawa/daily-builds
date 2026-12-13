#include "PluginEditor.h"

namespace Colours
{
    const juce::Colour bg     { 0xff10161a };
    const juce::Colour panel  { 0xff1a2328 };
    const juce::Colour accent { 0xff35d0e0 }; // シアン
    const juce::Colour ok     { 0xff6fe39a }; // 目標付近
    const juce::Colour warn   { 0xffffc560 }; // 少し外れ
    const juce::Colour over   { 0xffff6b6b }; // 大きく外れ / ピーク超え
    const juce::Colour text   { 0xffe9f3f5 };
}

namespace
{
    juce::String fmt (float v, int decimals = 1)
    {
        if (! std::isfinite (v)) return "--.-";
        return juce::String (v, decimals);
    }

    juce::String signedFmt (float v, int decimals = 1)
    {
        if (! std::isfinite (v)) return "--";
        return (v > 0.0f ? "+" : "") + juce::String (v, decimals);
    }

    // 目標との差に応じた色: ±1 LU 以内なら緑、±3 LU 以内なら黄、それ以上は赤
    juce::Colour diffColour (float diff)
    {
        const float a = std::abs (diff);
        return a <= 1.0f ? Colours::ok : (a <= 3.0f ? Colours::warn : Colours::over);
    }
}

NaviLookAndFeel::NaviLookAndFeel()
{
    setColour (juce::Label::textColourId, Colours::text);
    setColour (juce::ComboBox::backgroundColourId, Colours::panel.brighter (0.08f));
    setColour (juce::ComboBox::textColourId, Colours::text);
    setColour (juce::ComboBox::outlineColourId, Colours::accent.withAlpha (0.35f));
    setColour (juce::ComboBox::arrowColourId, Colours::accent);
    setColour (juce::PopupMenu::backgroundColourId, Colours::panel);
    setColour (juce::PopupMenu::textColourId, Colours::text);
    setColour (juce::PopupMenu::highlightedBackgroundColourId, Colours::accent.withAlpha (0.3f));
    setColour (juce::TextButton::textColourOffId, Colours::text);
    setColour (juce::TextButton::textColourOnId, Colours::text);
}

void NaviLookAndFeel::drawButtonBackground (juce::Graphics& g, juce::Button& b, const juce::Colour&, bool highlighted, bool down)
{
    auto r = b.getLocalBounds().toFloat().reduced (1.5f);
    const auto col = b.isEnabled() ? Colours::accent : Colours::text.withAlpha (0.2f);
    g.setColour (down ? col.withAlpha (0.35f) : Colours::bg.brighter (highlighted ? 0.14f : 0.07f));
    g.fillRoundedRectangle (r, 6.0f);
    g.setColour (col.withAlpha (0.7f));
    g.drawRoundedRectangle (r, 6.0f, 1.2f);
}

void NaviLookAndFeel::drawToggleButton (juce::Graphics& g, juce::ToggleButton& b, bool highlighted, bool)
{
    auto r = b.getLocalBounds().toFloat().reduced (2.0f);
    const bool on = b.getToggleState();
    const auto col = b.isEnabled() ? Colours::accent : Colours::text.withAlpha (0.22f);
    g.setColour (on && b.isEnabled() ? col.withAlpha (0.18f) : Colours::bg.brighter (highlighted ? 0.12f : 0.06f));
    g.fillRoundedRectangle (r, 6.0f);
    g.setColour (col.withAlpha (on ? 1.0f : 0.5f));
    g.drawRoundedRectangle (r, 6.0f, 1.2f);
    if (on) g.fillEllipse (juce::Rectangle<float> (8.0f, 8.0f).withCentre ({ r.getX() + 13.0f, r.getCentreY() }));
    else    g.drawEllipse (juce::Rectangle<float> (8.0f, 8.0f).withCentre ({ r.getX() + 13.0f, r.getCentreY() }), 1.2f);
    g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
    g.setColour (b.isEnabled() ? Colours::text : Colours::text.withAlpha (0.3f));
    g.drawText (b.getButtonText(), r.withTrimmedLeft (22.0f), juce::Justification::centredLeft);
}

// ---------------------------------------------------------------------------

void TargetBar::update (float shortTerm, float integrated, float targetLufs)
{
    st = shortTerm; in = integrated; target = targetLufs;
    repaint();
}

void TargetBar::paint (juce::Graphics& g)
{
    auto b = getLocalBounds().toFloat();
    auto scale = b.removeFromBottom (14.0f);
    auto bar = b.reduced (0.0f, 4.0f);
    const float lo = target - 18.0f, hi = target + 9.0f;
    auto toX = [&] (float v) { return bar.getX() + (juce::jlimit (lo, hi, v) - lo) / (hi - lo) * bar.getWidth(); };

    g.setColour (Colours::bg);
    g.fillRoundedRectangle (bar, 4.0f);
    // 目標 ±1 LU(緑)/ ±3 LU(黄)のゾーン
    g.setColour (Colours::warn.withAlpha (0.12f));
    g.fillRect (juce::Rectangle<float>::leftTopRightBottom (toX (target - 3), bar.getY(), toX (target + 3), bar.getBottom()));
    g.setColour (Colours::ok.withAlpha (0.22f));
    g.fillRect (juce::Rectangle<float>::leftTopRightBottom (toX (target - 1), bar.getY(), toX (target + 1), bar.getBottom()));
    g.setColour (Colours::ok);
    g.fillRect (toX (target) - 1.0f, bar.getY(), 2.0f, bar.getHeight());

    // ショートターム(バー)
    if (std::isfinite (st))
    {
        g.setColour (Colours::accent.withAlpha (0.75f));
        g.fillRoundedRectangle (bar.withRight (toX (st)).reduced (0.0f, bar.getHeight() * 0.3f), 3.0f);
    }
    // インテグレーテッド(三角マーカー)
    if (std::isfinite (in))
    {
        const float x = toX (in);
        juce::Path tri;
        tri.addTriangle (x - 6.0f, bar.getY() - 2.0f, x + 6.0f, bar.getY() - 2.0f, x, bar.getY() + 8.0f);
        g.setColour (diffColour (in - target));
        g.fillPath (tri);
        g.fillRect (x - 1.0f, bar.getY(), 2.0f, bar.getHeight());
    }

    g.setColour (Colours::text.withAlpha (0.4f));
    g.setFont (juce::FontOptions (9.5f));
    for (float v = std::ceil (lo / 3.0f) * 3.0f; v <= hi; v += 3.0f)
        g.drawText (juce::String ((int) v), juce::Rectangle<float> (toX (v) - 15.0f, scale.getY(), 30.0f, 12.0f), juce::Justification::centred);
}

void HistoryGraph::pull (const LoudNaviProcessor& p)
{
    const auto w = p.getHistoryWriteCount();
    if (w - readPos > (uint64_t) LoudNaviProcessor::historySize)
        readPos = w - (uint64_t) LoudNaviProcessor::historySize;
    for (; readPos < w; ++readPos)
        points.push_back (p.getHistoryValue (readPos));
    if ((int) points.size() > visiblePoints)
        points.erase (points.begin(), points.end() - visiblePoints);
    repaint();
}

void HistoryGraph::paint (juce::Graphics& g)
{
    const auto b = getLocalBounds().toFloat();
    g.setColour (Colours::bg);
    g.fillRoundedRectangle (b, 6.0f);
    const float lo = target - 24.0f, hi = target + 10.0f;
    auto toY = [&] (float v) { return b.getBottom() - 4.0f - (juce::jlimit (lo, hi, v) - lo) / (hi - lo) * (b.getHeight() - 8.0f); };

    g.setFont (juce::FontOptions (9.5f));
    for (float v = std::ceil (lo / 6.0f) * 6.0f; v <= hi; v += 6.0f)
    {
        g.setColour (Colours::text.withAlpha (0.06f));
        g.drawHorizontalLine ((int) toY (v), b.getX() + 26.0f, b.getRight());
        g.setColour (Colours::text.withAlpha (0.3f));
        g.drawText (juce::String ((int) v), juce::Rectangle<float> (b.getX() + 2.0f, toY (v) - 6.0f, 22.0f, 12.0f), juce::Justification::centredRight);
    }
    g.setColour (Colours::ok.withAlpha (0.12f));
    g.fillRect (juce::Rectangle<float>::leftTopRightBottom (b.getX() + 26.0f, toY (target + 1), b.getRight(), toY (target - 1)));
    g.setColour (Colours::ok.withAlpha (0.7f));
    g.drawHorizontalLine ((int) toY (target), b.getX() + 26.0f, b.getRight());

    if (! isEnabled())
    {
        g.setColour (Colours::text.withAlpha (0.35f));
        g.setFont (juce::FontOptions (13.0f, juce::Font::bold));
        g.drawText ("SHORT-TERM HISTORY  -  PRO", b, juce::Justification::centred);
        return;
    }

    const float x0 = b.getX() + 26.0f, dx = (b.getRight() - x0) / (float) (visiblePoints - 1);
    const float xStart = b.getRight() - dx * (float) ((int) points.size() - 1);
    juce::Path path, fill;
    bool open = false;
    for (size_t i = 0; i < points.size(); ++i)
    {
        const float v = points[i];
        const float x = xStart + dx * (float) i;
        if (! std::isfinite (v) || v < lo) { open = false; continue; }
        if (! open) { path.startNewSubPath (x, toY (v)); open = true; }
        else path.lineTo (x, toY (v));
    }
    g.setColour (Colours::accent.withAlpha (0.25f));
    g.strokePath (path, juce::PathStrokeType (5.0f));
    g.setColour (Colours::accent);
    g.strokePath (path, juce::PathStrokeType (1.6f));

    g.setColour (Colours::text.withAlpha (0.35f));
    g.drawText ("SHORT-TERM  /  last 2 min", b.reduced (8.0f, 4.0f), juce::Justification::topRight);
}

// ---------------------------------------------------------------------------

LoudNaviEditor::LoudNaviEditor (LoudNaviProcessor& p)
    : AudioProcessorEditor (p), processor (p)
{
    setLookAndFeel (&lnf);

    for (int i = 0; i < loudnavi::numTargetPresets; ++i)
    {
        const auto& t = loudnavi::targetPresets[i];
        targetBox.addItem (juce::String (t.name) + "   " + juce::String (t.lufs, 0) + " LUFS / " + juce::String (t.truePeak, 0) + " dBTP", i + 1);
    }
    addAndMakeVisible (targetBox);
    targetAtt = std::make_unique<juce::AudioProcessorValueTreeState::ComboBoxAttachment> (processor.apvts, ParamIDs::target, targetBox);

    addAndMakeVisible (resetButton);
    resetButton.onClick = [this] { processor.requestReset(); graph.setTarget (processor.getTarget().lufs); intHold = loudnavi::kNegInf; };
    resetButton.setTooltip ("計測をリセット(インテグレーテッド・最大値・トゥルーピーク)");
    addAndMakeVisible (autoResetButton);
    autoResetAtt = std::make_unique<juce::AudioProcessorValueTreeState::ButtonAttachment> (processor.apvts, ParamIDs::autoReset, autoResetButton);
    autoResetButton.setTooltip ("DAW で再生を始めたら自動でリセット");

    addAndMakeVisible (refButton);
    addAndMakeVisible (refClearButton);
    refButton.onClick = [this] { processor.captureReference(); repaint(); };
    refClearButton.onClick = [this] { processor.clearReference(); repaint(); };
    refButton.setTooltip ("いまの計測値をお手本(リファレンス曲)として保存");

    addAndMakeVisible (bar);
    addAndMakeVisible (graph);

   #if ! LOUDNAVI_PRO
    targetBox.setEnabled (false);
    targetBox.setTooltip ("配信先の切り替えは Pro 版で使えます(無料版は -14 LUFS 基準)");
    refButton.setEnabled (false);
    refClearButton.setEnabled (false);
    graph.setEnabled (false);
   #endif

    setSize (720, 470);
    startTimerHz (20);
}

LoudNaviEditor::~LoudNaviEditor()
{
    stopTimer();
    setLookAndFeel (nullptr);
}

void LoudNaviEditor::timerCallback()
{
    snap = processor.getSnapshot();
    const auto& t = processor.getTarget();
    bar.update (snap.shortTerm, snap.integrated, t.lufs);
    graph.setTarget (t.lufs);
    graph.pull (processor);
    repaint (bigArea.getUnion (readoutArea).getUnion (refArea));
}

void LoudNaviEditor::drawReadout (juce::Graphics& g, juce::Rectangle<int> r, const juce::String& label, float value,
                                  const juce::String& unit, juce::Colour colour, bool enabled)
{
    g.setColour (Colours::bg.withAlpha (0.6f));
    g.fillRoundedRectangle (r.toFloat(), 6.0f);
    auto inner = r.reduced (10, 6);
    g.setColour (Colours::text.withAlpha (enabled ? 0.55f : 0.25f));
    g.setFont (juce::FontOptions (10.5f, juce::Font::bold));
    g.drawText (label, inner.removeFromTop (14), juce::Justification::centredLeft);
    if (! enabled)
    {
        g.drawText ("PRO", inner, juce::Justification::centredRight);
        return;
    }
    g.setColour (colour);
    g.setFont (juce::FontOptions (24.0f, juce::Font::bold));
    g.drawText (fmt (value), inner.removeFromLeft (inner.getWidth() - 40), juce::Justification::centredRight);
    g.setColour (Colours::text.withAlpha (0.45f));
    g.setFont (juce::FontOptions (10.5f));
    g.drawText (unit, inner.withTrimmedLeft (5), juce::Justification::centredLeft);
}

void LoudNaviEditor::paint (juce::Graphics& g)
{
    g.fillAll (Colours::bg);
    g.setColour (Colours::accent);
    g.setFont (juce::FontOptions (24.0f, juce::Font::bold));
    g.drawText (JucePlugin_Name, 20, 10, 260, 30, juce::Justification::centredLeft);
    g.setColour (Colours::text.withAlpha (0.5f));
    g.setFont (juce::FontOptions (12.0f));
    g.drawText ("loudness meter for streaming", 20, 36, 260, 16, juce::Justification::centredLeft);

    auto body = getLocalBounds().toFloat().reduced (12.0f).withTrimmedTop (50.0f);
    g.setColour (Colours::panel);
    g.fillRoundedRectangle (body, 8.0f);

    const auto& t = processor.getTarget();

    // --- 大きなインテグレーテッド表示 ---
    {
        auto r = bigArea;
        g.setColour (Colours::text.withAlpha (0.55f));
        g.setFont (juce::FontOptions (12.0f, juce::Font::bold));
        g.drawText ("INTEGRATED", r.removeFromTop (18), juce::Justification::centredLeft);

        const float diff = loudnavi::differenceToTarget (snap.integrated, t.lufs);
        const bool measured = std::isfinite (snap.integrated);
        auto numRow = r.removeFromTop (78);
        g.setColour (measured ? diffColour (diff) : Colours::text.withAlpha (0.4f));
        g.setFont (juce::FontOptions (68.0f, juce::Font::bold));
        const juce::Font bigFont (juce::FontOptions (68.0f, juce::Font::bold));
        const auto numText = fmt (snap.integrated);
        const int numW = (int) std::ceil (juce::GlyphArrangement::getStringWidth (bigFont, numText));
        g.setFont (bigFont);
        g.drawText (numText, numRow.removeFromLeft (numW + 4), juce::Justification::centredLeft);
        g.setColour (Colours::text.withAlpha (0.5f));
        g.setFont (juce::FontOptions (16.0f, juce::Font::bold));
        g.drawText ("LUFS", numRow.withTrimmedLeft (8).withTrimmedTop (30), juce::Justification::centredLeft);

        g.setFont (juce::FontOptions (13.0f));
        juce::String line;
        if (! measured)
            line = "Play your mix to start measuring";
        else if (std::abs (diff) <= 1.0f)
            line = "On target for " + juce::String (t.name) + "  (" + signedFmt (diff) + " LU)";
        else if (diff > 0.0f)
            line = signedFmt (diff) + " LU louder than " + juce::String (t.name) + "  ->  turned down about " + juce::String (diff, 1) + " dB";
        else
            line = signedFmt (diff) + " LU quieter than " + juce::String (t.name) + " target";
        g.setColour (measured ? diffColour (diff) : Colours::text.withAlpha (0.5f));
        g.drawText (line, r.removeFromTop (20), juce::Justification::centredLeft);

        g.setColour (Colours::text.withAlpha (0.4f));
        g.setFont (juce::FontOptions (11.0f));
        const int secs = (int) snap.seconds;
        g.drawText ("Target " + juce::String (t.lufs, 0) + " LUFS / " + juce::String (t.truePeak, 0) + " dBTP    measured "
                        + juce::String (secs / 60) + ":" + juce::String (secs % 60).paddedLeft ('0', 2),
                    r.removeFromTop (18), juce::Justification::centredLeft);
    }

    // --- 右側の数値 ---
    {
        auto r = readoutArea;
        const int h = (r.getHeight() - 3 * 6) / 4;
        const bool tpOver = std::isfinite (snap.truePeak) && snap.truePeak > t.truePeak;
        drawReadout (g, r.removeFromTop (h), "MOMENTARY  (max " + fmt (snap.momentaryMax) + ")", snap.momentary, "LUFS", Colours::text);
        r.removeFromTop (6);
        drawReadout (g, r.removeFromTop (h), "SHORT-TERM  (max " + fmt (snap.shortTermMax) + ")", snap.shortTerm, "LUFS", Colours::accent);
        r.removeFromTop (6);
        drawReadout (g, r.removeFromTop (h), tpOver ? "TRUE PEAK  -  OVER!" : "TRUE PEAK", snap.truePeak, "dBTP", tpOver ? Colours::over : Colours::text);
        r.removeFromTop (6);
       #if LOUDNAVI_PRO
        drawReadout (g, r.removeFromTop (h), "LOUDNESS RANGE", std::isfinite (snap.integrated) ? snap.lra : loudnavi::kNegInf, "LU", Colours::text);
       #else
        drawReadout (g, r.removeFromTop (h), "LOUDNESS RANGE", 0.0f, "LU", Colours::text, false);
       #endif
    }

    // --- リファレンス比較 ---
    {
        auto r = refArea;
        g.setColour (Colours::text.withAlpha (0.55f));
        g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
       #if LOUDNAVI_PRO
        const auto ref = processor.getReference();
        if (! ref.valid)
            g.drawText ("REFERENCE:  play a reference track, then press SET REF", r, juce::Justification::centredLeft);
        else
        {
            const bool m = std::isfinite (snap.integrated);
            g.drawText ("REF  " + fmt (ref.integrated) + " LUFS / LRA " + fmt (ref.lra) + " / TP " + fmt (ref.truePeak)
                            + "      YOU vs REF:  I " + (m ? signedFmt (snap.integrated - ref.integrated) : juce::String ("--"))
                            + "   LRA " + (m ? signedFmt (snap.lra - ref.lra) : juce::String ("--"))
                            + "   TP " + signedFmt (snap.truePeak - ref.truePeak),
                        r, juce::Justification::centredLeft);
        }
       #else
        g.setColour (Colours::text.withAlpha (0.3f));
        g.drawText ("REFERENCE COMPARE  -  PRO", r, juce::Justification::centredLeft);
       #endif
    }
}

void LoudNaviEditor::resized()
{
    targetBox.setBounds (getWidth() - 400, 18, 250, 24);
    autoResetButton.setBounds (getWidth() - 140, 4, 120, 22);
    resetButton.setBounds (getWidth() - 140, 28, 120, 22);

    auto area = getLocalBounds().reduced (26).withTrimmedTop (50);
    auto top = area.removeFromTop (200);
    readoutArea = top.removeFromRight (250);
    top.removeFromRight (16);
    bigArea = top.removeFromTop (140);
    top.removeFromTop (8);
    bar.setBounds (top.removeFromTop (44));

    area.removeFromTop (10);
    auto refRow = area.removeFromTop (28);
    refClearButton.setBounds (refRow.removeFromRight (70));
    refRow.removeFromRight (6);
    refButton.setBounds (refRow.removeFromRight (90));
    refRow.removeFromRight (8);
    refArea = refRow;
    area.removeFromTop (8);
    graph.setBounds (area);
}
