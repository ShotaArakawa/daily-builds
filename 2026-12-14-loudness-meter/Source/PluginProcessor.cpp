#include "PluginProcessor.h"
#include "PluginEditor.h"

LoudNaviProcessor::LoudNaviProcessor()
    : AudioProcessor (BusesProperties()
                          .withInput  ("Input",  juce::AudioChannelSet::stereo(), true)
                          .withOutput ("Output", juce::AudioChannelSet::stereo(), true)),
      apvts (*this, nullptr, "PARAMS", createLayout())
{
    for (auto& h : history) h.store (loudnavi::kNegInf);
}

juce::AudioProcessorValueTreeState::ParameterLayout LoudNaviProcessor::createLayout()
{
    using namespace juce;
    AudioProcessorValueTreeState::ParameterLayout layout;
    StringArray names;
    for (const auto& t : loudnavi::targetPresets)
        names.add (String (t.name) + " (" + String (t.lufs, 0) + " LUFS)");
    layout.add (std::make_unique<AudioParameterChoice> (ParameterID { ParamIDs::target, 1 }, "Target", names, 0));
    layout.add (std::make_unique<AudioParameterBool> (ParameterID { ParamIDs::autoReset, 1 }, "Auto Reset", true));
    return layout;
}

void LoudNaviProcessor::prepareToPlay (double sampleRate, int)
{
    core.prepare (sampleRate);
    setLatencySamples (0);
}

bool LoudNaviProcessor::isBusesLayoutSupported (const BusesLayout& layouts) const
{
    const auto out = layouts.getMainOutputChannelSet();
    if (out != juce::AudioChannelSet::stereo() && out != juce::AudioChannelSet::mono())
        return false;
    return layouts.getMainInputChannelSet() == out;
}

const loudnavi::TargetPreset& LoudNaviProcessor::getTarget() const
{
   #if LOUDNAVI_PRO
    const int i = juce::jlimit (0, loudnavi::numTargetPresets - 1,
                                (int) apvts.getRawParameterValue (ParamIDs::target)->load());
    return loudnavi::targetPresets[i];
   #else
    return loudnavi::targetPresets[0]; // 無料版は YouTube / Spotify 基準(-14 LUFS / -1 dBTP)固定
   #endif
}

void LoudNaviProcessor::processBlock (juce::AudioBuffer<float>& buffer, juce::MidiBuffer&)
{
    juce::ScopedNoDenormals noDenormals;
    for (int ch = getTotalNumInputChannels(); ch < getTotalNumOutputChannels(); ++ch)
        buffer.clear (ch, 0, buffer.getNumSamples());

    // 再生開始でリセット(Auto Reset ON のとき)
    bool playing = false;
    if (auto* ph = getPlayHead())
        if (auto pos = ph->getPosition())
            playing = pos->getIsPlaying();
    if (playing && ! wasPlaying && apvts.getRawParameterValue (ParamIDs::autoReset)->load() > 0.5f)
        resetRequested.store (true);
    wasPlaying = playing;

    if (resetRequested.exchange (false))
    {
        core.reset();
        // 履歴にリセットの区切り(-inf)を入れる
        const auto w = historyWrite.load (std::memory_order_relaxed);
        history[(size_t) (w % historySize)].store (loudnavi::kNegInf, std::memory_order_relaxed);
        historyWrite.store (w + 1, std::memory_order_release);
    }

    // 音声はそのまま(読むだけ)
    const float* ch[2] = { buffer.getReadPointer (0),
                           buffer.getNumChannels() > 1 ? buffer.getReadPointer (1) : buffer.getReadPointer (0) };
    core.process (ch, juce::jmin (2, buffer.getNumChannels()), buffer.getNumSamples());

    auto w = historyWrite.load (std::memory_order_relaxed);
    for (int i = 0; i < core.getNumNewSlots(); ++i)
        history[(size_t) ((w + (uint64_t) i) % historySize)].store (core.getNewSlotShortTerm (i), std::memory_order_relaxed);
    historyWrite.store (w + (uint64_t) core.getNumNewSlots(), std::memory_order_release);

    aMom.store (core.getMomentary());
    aShort.store (core.getShortTerm());
    if (core.getNumNewSlots() > 0) // ヒストグラムの集計は 100ms ごとで十分
    {
        aInt.store (core.getIntegrated());
        aLra.store (core.getLoudnessRange());
    }
    aTp.store (core.getTruePeakDb());
    aMomMax.store (core.getMomentaryMax());
    aShortMax.store (core.getShortTermMax());
    aSeconds.store (core.getMeasuredSeconds());
}

LoudNaviProcessor::Snapshot LoudNaviProcessor::getSnapshot() const
{
    return { aMom.load(), aShort.load(), aInt.load(), aLra.load(), aTp.load(), aMomMax.load(), aShortMax.load(), aSeconds.load() };
}

void LoudNaviProcessor::captureReference()
{
    const auto s = getSnapshot();
    if (! std::isfinite (s.integrated))
        return;
    const juce::ScopedLock sl (refLock);
    reference = { true, s.integrated, s.lra, s.truePeak };
}

void LoudNaviProcessor::clearReference()
{
    const juce::ScopedLock sl (refLock);
    reference = {};
}

LoudNaviProcessor::Reference LoudNaviProcessor::getReference() const
{
    const juce::ScopedLock sl (refLock);
    return reference;
}

juce::AudioProcessorEditor* LoudNaviProcessor::createEditor()
{
    return new LoudNaviEditor (*this);
}

void LoudNaviProcessor::getStateInformation (juce::MemoryBlock& destData)
{
    auto state = apvts.copyState();
    const auto ref = getReference();
    state.setProperty ("refValid", ref.valid, nullptr);
    state.setProperty ("refI", ref.integrated, nullptr);
    state.setProperty ("refLra", ref.lra, nullptr);
    state.setProperty ("refTp", ref.truePeak, nullptr);
    if (auto xml = state.createXml())
        copyXmlToBinary (*xml, destData);
}

void LoudNaviProcessor::setStateInformation (const void* data, int sizeInBytes)
{
    if (auto xml = getXmlFromBinary (data, sizeInBytes))
        if (xml->hasTagName (apvts.state.getType()))
        {
            auto tree = juce::ValueTree::fromXml (*xml);
            apvts.replaceState (tree);
            const juce::ScopedLock sl (refLock);
            reference.valid = (bool) tree.getProperty ("refValid", false);
            reference.integrated = (float) tree.getProperty ("refI", 0.0f);
            reference.lra = (float) tree.getProperty ("refLra", 0.0f);
            reference.truePeak = (float) tree.getProperty ("refTp", 0.0f);
        }
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter()
{
    return new LoudNaviProcessor();
}
