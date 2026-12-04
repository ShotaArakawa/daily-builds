#include "PluginEditor.h"

namespace Colours
{
    const juce::Colour bg     { 0xff14151c };
    const juce::Colour panel  { 0xff1f2130 };
    const juce::Colour accent { 0xffb48cff }; // ラベンダー
    const juce::Colour accent2{ 0xff5ee0ff }; // シアン(波形)
    const juce::Colour text   { 0xffe9e8f2 };
}

PocketLookAndFeel::PocketLookAndFeel()
{
    setColour (juce::Slider::textBoxTextColourId, Colours::text.withAlpha (0.8f));
    setColour (juce::Slider::textBoxOutlineColourId, juce::Colours::transparentBlack);
    setColour (juce::Label::textColourId, Colours::text);
    setColour (juce::ComboBox::backgroundColourId, Colours::panel.brighter (0.15f));
    setColour (juce::ComboBox::textColourId, Colours::text);
    setColour (juce::ComboBox::outlineColourId, Colours::accent.withAlpha (0.4f));
    setColour (juce::PopupMenu::backgroundColourId, Colours::panel);
    setColour (juce::PopupMenu::textColourId, Colours::text);
    setColour (juce::TextButton::buttonColourId, Colours::panel.brighter (0.15f));
    setColour (juce::TextButton::textColourOffId, Colours::text);
}

void PocketLookAndFeel::drawRotarySlider (juce::Graphics& g, int x, int y, int w, int h, float pos,
                                          float startAngle, float endAngle, juce::Slider& s)
{
    auto bounds = juce::Rectangle<float> ((float) x, (float) y, (float) w, (float) h).reduced (5.0f);
    const float radius = juce::jmin (bounds.getWidth(), bounds.getHeight()) * 0.5f;
    const auto centre = bounds.getCentre();
    const float angle = startAngle + pos * (endAngle - startAngle);
    const auto col = s.isEnabled() ? Colours::accent : Colours::text.withAlpha (0.25f);

    juce::Path track, value;
    track.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, startAngle, endAngle, true);
    // 双方向パラメータ(最小値<0)は中央から描く
    const float from = s.getMinimum() < 0.0 ? (startAngle + endAngle) * 0.5f : startAngle;
    value.addCentredArc (centre.x, centre.y, radius, radius, 0.0f, juce::jmin (from, angle), juce::jmax (from, angle), true);
    g.setColour (Colours::panel.brighter (0.35f));
    g.strokePath (track, juce::PathStrokeType (3.5f, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));
    g.setColour (col);
    g.strokePath (value, juce::PathStrokeType (3.5f, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));

    g.setColour (Colours::panel.brighter (0.12f));
    g.fillEllipse (juce::Rectangle<float> (radius * 1.35f, radius * 1.35f).withCentre (centre));
    juce::Path pointer;
    pointer.addRoundedRectangle (-1.5f, -radius * 0.66f, 3.0f, radius * 0.3f, 1.5f);
    g.setColour (Colours::text);
    g.fillPath (pointer, juce::AffineTransform::rotation (angle).translated (centre));
}

// ---------------- WaveDisplay ----------------
void WaveDisplay::setState (int b, float p)
{
    if (b != bank || std::abs (p - position) > 0.001f)
    {
        bank = b; position = p;
        repaint();
    }
}

void WaveDisplay::paint (juce::Graphics& g)
{
    using WT = pocketwave::Wavetables;
    const auto& wt = WT::get();
    auto area = getLocalBounds().toFloat();
    g.setColour (Colours::bg);
    g.fillRoundedRectangle (area, 6.0f);
    area = area.reduced (10.0f);

    constexpr int points = 160;
    constexpr int level = 3;                         // 64倍音(表示用になめらか)
    const float depthX = area.getWidth() * 0.10f, depthY = area.getHeight() * 0.22f;
    const float w = area.getWidth() - depthX, h = area.getHeight() - depthY;

    auto pathFor = [&] (auto sampleAt, float ox, float oy)
    {
        juce::Path p;
        for (int i = 0; i <= points; ++i)
        {
            const int idx = juce::jmin (WT::tableSize - 1, i * WT::tableSize / points);
            const float px = area.getX() + ox + w * (float) i / points;
            const float py = area.getY() + oy + h * 0.5f - sampleAt (idx) * h * 0.45f;
            if (i == 0) p.startNewSubPath (px, py); else p.lineTo (px, py);
        }
        return p;
    };

    // 奥(最後のフレーム)から手前へ
    for (int f = WT::numFrames - 1; f >= 0; --f)
    {
        const float t = (float) f / (WT::numFrames - 1);
        const float* tab = wt.table (bank, f, level);
        g.setColour (Colours::accent.withAlpha (juce::jmax (0.06f, 0.35f - std::abs (t - position) * 0.6f)));
        g.strokePath (pathFor ([tab] (int i) { return tab[i]; }, depthX * t, depthY * (1.0f - t)),
                      juce::PathStrokeType (1.0f));
    }

    // 現在の Position の波形(隣のフレームを補間)
    const float pos = juce::jlimit (0.0f, 1.0f, position) * (WT::numFrames - 1);
    const int f0 = juce::jmin ((int) pos, WT::numFrames - 2);
    const float ft = pos - (float) f0;
    const float* t0 = wt.table (bank, f0, level);
    const float* t1 = wt.table (bank, f0 + 1, level);
    const float tp = pos / (WT::numFrames - 1);
    g.setColour (Colours::accent2);
    g.strokePath (pathFor ([=] (int i) { return t0[i] + (t1[i] - t0[i]) * ft; }, depthX * tp, depthY * (1.0f - tp)),
                  juce::PathStrokeType (2.2f, juce::PathStrokeType::curved, juce::PathStrokeType::rounded));

    g.setColour (Colours::text.withAlpha (0.55f));
    g.setFont (juce::FontOptions (11.0f));
    g.drawText ("frame " + juce::String (pos + 1.0f, 1) + " / " + juce::String (WT::numFrames),
                getLocalBounds().reduced (8, 4), juce::Justification::bottomRight);
}

// ---------------- Editor ----------------
PocketWaveEditor::PocketWaveEditor (PocketWaveProcessor& p)
    : AudioProcessorEditor (p), processor (p),
      keyboard (p.keyboardState, juce::MidiKeyboardComponent::horizontalKeyboard)
{
    setLookAndFeel (&lnf);

    addAndMakeVisible (waveDisplay);

    bankBox.addItemList (processor.apvts.getParameter (ParamIDs::bank)->getAllValueStrings(), 1);
    addAndMakeVisible (bankBox);
    bankAtt = std::make_unique<juce::AudioProcessorValueTreeState::ComboBoxAttachment> (processor.apvts, ParamIDs::bank, bankBox);
    bankBox.setTooltip (Edition::isPro ? "ウェーブテーブルのバンク" : "Digital / Organ は Pro 版で使えます");

    refreshPresetBox();
    presetBox.setTextWhenNothingSelected ("Preset...");
    presetBox.onChange = [this]
    {
        const int id = presetBox.getSelectedId();
        if (id > 0 && id <= processor.getNumPrograms())
            processor.setCurrentProgram (id - 1);
        else if (id > 1000)
        {
            const auto files = PocketWaveProcessor::userPresetFolder().findChildFiles (juce::File::findFiles, false, "*.pwpreset");
            if (juce::isPositiveAndBelow (id - 1001, files.size()))
                processor.loadPresetFile (files[id - 1001]);
        }
    };
    addAndMakeVisible (presetBox);

    saveButton.onClick = [this]
    {
        chooser = std::make_unique<juce::FileChooser> ("プリセットを保存", PocketWaveProcessor::userPresetFolder(), "*.pwpreset");
        chooser->launchAsync (juce::FileBrowserComponent::saveMode | juce::FileBrowserComponent::canSelectFiles
                                  | juce::FileBrowserComponent::warnAboutOverwriting,
                              [this] (const juce::FileChooser& fc)
                              {
                                  auto f = fc.getResult();
                                  if (f != juce::File())
                                  {
                                      processor.savePresetFile (f.withFileExtension ("pwpreset"));
                                      refreshPresetBox();
                                  }
                              });
    };
    loadButton.onClick = [this]
    {
        chooser = std::make_unique<juce::FileChooser> ("プリセットを読み込む", PocketWaveProcessor::userPresetFolder(), "*.pwpreset");
        chooser->launchAsync (juce::FileBrowserComponent::openMode | juce::FileBrowserComponent::canSelectFiles,
                              [this] (const juce::FileChooser& fc)
                              {
                                  if (fc.getResult().existsAsFile())
                                      processor.loadPresetFile (fc.getResult());
                              });
    };
    addAndMakeVisible (saveButton);
    addAndMakeVisible (loadButton);

    addKnob (position, ParamIDs::position, "POSITION");
    addKnob (sub,      ParamIDs::sub,      "SUB");
    addKnob (unison,   ParamIDs::unison,   "UNISON");
    addKnob (detune,   ParamIDs::detune,   "DETUNE");
    addKnob (spread,   ParamIDs::spread,   "SPREAD");
    addKnob (lfoRate,  ParamIDs::lfoRate,  "RATE");
    addKnob (lfoDepth, ParamIDs::lfoDepth, "DEPTH");
    addKnob (cutoff,   ParamIDs::cutoff,   "CUTOFF");
    addKnob (resonance,ParamIDs::resonance,"RESO");
    addKnob (filterEnv,ParamIDs::filterEnv,"ENV");
    addKnob (keyTrack, ParamIDs::keyTrack, "KEY");
    addKnob (fltA, ParamIDs::fltA, "A"); addKnob (fltD, ParamIDs::fltD, "D");
    addKnob (fltS, ParamIDs::fltS, "S"); addKnob (fltR, ParamIDs::fltR, "R");
    addKnob (ampA, ParamIDs::ampA, "A"); addKnob (ampD, ParamIDs::ampD, "D");
    addKnob (ampS, ParamIDs::ampS, "S"); addKnob (ampR, ParamIDs::ampR, "R");
    addKnob (velocity, ParamIDs::velocity, "VEL");
    addKnob (glide,    ParamIDs::glide,    "GLIDE");
    addKnob (gain,     ParamIDs::gain,     "GAIN");

    if (! Edition::isPro)
    {
        unison.slider.setEnabled (false);
        unison.slider.setTooltip ("ユニゾン(最大4)は Pro 版で使えます");
        detune.slider.setEnabled (false);
        spread.slider.setEnabled (false);
    }

    keyboard.setAvailableRange (24, 108);
    keyboard.setLowestVisibleKey (36);
    keyboard.setKeyWidth (18.0f);
    keyboard.setColour (juce::MidiKeyboardComponent::keyDownOverlayColourId, Colours::accent.withAlpha (0.7f));
    addAndMakeVisible (keyboard);

    setSize (880, 560);
    startTimerHz (30);
}

PocketWaveEditor::~PocketWaveEditor()
{
    stopTimer();
    setLookAndFeel (nullptr);
}

void PocketWaveEditor::refreshPresetBox()
{
    presetBox.clear (juce::dontSendNotification);
    presetBox.addSectionHeading ("Factory");
    for (int i = 0; i < processor.getNumPrograms(); ++i)
        presetBox.addItem (processor.getProgramName (i), i + 1);

    const auto files = PocketWaveProcessor::userPresetFolder().findChildFiles (juce::File::findFiles, false, "*.pwpreset");
    if (! files.isEmpty())
    {
        presetBox.addSectionHeading ("User / Packs");
        for (int i = 0; i < files.size(); ++i)
            presetBox.addItem (files[i].getFileNameWithoutExtension(), 1001 + i);
    }
}

void PocketWaveEditor::timerCallback()
{
    waveDisplay.setState (processor.getDisplayBank(), processor.getDisplayPosition());
}

void PocketWaveEditor::addKnob (Knob& k, const char* paramId, const juce::String& name)
{
    k.slider.setSliderStyle (juce::Slider::RotaryHorizontalVerticalDrag);
    k.slider.setTextBoxStyle (juce::Slider::TextBoxBelow, false, 70, 16);
    k.slider.setColour (juce::Slider::textBoxOutlineColourId, juce::Colours::transparentBlack);
    k.label.setText (name, juce::dontSendNotification);
    k.label.setJustificationType (juce::Justification::centred);
    k.label.setFont (juce::FontOptions (11.0f, juce::Font::bold));
    addAndMakeVisible (k.slider);
    addAndMakeVisible (k.label);
    k.attachment = std::make_unique<juce::AudioProcessorValueTreeState::SliderAttachment> (processor.apvts, paramId, k.slider);
}

void PocketWaveEditor::placeKnobs (juce::Rectangle<int> area, std::initializer_list<Knob*> knobs)
{
    const int w = area.getWidth() / (int) knobs.size();
    for (auto* k : knobs)
    {
        auto cell = area.removeFromLeft (w);
        k->label.setBounds (cell.removeFromTop (14));
        k->slider.setBounds (cell);
    }
}

void PocketWaveEditor::paint (juce::Graphics& g)
{
    g.fillAll (Colours::bg);
    g.setColour (Colours::accent);
    g.setFont (juce::FontOptions (22.0f, juce::Font::bold));
    g.drawText (JucePlugin_Name, 16, 8, 300, 28, juce::Justification::centredLeft);
    g.setColour (Colours::text.withAlpha (0.5f));
    g.setFont (juce::FontOptions (12.0f));
    g.drawText ("lightweight wavetable synth", 16, 32, 300, 14, juce::Justification::centredLeft);

    for (auto& s : sections)
    {
        g.setColour (Colours::panel);
        g.fillRoundedRectangle (s.bounds.toFloat(), 8.0f);
        g.setColour (Colours::accent.withAlpha (0.8f));
        g.setFont (juce::FontOptions (11.0f, juce::Font::bold));
        g.drawText (s.title, s.bounds.reduced (10, 6).removeFromTop (14), juce::Justification::centredLeft);
    }
}

void PocketWaveEditor::resized()
{
    sections.clear();
    auto r = getLocalBounds().reduced (12);

    auto top = r.removeFromTop (40);
    loadButton.setBounds (top.removeFromRight (60).reduced (0, 6));
    top.removeFromRight (6);
    saveButton.setBounds (top.removeFromRight (60).reduced (0, 6));
    top.removeFromRight (8);
    presetBox.setBounds (top.removeFromRight (240).reduced (0, 6));
    r.removeFromTop (6);

    keyboard.setBounds (r.removeFromBottom (70));
    r.removeFromBottom (8);

    const int rowH = (r.getHeight() - 8) / 2;
    auto row1 = r.removeFromTop (rowH);
    r.removeFromTop (8);
    auto row2 = r;

    auto addSection = [this] (const juce::String& title, juce::Rectangle<int> b)
    {
        sections.push_back ({ title, b });
        return b.reduced (8).withTrimmedTop (16);
    };

    // 1段目: OSC(波形表示+ノブ)、LFO
    auto osc = addSection ("OSCILLATOR", row1.removeFromLeft (row1.getWidth() - 170));
    row1.removeFromLeft (8);
    auto lfo = addSection ("LFO > POSITION", row1);

    auto disp = osc.removeFromLeft (250);
    bankBox.setBounds (disp.removeFromTop (24));
    disp.removeFromTop (6);
    waveDisplay.setBounds (disp);
    osc.removeFromLeft (8);
    placeKnobs (osc, { &position, &sub, &unison, &detune, &spread });
    placeKnobs (lfo, { &lfoRate, &lfoDepth });

    // 2段目: FILTER、FILTER ENV、AMP ENV、MASTER
    const int unit = (row2.getWidth() - 24) / 15;
    auto filt = addSection ("FILTER", row2.removeFromLeft (unit * 4)); row2.removeFromLeft (8);
    auto fenv = addSection ("FILTER ENV", row2.removeFromLeft (unit * 4)); row2.removeFromLeft (8);
    auto aenv = addSection ("AMP ENV", row2.removeFromLeft (unit * 4)); row2.removeFromLeft (8);
    auto mast = addSection ("MASTER", row2);
    placeKnobs (filt, { &cutoff, &resonance, &filterEnv, &keyTrack });
    placeKnobs (fenv, { &fltA, &fltD, &fltS, &fltR });
    placeKnobs (aenv, { &ampA, &ampD, &ampS, &ampR });
    placeKnobs (mast, { &velocity, &glide, &gain });
}
