#include "PluginProcessor.h"
#include "PluginEditor.h"

namespace
{
    // ファクトリープリセット(Free版にも全部入り。Pro機能を使うものは Free では Classic/ユニゾン1 にフォールバック)
    struct Preset
    {
        const char* name;
        int bank; float pos, lfoRate, lfoDepth, sub; int unison; float detune;
        float cutoff, res, fEnv;
        float aA, aD, aS, aR, fA, fD, fS, fR, glide;
    };
    constexpr Preset presets[] = {
        //  name                bank pos  lfoR lfoD sub  uni det   cutoff res  fEnv   aA     aD   aS   aR    fA     fD   fS   fR   glide
        { "Init",                 0, 0.5f, 1.0f, 0.0f, 0.0f, 1, 0.15f, 8000, 0.2f, 0.0f, 0.005f, 0.3f, 0.8f, 0.3f, 0.005f, 0.4f, 0.0f, 0.3f, 0.0f },
        { "Soft Sine Keys",       0, 0.1f, 0.5f, 0.0f, 0.2f, 1, 0.10f, 6000, 0.1f, 0.2f, 0.003f, 1.2f, 0.3f, 0.6f, 0.001f, 0.6f, 0.0f, 0.4f, 0.0f },
        { "Classic Saw Lead",     0, 0.5f, 5.0f, 0.0f, 0.3f, 1, 0.10f, 3500, 0.3f, 0.3f, 0.002f, 0.4f, 0.9f, 0.2f, 0.001f, 0.3f, 0.3f, 0.3f, 0.06f },
        { "Square Bass",          0, 0.75f,1.0f, 0.0f, 0.6f, 1, 0.10f,  600, 0.35f,0.4f, 0.001f, 0.3f, 0.8f, 0.08f,0.001f, 0.25f,0.0f, 0.1f, 0.0f },
        { "PWM-ish Pad",          0, 0.85f,0.3f, 0.3f, 0.0f, 1, 0.15f, 2500, 0.1f, 0.1f, 0.6f,   1.0f, 0.8f, 1.5f, 0.8f,   1.0f, 0.5f, 1.5f, 0.0f },
        { "Vowel Choir",          1, 0.3f, 0.2f, 0.6f, 0.0f, 1, 0.20f, 7000, 0.1f, 0.0f, 0.4f,   1.0f, 0.9f, 1.2f, 0.005f, 0.4f, 0.0f, 0.3f, 0.0f },
        { "Talking Bass",         1, 0.0f, 2.0f, 0.8f, 0.5f, 1, 0.10f, 1200, 0.4f, 0.3f, 0.001f, 0.3f, 0.9f, 0.1f, 0.001f, 0.2f, 0.2f, 0.1f, 0.0f },
        { "Breathy Pluck",        1, 0.6f, 1.0f, 0.0f, 0.0f, 1, 0.10f, 1500, 0.3f, 0.6f, 0.001f, 0.5f, 0.0f, 0.4f, 0.001f, 0.25f,0.0f, 0.3f, 0.0f },
        { "Supersaw Anthem",      0, 0.5f, 0.5f, 0.0f, 0.2f, 4, 0.35f, 9000, 0.1f, 0.1f, 0.01f,  0.5f, 0.9f, 0.5f, 0.005f, 0.6f, 0.5f, 0.5f, 0.0f },
        { "Sync Scream",          2, 0.4f, 0.3f, 0.7f, 0.2f, 2, 0.15f, 7000, 0.2f, 0.0f, 0.002f, 0.4f, 0.9f, 0.2f, 0.005f, 0.4f, 0.0f, 0.3f, 0.05f },
        { "Digital Growl",        2, 0.7f, 4.0f, 0.5f, 0.7f, 2, 0.10f,  900, 0.5f, 0.5f, 0.001f, 0.3f, 0.9f, 0.1f, 0.001f, 0.3f, 0.3f, 0.1f, 0.0f },
        { "Glass Bell",           2, 0.9f, 0.1f, 0.0f, 0.0f, 1, 0.10f, 12000,0.0f, 0.0f, 0.001f, 2.0f, 0.0f, 1.5f, 0.005f, 0.4f, 0.0f, 0.3f, 0.0f },
        { "Drawbar Organ",        3, 0.85f,6.0f, 0.05f,0.3f, 1, 0.10f, 12000,0.0f, 0.0f, 0.003f, 0.1f, 1.0f, 0.05f,0.005f, 0.4f, 0.0f, 0.3f, 0.0f },
        { "Gospel Organ",         3, 1.0f, 6.5f, 0.1f, 0.5f, 2, 0.05f, 9000, 0.0f, 0.0f, 0.003f, 0.1f, 1.0f, 0.08f,0.005f, 0.4f, 0.0f, 0.3f, 0.0f },
        { "Lofi Organ Chords",    3, 0.4f, 0.4f, 0.3f, 0.0f, 2, 0.12f, 2200, 0.1f, 0.0f, 0.02f,  0.3f, 0.8f, 0.4f, 0.005f, 0.4f, 0.0f, 0.3f, 0.0f },
        { "Wide Evolving Pad",    1, 0.5f, 0.08f,1.0f, 0.0f, 4, 0.25f, 3000, 0.2f, 0.2f, 1.5f,   2.0f, 0.8f, 2.5f, 2.0f,   2.0f, 0.6f, 2.5f, 0.0f },
    };
}

PocketWaveProcessor::PocketWaveProcessor()
    : AudioProcessor (BusesProperties().withOutput ("Output", juce::AudioChannelSet::stereo(), true)),
      apvts (*this, nullptr, "PARAMS", createLayout())
{
}

juce::AudioProcessorValueTreeState::ParameterLayout PocketWaveProcessor::createLayout()
{
    using namespace juce;
    AudioProcessorValueTreeState::ParameterLayout layout;

    auto pct = AudioParameterFloatAttributes().withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (v * 100.0f)) + " %"; });
    auto bip = AudioParameterFloatAttributes().withStringFromValueFunction ([] (float v, int) { return (v > 0 ? "+" : "") + String (juce::roundToInt (v * 100.0f)) + " %"; });
    auto hz  = AudioParameterFloatAttributes().withLabel ("Hz").withStringFromValueFunction ([] (float v, int)
                  { return v >= 1000.0f ? String (v / 1000.0f, 1) + " kHz" : String (v, v < 10.0f ? 2 : 0) + " Hz"; });
    auto sec = AudioParameterFloatAttributes().withLabel ("s").withStringFromValueFunction ([] (float v, int)
                  { return v < 1.0f ? String (juce::roundToInt (v * 1000.0f)) + " ms" : String (v, 2) + " s"; });
    auto dB  = AudioParameterFloatAttributes().withLabel ("dB").withStringFromValueFunction ([] (float v, int) { return String (v, 1) + " dB"; });

    auto timeRange = [] (float maxS) { NormalisableRange<float> r (0.001f, maxS, 0.0f); r.setSkewForCentre (0.3f); return r; };
    NormalisableRange<float> cutRange (40.0f, 18000.0f); cutRange.setSkewForCentre (1200.0f);
    NormalisableRange<float> lfoRange (0.05f, 20.0f);    lfoRange.setSkewForCentre (2.0f);
    NormalisableRange<float> glideRange (0.0f, 1.0f);    glideRange.setSkewForCentre (0.15f);

    StringArray banks;
    for (int b = 0; b < pocketwave::Wavetables::numBanks; ++b)
        banks.add (String (pocketwave::Wavetables::bankName (b)) + (Edition::bankAllowed (b) ? "" : " (Pro)"));

    auto addF = [&] (const char* id, const char* name, NormalisableRange<float> r, float def, AudioParameterFloatAttributes a)
    { layout.add (std::make_unique<AudioParameterFloat> (ParameterID { id, 1 }, name, r, def, a)); };

    layout.add (std::make_unique<AudioParameterChoice> (ParameterID { ParamIDs::bank, 1 }, "Wavetable", banks, 0));
    addF (ParamIDs::position,  "Position",   { 0.0f, 1.0f }, 0.5f, pct);
    addF (ParamIDs::lfoRate,   "LFO Rate",   lfoRange, 1.0f, hz);
    addF (ParamIDs::lfoDepth,  "LFO Depth",  { 0.0f, 1.0f }, 0.0f, pct);
    addF (ParamIDs::sub,       "Sub",        { 0.0f, 1.0f }, 0.0f, pct);
    layout.add (std::make_unique<AudioParameterInt> (ParameterID { ParamIDs::unison, 1 }, "Unison", 1, 4, 1));
    addF (ParamIDs::detune,    "Detune",     { 0.0f, 1.0f }, 0.15f, pct);
    addF (ParamIDs::spread,    "Spread",     { 0.0f, 1.0f }, 0.7f, pct);
    addF (ParamIDs::cutoff,    "Cutoff",     cutRange, 8000.0f, hz);
    addF (ParamIDs::resonance, "Resonance",  { 0.0f, 1.0f }, 0.2f, pct);
    addF (ParamIDs::filterEnv, "Filter Env", { -1.0f, 1.0f }, 0.0f, bip);
    addF (ParamIDs::keyTrack,  "Key Track",  { 0.0f, 1.0f }, 0.5f, pct);
    addF (ParamIDs::ampA, "Amp Attack",  timeRange (5.0f), 0.005f, sec);
    addF (ParamIDs::ampD, "Amp Decay",   timeRange (5.0f), 0.3f, sec);
    addF (ParamIDs::ampS, "Amp Sustain", { 0.0f, 1.0f }, 0.8f, pct);
    addF (ParamIDs::ampR, "Amp Release", timeRange (8.0f), 0.3f, sec);
    addF (ParamIDs::fltA, "Flt Attack",  timeRange (5.0f), 0.005f, sec);
    addF (ParamIDs::fltD, "Flt Decay",   timeRange (5.0f), 0.4f, sec);
    addF (ParamIDs::fltS, "Flt Sustain", { 0.0f, 1.0f }, 0.0f, pct);
    addF (ParamIDs::fltR, "Flt Release", timeRange (8.0f), 0.3f, sec);
    addF (ParamIDs::velocity,  "Velocity",   { 0.0f, 1.0f }, 0.7f, pct);
    addF (ParamIDs::glide,     "Glide",      glideRange, 0.0f, sec);
    addF (ParamIDs::gain,      "Gain",       { -36.0f, 6.0f }, -6.0f, dB);
    return layout;
}

void PocketWaveProcessor::prepareToPlay (double sampleRate, int)
{
    core.prepare (sampleRate);
    core.setParams (readParams());
    keyboardState.reset();
}

bool PocketWaveProcessor::isBusesLayoutSupported (const BusesLayout& layouts) const
{
    const auto out = layouts.getMainOutputChannelSet();
    return out == juce::AudioChannelSet::stereo() || out == juce::AudioChannelSet::mono();
}

pocketwave::SynthParams PocketWaveProcessor::readParams()
{
    auto get = [this] (const char* id) { return apvts.getRawParameterValue (id)->load(); };

    pocketwave::SynthParams p;
    const int bank = (int) get (ParamIDs::bank);
    p.bank      = Edition::bankAllowed (bank) ? bank : pocketwave::Wavetables::Classic;
    p.position  = get (ParamIDs::position);
    p.lfoRate   = get (ParamIDs::lfoRate);
    p.lfoDepth  = get (ParamIDs::lfoDepth);
    p.sub       = get (ParamIDs::sub);
    p.unison    = juce::jlimit (1, Edition::maxUnison(), (int) get (ParamIDs::unison));
    p.detune    = get (ParamIDs::detune);
    p.spread    = get (ParamIDs::spread);
    p.cutoff    = get (ParamIDs::cutoff);
    p.resonance = get (ParamIDs::resonance);
    p.filterEnv = get (ParamIDs::filterEnv);
    p.keyTrack  = get (ParamIDs::keyTrack);
    p.ampEnv    = { get (ParamIDs::ampA), get (ParamIDs::ampD), get (ParamIDs::ampS), get (ParamIDs::ampR) };
    p.filtEnv   = { get (ParamIDs::fltA), get (ParamIDs::fltD), get (ParamIDs::fltS), get (ParamIDs::fltR) };
    p.velocity  = get (ParamIDs::velocity);
    p.glide     = get (ParamIDs::glide);
    p.gainDb    = get (ParamIDs::gain);
    return p;
}

float PocketWaveProcessor::getDisplayPosition() const
{
    // LFO が掛かっていない(または音声処理が止まっている)ときはノブの値をそのまま表示
    if (apvts.getRawParameterValue (ParamIDs::lfoDepth)->load() <= 0.0f && displayVoices.load() == 0)
        return apvts.getRawParameterValue (ParamIDs::position)->load();
    return displayPosition.load();
}

int PocketWaveProcessor::getDisplayBank() const
{
    const int bank = (int) apvts.getRawParameterValue (ParamIDs::bank)->load();
    return Edition::bankAllowed (bank) ? bank : pocketwave::Wavetables::Classic;
}

void PocketWaveProcessor::handleMidi (const juce::MidiMessage& m)
{
    if (m.isNoteOn())                     core.noteOn (m.getNoteNumber(), m.getFloatVelocity());
    else if (m.isNoteOff())               core.noteOff (m.getNoteNumber());
    else if (m.isAllNotesOff() || m.isAllSoundOff()) core.allNotesOff();
    else if (m.isPitchWheel())            core.setPitchBend ((float) (m.getPitchWheelValue() - 8192) / 8192.0f * 2.0f);
    else if (m.isControllerOfType (1))    core.setModWheel ((float) m.getControllerValue() / 127.0f);
}

void PocketWaveProcessor::processBlock (juce::AudioBuffer<float>& buffer, juce::MidiBuffer& midi)
{
    juce::ScopedNoDenormals noDenormals;
    const int n = buffer.getNumSamples();
    keyboardState.processNextMidiBuffer (midi, 0, n, true);
    core.setParams (readParams());

    float* l = buffer.getWritePointer (0);
    float* r = buffer.getNumChannels() > 1 ? buffer.getWritePointer (1) : nullptr;
    std::array<float, pocketwave::SynthCore::maxBlock> scratch {};

    // MIDIイベントの位置でブロックを分けてサンプル精度で発音
    int pos = 0;
    auto renderTo = [&] (int end)
    {
        while (pos < end)
        {
            const int len = juce::jmin (end - pos, (int) scratch.size());
            core.process (l + pos, r ? r + pos : scratch.data(), len);
            if (! r) for (int i = 0; i < len; ++i) l[pos + i] = 0.5f * (l[pos + i] + scratch[(size_t) i]);
            pos += len;
        }
    };
    for (const auto meta : midi)
    {
        renderTo (juce::jlimit (0, n, meta.samplePosition));
        handleMidi (meta.getMessage());
    }
    renderTo (n);

    for (int ch = 2; ch < buffer.getNumChannels(); ++ch)
        buffer.clear (ch, 0, n);
    displayPosition.store (core.getCurrentPosition());
    displayVoices.store (core.activeVoices());
}

int PocketWaveProcessor::getNumPrograms() { return (int) std::size (presets); }

const juce::String PocketWaveProcessor::getProgramName (int index)
{
    if (! juce::isPositiveAndBelow (index, (int) std::size (presets)))
        return {};
    const auto& pr = presets[index];
    const bool usesPro = ! Edition::bankAllowed (pr.bank) || pr.unison > Edition::maxUnison();
    return juce::String (pr.name) + (usesPro ? " (Pro)" : "");
}

void PocketWaveProcessor::setCurrentProgram (int index)
{
    if (! juce::isPositiveAndBelow (index, (int) std::size (presets)))
        return;
    currentPreset = index;
    const auto& pr = presets[index];
    auto set = [this] (const char* id, float v)
    {
        if (auto* param = apvts.getParameter (id))
            param->setValueNotifyingHost (param->convertTo0to1 (v));
    };
    set (ParamIDs::bank, (float) pr.bank);
    set (ParamIDs::position, pr.pos);
    set (ParamIDs::lfoRate, pr.lfoRate);
    set (ParamIDs::lfoDepth, pr.lfoDepth);
    set (ParamIDs::sub, pr.sub);
    set (ParamIDs::unison, (float) pr.unison);
    set (ParamIDs::detune, pr.detune);
    set (ParamIDs::cutoff, pr.cutoff);
    set (ParamIDs::resonance, pr.res);
    set (ParamIDs::filterEnv, pr.fEnv);
    set (ParamIDs::ampA, pr.aA); set (ParamIDs::ampD, pr.aD); set (ParamIDs::ampS, pr.aS); set (ParamIDs::ampR, pr.aR);
    set (ParamIDs::fltA, pr.fA); set (ParamIDs::fltD, pr.fD); set (ParamIDs::fltS, pr.fS); set (ParamIDs::fltR, pr.fR);
    set (ParamIDs::glide, pr.glide);
    set (ParamIDs::spread, 0.7f);
    set (ParamIDs::keyTrack, 0.5f);
}

juce::File PocketWaveProcessor::userPresetFolder()
{
    auto dir = juce::File::getSpecialLocation (juce::File::userDocumentsDirectory)
                   .getChildFile ("PocketWave").getChildFile ("Presets");
    dir.createDirectory();
    return dir;
}

bool PocketWaveProcessor::savePresetFile (const juce::File& file)
{
    auto state = apvts.copyState();
    state.setProperty ("presetName", file.getFileNameWithoutExtension(), nullptr);
    if (auto xml = state.createXml())
        return xml->writeTo (file);
    return false;
}

bool PocketWaveProcessor::loadPresetFile (const juce::File& file)
{
    auto xml = juce::XmlDocument::parse (file);
    if (xml == nullptr || ! xml->hasTagName (apvts.state.getType()))
        return false;
    // パラメータ値だけを反映(ホストへ通知してオートメーションと整合させる)
    for (auto* child : xml->getChildWithTagNameIterator ("PARAM"))
        if (auto* param = apvts.getParameter (child->getStringAttribute ("id")))
            param->setValueNotifyingHost (param->convertTo0to1 ((float) child->getDoubleAttribute ("value")));
    return true;
}

juce::AudioProcessorEditor* PocketWaveProcessor::createEditor()
{
    return new PocketWaveEditor (*this);
}

void PocketWaveProcessor::getStateInformation (juce::MemoryBlock& destData)
{
    if (auto xml = apvts.copyState().createXml())
        copyXmlToBinary (*xml, destData);
}

void PocketWaveProcessor::setStateInformation (const void* data, int sizeInBytes)
{
    if (auto xml = getXmlFromBinary (data, sizeInBytes))
        if (xml->hasTagName (apvts.state.getType()))
            apvts.replaceState (juce::ValueTree::fromXml (*xml));
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter()
{
    return new PocketWaveProcessor();
}
