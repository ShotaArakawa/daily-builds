#include "PluginProcessor.h"
#include "PluginEditor.h"

namespace
{
    // プリセット(無料版では ATSU だけが反映される)
    struct Preset { const char* name; float atsu, ceiling, release; int style; float width; };
    constexpr Preset presets[] = {
        { "Default",                   0.00f, -1.0f,  80.0f, atsu::styleSmooth, 1.00f },
        { "Streaming -14 (Gentle)",    0.45f, -1.0f, 120.0f, atsu::styleSmooth, 1.00f },
        { "Vocal Cover Master",        0.55f, -1.0f, 100.0f, atsu::styleSmooth, 1.00f },
        { "Beat / Hip-hop Loud",       0.75f, -1.0f,  50.0f, atsu::styleLoud,   1.00f },
        { "EDM Dense",                 0.90f, -1.0f,  40.0f, atsu::styleLoud,   1.10f },
        { "Acoustic Clean",            0.35f, -1.0f, 220.0f, atsu::styleClean,  1.00f },
        { "Lo-fi Glue",                0.40f, -1.0f, 160.0f, atsu::styleSmooth, 0.90f },
        { "Apple Music -16 (Soft)",    0.30f, -1.0f, 150.0f, atsu::styleClean,  1.00f },
    };
}

AtsuProcessor::AtsuProcessor()
    : AudioProcessor (BusesProperties()
                          .withInput  ("Input",  juce::AudioChannelSet::stereo(), true)
                          .withOutput ("Output", juce::AudioChannelSet::stereo(), true)),
      apvts (*this, nullptr, "Atsu", createLayout())
{
    for (int i = 0; i < historySize; ++i)
    {
        histIn[(size_t) i] = -90.0f; histOut[(size_t) i] = -90.0f;
        histGr[(size_t) i] = 0.0f; histClip[(size_t) i] = 0.0f;
    }
}

AtsuProcessor::~AtsuProcessor()
{
    stopTimer();
    joinLearnThread();
}

juce::AudioProcessorValueTreeState::ParameterLayout AtsuProcessor::createLayout()
{
    using namespace juce;
    AudioProcessorValueTreeState::ParameterLayout layout;

    const auto drive = AudioParameterFloatAttributes().withLabel ("%")
                  .withStringFromValueFunction ([] (float v, int)
                  {
                      return String (juce::roundToInt (v * 100.0f)) + "% (+" + String (atsu::driveDbFor (v), 1) + " dB)";
                  });
    const auto dBTP = AudioParameterFloatAttributes().withLabel ("dBTP")
                  .withStringFromValueFunction ([] (float v, int) { return String (v, 1) + " dBTP"; });
    const auto ms = AudioParameterFloatAttributes().withLabel ("ms")
                  .withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (v)) + " ms"; });
    const auto pct = AudioParameterFloatAttributes().withLabel ("%")
                  .withStringFromValueFunction ([] (float v, int) { return String (juce::roundToInt (v * 100.0f)) + "%"; });

    StringArray targets;
    for (const auto& t : loudTargets) targets.add (t.name);

    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::atsu, 1 }, "Atsu (Loudness)",
                                                       NormalisableRange<float> (0.0f, 1.0f, 0.001f), 0.0f, drive));
    layout.add (std::make_unique<AudioParameterBool>  (ParameterID { ParamIDs::before, 1 }, "Before (Bypass)", false));
    layout.add (std::make_unique<AudioParameterBool>  (ParameterID { ParamIDs::match, 1 }, "Match Level (Listen)", false));
    layout.add (std::make_unique<AudioParameterChoice> (ParameterID { ParamIDs::target, 1 }, "Target", targets, 0));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::ceiling, 1 }, "Ceiling",
                                                       NormalisableRange<float> (-3.0f, 0.0f, 0.1f), -1.0f, dBTP));
    NormalisableRange<float> relRange (10.0f, 500.0f, 1.0f); relRange.setSkewForCentre (80.0f);
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::release, 1 }, "Release", relRange, 80.0f, ms));
    layout.add (std::make_unique<AudioParameterChoice> (ParameterID { ParamIDs::style, 1 }, "Style",
                                                        StringArray { "Clean", "Smooth", "Loud" }, atsu::styleSmooth));
    layout.add (std::make_unique<AudioParameterFloat> (ParameterID { ParamIDs::width, 1 }, "Stereo Width",
                                                       NormalisableRange<float> (0.0f, 2.0f, 0.01f), 1.0f, pct));
    return layout;
}

void AtsuProcessor::prepareToPlay (double sampleRate, int)
{
    cancelLearning();
    joinLearnThread(); // 解析中なら終わるのを待ってからバッファを作り直す
    currentRate = sampleRate;
    core.setParams (readParams());
    core.prepare (sampleRate);
    setLatencySamples (core.getLatency());
    const auto n = (size_t) (sampleRate * learnSeconds);
    learnL.assign (n, 0.0f);
    learnR.assign (n, 0.0f);
}

bool AtsuProcessor::isBusesLayoutSupported (const BusesLayout& layouts) const
{
    const auto out = layouts.getMainOutputChannelSet();
    const auto in = layouts.getMainInputChannelSet();
    if (out != juce::AudioChannelSet::stereo() && out != juce::AudioChannelSet::mono())
        return false;
    return in == out || (in == juce::AudioChannelSet::mono() && out == juce::AudioChannelSet::stereo());
}

float AtsuProcessor::getTargetLufs()
{
    const int i = juce::jlimit (0, numLoudTargets - 1, (int) apvts.getRawParameterValue (ParamIDs::target)->load());
    return loudTargets[i].lufs;
}

atsu::AtsuParams AtsuProcessor::readParams()
{
    auto get = [this] (const char* id) { return apvts.getRawParameterValue (id)->load(); };

    atsu::AtsuParams p;
    p.amount = get (ParamIDs::atsu);
    p.bypass = get (ParamIDs::before) > 0.5f;
    p.match  = get (ParamIDs::match) > 0.5f && ! isNonRealtime(); // オフライン書き出し中は MATCH を無視(聴き比べ専用)
   #if ATSU_PRO
    p.ceilingDb = get (ParamIDs::ceiling);
    p.releaseMs = get (ParamIDs::release);
    p.style     = juce::jlimit (0, 2, (int) get (ParamIDs::style));
    p.width     = get (ParamIDs::width);
   #else
    // 無料版: 天井 -1dBTP・リリース 80ms・SMOOTH・幅 100% に固定
    p.ceilingDb = -1.0f;
    p.releaseMs = 80.0f;
    p.style = atsu::styleSmooth;
    p.width = 1.0f;
   #endif
    return p;
}

void AtsuProcessor::processBlock (juce::AudioBuffer<float>& buffer, juce::MidiBuffer&)
{
    juce::ScopedNoDenormals noDenormals;
    const int n = buffer.getNumSamples();

    if (getTotalNumInputChannels() == 1 && buffer.getNumChannels() > 1)
        buffer.copyFrom (1, 0, buffer, 0, 0, n);
    for (int ch = juce::jmax (getTotalNumInputChannels(), 2); ch < getTotalNumOutputChannels(); ++ch)
        buffer.clear (ch, 0, n);

    float* l = buffer.getWritePointer (0);
    float* r = buffer.getNumChannels() > 1 ? buffer.getWritePointer (1) : nullptr;

    // 自動合わせ用に原音を録る(ほぼ無音のブロックは飛ばす)
    if (learnState.load() == LearnState::recording)
    {
        const float pk = juce::jmax (buffer.getMagnitude (0, 0, n), r != nullptr ? buffer.getMagnitude (1, 0, n) : 0.0f);
        int pos = learnPos.load();
        if (pk > 0.001f)
        {
            const int m = juce::jmin (n, (int) learnL.size() - pos);
            for (int i = 0; i < m; ++i)
            {
                learnL[(size_t) (pos + i)] = l[i];
                learnR[(size_t) (pos + i)] = r != nullptr ? r[i] : l[i];
            }
            learnPos.store (pos + juce::jmax (0, m));
        }
    }

    if (resetRequested.exchange (false))
        core.resetLoudness();
    core.setParams (readParams());

    // 表示用に 128 サンプルずつ処理して履歴に積む(結果はブロックサイズに依存しない)
    auto toDb = [] (float g) { return juce::Decibels::gainToDecibels (g, -90.0f); };
    for (int i = 0; i < n; i += 128)
    {
        const int m = juce::jmin (128, n - i);
        core.resetMeters();
        core.process (l + i, r != nullptr ? r + i : nullptr, m);
        const int w = (histWrite.load() + 1) % historySize;
        histIn[(size_t) w]   = toDb (core.getInPeak());
        histOut[(size_t) w]  = toDb (core.getOutPeak());
        histGr[(size_t) w]   = toDb (core.getLimiterGain());
        histClip[(size_t) w] = core.getClipAmount();
        histWrite.store (w);
    }
    auto fin = [] (float v) { return std::isfinite (v) ? v : -100.0f; };
    lShort = fin (core.getOutShortTerm());
    lInt   = fin (core.getOutIntegrated());
    lTp    = fin (core.getOutTruePeakDb());
    lMatch = core.getMatchDb();
}

// ---------------------------------------------------------------------------

void AtsuProcessor::startLearning()
{
   #if ATSU_PRO
    if (learnState.load() == LearnState::analyzing)
        return;
    joinLearnThread();
    learnPos = 0;
    learnState = LearnState::recording;
    startTimerHz (10);
   #endif
}

void AtsuProcessor::cancelLearning()
{
    if (learnState.load() == LearnState::recording)
        learnState = LearnState::idle;
}

float AtsuProcessor::getLearnProgress() const
{
    return learnL.empty() ? 0.0f : (float) learnPos.load() / (float) learnL.size();
}

void AtsuProcessor::joinLearnThread()
{
    if (learnThread.joinable())
        learnThread.join();
}

void AtsuProcessor::timerCallback()
{
    if (learnState.load() != LearnState::recording)
    {
        if (learnState.load() != LearnState::analyzing)
            stopTimer();
        return;
    }
    if (learnPos.load() < (int) learnL.size())
        return;

    // 録り終わったら別スレッドで、出力が目標になる ATSU を探す
    learnState = LearnState::analyzing;
    joinLearnThread();
    auto params = readParams();
    const float target = getTargetLufs();
    const double rate = currentRate;
    learnThread = std::thread ([this, params, target, rate]
    {
        const auto res = atsu::findAmountForTarget (learnL, learnR, rate, params, target);
        learnAmount = res.amount;
        learnLufs = std::isfinite (res.lufs) ? res.lufs : -100.0f;
        learnReached = res.reached;
        learnState = LearnState::done;
    });
}

// ---------------------------------------------------------------------------

int AtsuProcessor::getNumPrograms() { return (int) std::size (presets); }

const juce::String AtsuProcessor::getProgramName (int index)
{
    return juce::isPositiveAndBelow (index, (int) std::size (presets)) ? presets[index].name : "";
}

void AtsuProcessor::setCurrentProgram (int index)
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
    set (ParamIDs::atsu, pr.atsu);
    set (ParamIDs::ceiling, pr.ceiling);
    set (ParamIDs::release, pr.release);
    set (ParamIDs::style, (float) pr.style);
    set (ParamIDs::width, pr.width);
}

juce::AudioProcessorEditor* AtsuProcessor::createEditor()
{
    return new AtsuEditor (*this);
}

void AtsuProcessor::getStateInformation (juce::MemoryBlock& destData)
{
    if (auto xml = apvts.copyState().createXml())
        copyXmlToBinary (*xml, destData);
}

void AtsuProcessor::setStateInformation (const void* data, int sizeInBytes)
{
    if (auto xml = getXmlFromBinary (data, sizeInBytes))
        if (xml->hasTagName (apvts.state.getType()))
            apvts.replaceState (juce::ValueTree::fromXml (*xml));
}

juce::AudioProcessor* JUCE_CALLTYPE createPluginFilter()
{
    return new AtsuProcessor();
}
