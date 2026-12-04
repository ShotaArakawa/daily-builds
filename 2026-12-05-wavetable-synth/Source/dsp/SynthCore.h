// PocketWave: シンセ本体(JUCE非依存)
// ウェーブテーブルOSC(ユニゾン最大4)+ サブOSC + LFO→Position + SVFローパス + ADSR×2、8ボイス。
// 低負荷のための工夫: ミップマップで無オーバーサンプリング、フィルタ係数は16サンプルごと更新、
// 鳴っていないボイスは処理しない。
#pragma once

#include "Wavetables.h"

#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>

namespace pocketwave
{
struct AdsrParams { float attack = 0.005f, decay = 0.3f, sustain = 0.8f, release = 0.3f; };

struct SynthParams
{
    int   bank = Wavetables::Classic;
    float position = 0.0f;       // 0..1 フレーム位置
    float lfoRate = 1.0f;        // Hz
    float lfoDepth = 0.0f;       // 0..1 (Position への揺れ幅)
    float sub = 0.0f;            // 0..1 サブ(1oct下のサイン)
    int   unison = 1;            // 1..4
    float detune = 0.15f;        // 0..1 (最大 ±50 cent)
    float spread = 0.7f;         // 0..1 ユニゾンのステレオ幅
    float cutoff = 8000.0f;      // Hz
    float resonance = 0.2f;      // 0..1
    float filterEnv = 0.0f;      // -1..1 (±6 オクターブ)
    float keyTrack = 0.5f;       // 0..1
    AdsrParams ampEnv, filtEnv { 0.005f, 0.4f, 0.0f, 0.3f };
    float velocity = 0.7f;       // 0..1 ベロシティ感度
    float gainDb = -6.0f;
    float glide = 0.0f;          // 秒(0=オフ)
};

class Adsr
{
public:
    enum class Stage { Idle, Attack, Decay, Sustain, Release };

    void setSampleRate (double sr) { sampleRate = sr; }
    void setParams (const AdsrParams& p)
    {
        attackInc  = 1.0f / (float) std::max (1.0, p.attack * sampleRate);
        decayCoef  = coefFor (p.decay);
        releaseCoef = coefFor (p.release);
        sustain = std::clamp (p.sustain, 0.0f, 1.0f);
    }
    void noteOn()  { stage = Stage::Attack; }
    void noteOff() { if (stage != Stage::Idle) stage = Stage::Release; }
    void reset()   { stage = Stage::Idle; level = 0.0f; }
    bool isActive() const { return stage != Stage::Idle; }
    bool isReleasing() const { return stage == Stage::Release; }
    float getLevel() const { return level; }

    float next()
    {
        switch (stage)
        {
            case Stage::Attack:
                level += attackInc;
                if (level >= 1.0f) { level = 1.0f; stage = Stage::Decay; }
                break;
            case Stage::Decay:
                level = sustain + (level - sustain) * decayCoef;
                if (level - sustain < 1.0e-4f) { level = sustain; stage = Stage::Sustain; }
                break;
            case Stage::Sustain:
                level = sustain;
                if (sustain <= 0.0f) { stage = Stage::Idle; }
                break;
            case Stage::Release:
                level *= releaseCoef;
                if (level < 1.0e-4f) { level = 0.0f; stage = Stage::Idle; }
                break;
            case Stage::Idle: break;
        }
        return level;
    }

private:
    // time 秒で -60dB まで落ちる係数
    float coefFor (float seconds) const
    {
        return (float) std::exp (std::log (0.001) / std::max (1.0, (double) seconds * sampleRate));
    }

    double sampleRate = 48000.0;
    Stage stage = Stage::Idle;
    float level = 0.0f, attackInc = 0.01f, decayCoef = 0.999f, releaseCoef = 0.999f, sustain = 1.0f;
};

// TPT 状態変数フィルタ(ローパス)
struct Svf
{
    float ic1 = 0.0f, ic2 = 0.0f, a1 = 1.0f, a2 = 0.0f, a3 = 0.0f, k = 2.0f;
    void set (float cutoffHz, float res, double sr)
    {
        const float fc = std::clamp (cutoffHz, 20.0f, (float) sr * 0.45f);
        const float g = (float) std::tan (kPi * fc / sr);
        k = 2.0f - 1.96f * std::clamp (res, 0.0f, 1.0f);
        a1 = 1.0f / (1.0f + g * (g + k));
        a2 = g * a1;
        a3 = g * a2;
    }
    float process (float x)
    {
        const float v3 = x - ic2;
        const float v1 = a1 * ic1 + a2 * v3;
        const float v2 = ic2 + a2 * ic1 + a3 * v3;
        ic1 = 2.0f * v1 - ic1;
        ic2 = 2.0f * v2 - ic2;
        return v2;
    }
    void reset() { ic1 = ic2 = 0.0f; }
};

class Voice
{
public:
    static constexpr int maxUnison = 4;

    void prepare (double sr) { sampleRate = sr; amp.setSampleRate (sr); filt.setSampleRate (sr); }

    void start (int note, float vel, const SynthParams& p, float fromNote, uint64_t stamp)
    {
        const bool wasActive = amp.isActive();
        noteNumber = note;
        velocity = vel;
        age = stamp;
        targetNote = (float) note;
        currentNote = (p.glide > 0.0f && fromNote >= 0.0f) ? fromNote : (float) note;
        if (! wasActive)
        {
            // 位相をばらしてユニゾンのうなりを自然に
            for (int u = 0; u < maxUnison; ++u)
                phase[(size_t) u] = (double) ((note * 7919 + u * 104729) % 1000) / 1000.0;
            subPhase = 0.0;
            svfL.reset(); svfR.reset();
        }
        amp.noteOn();
        filt.noteOn();
    }

    void release() { amp.noteOff(); filt.noteOff(); }
    void kill() { amp.reset(); filt.reset(); noteNumber = -1; }
    bool isActive() const { return amp.isActive(); }
    bool isReleasing() const { return amp.isReleasing(); }
    float level() const { return amp.getLevel(); }
    int getNote() const { return noteNumber; }
    uint64_t getAge() const { return age; }

    // position は LFO 込みの値(サンプルごと)、bendSemis はピッチベンド
    void render (float* L, float* R, int n, const SynthParams& p, const float* position, float bendSemis)
    {
        const auto& wt = Wavetables::get();
        amp.setParams (p.ampEnv);
        filt.setParams (p.filtEnv);

        const int nu = std::clamp (p.unison, 1, maxUnison);
        const float uniGain = 1.0f / std::sqrt ((float) nu);
        const float velGain = 1.0f - p.velocity + p.velocity * velocity;
        const float glideCoef = p.glide > 0.0f ? (float) std::exp (-1.0 / (p.glide * sampleRate)) : 0.0f;

        std::array<float, maxUnison> detuneSemis {}, panL {}, panR {};
        for (int u = 0; u < nu; ++u)
        {
            const float x = nu == 1 ? 0.0f : (2.0f * (float) u / (float) (nu - 1) - 1.0f); // -1..1
            detuneSemis[(size_t) u] = x * p.detune * 0.5f;
            const float pan = x * p.spread;                                  // -1..1
            const float ang = (pan + 1.0f) * 0.25f * (float) kPi;
            panL[(size_t) u] = std::cos (ang) * 1.41421356f;
            panR[(size_t) u] = std::sin (ang) * 1.41421356f;
        }

        for (int i = 0; i < n; ++i)
        {
            if (! amp.isActive()) { noteNumber = -1; return; }

            currentNote = targetNote + (currentNote - targetNote) * glideCoef;

            // 16サンプルごとに周波数・ミップ段・フィルタ係数を更新(コントロールレート)
            if ((i & 15) == 0 || i == 0)
            {
                const float baseNote = currentNote + bendSemis;
                for (int u = 0; u < nu; ++u)
                {
                    const double hz = 440.0 * std::pow (2.0, (baseNote + detuneSemis[(size_t) u] - 69.0) / 12.0);
                    inc[(size_t) u] = hz / sampleRate;
                    lvl[(size_t) u] = Wavetables::levelFor (hz, sampleRate);
                }
                subInc = 440.0 * std::pow (2.0, (baseNote - 12.0 - 69.0) / 12.0) / sampleRate;

                const float octaves = p.filterEnv * 6.0f * filt.getLevel()
                                    + p.keyTrack * (currentNote - 60.0f) / 12.0f;
                const float fc = p.cutoff * std::exp2 (octaves);
                svfL.set (fc, p.resonance, sampleRate);
                svfR.set (fc, p.resonance, sampleRate);
            }

            const float pos = std::clamp (position[i], 0.0f, 1.0f) * (Wavetables::numFrames - 1);
            const int f0 = std::min ((int) pos, Wavetables::numFrames - 2);
            const float ft = pos - (float) f0;

            float sumL = 0.0f, sumR = 0.0f;
            for (int u = 0; u < nu; ++u)
            {
                const float* t0 = wt.table (p.bank, f0, lvl[(size_t) u]);
                const float* t1 = wt.table (p.bank, f0 + 1, lvl[(size_t) u]);
                const double idx = phase[(size_t) u] * Wavetables::tableSize;
                const int j = (int) idx;
                const float fr = (float) (idx - j);
                const float s0 = t0[j] + (t0[j + 1] - t0[j]) * fr;
                const float s1 = t1[j] + (t1[j + 1] - t1[j]) * fr;
                const float s = s0 + (s1 - s0) * ft;
                sumL += s * panL[(size_t) u];
                sumR += s * panR[(size_t) u];
                phase[(size_t) u] += inc[(size_t) u];
                if (phase[(size_t) u] >= 1.0) phase[(size_t) u] -= 1.0;
            }
            sumL *= uniGain;
            sumR *= uniGain;

            if (p.sub > 0.0f)
            {
                const float s = p.sub * 0.8f * (float) std::sin (2.0 * kPi * subPhase);
                sumL += s; sumR += s;
            }
            subPhase += subInc;
            if (subPhase >= 1.0) subPhase -= 1.0;

            const float a = amp.next() * velGain * 0.3f;
            filt.next();
            L[i] += svfL.process (sumL) * a;
            R[i] += svfR.process (sumR) * a;
        }
    }

private:
    double sampleRate = 48000.0;
    Adsr amp, filt;
    Svf svfL, svfR;
    std::array<double, maxUnison> phase {}, inc {};
    std::array<int, maxUnison> lvl {};
    double subPhase = 0.0, subInc = 0.0;
    int noteNumber = -1;
    float velocity = 1.0f, currentNote = 60.0f, targetNote = 60.0f;
    uint64_t age = 0;
};

class SynthCore
{
public:
    static constexpr int numVoices = 8;
    static constexpr int maxBlock = 256;

    void prepare (double sr)
    {
        sampleRate = sr;
        for (auto& v : voices) { v.prepare (sr); v.kill(); }
        lfoPhase = 0.0;
        (void) Wavetables::get(); // 生成をオーディオスレッド外で済ませる
    }

    void setParams (const SynthParams& p) { params = p; }
    const SynthParams& getParams() const { return params; }

    void noteOn (int note, float velocity)
    {
        Voice* target = nullptr;
        for (auto& v : voices) if (v.isActive() && v.getNote() == note) target = &v;   // 同じ音は再トリガー
        if (! target) for (auto& v : voices) if (! v.isActive()) { target = &v; break; }
        if (! target)
        {
            // ボイススティール: リリース中で一番小さい音 → なければ一番古い音
            for (auto& v : voices)
                if (v.isReleasing() && (! target || v.level() < target->level())) target = &v;
            if (! target)
                for (auto& v : voices)
                    if (! target || v.getAge() < target->getAge()) target = &v;
            target->kill();
        }
        target->start (note, std::clamp (velocity, 0.0f, 1.0f), params, (float) lastNote, ++counter);
        lastNote = note;
    }

    void noteOff (int note)
    {
        for (auto& v : voices)
            if (v.isActive() && v.getNote() == note && ! v.isReleasing())
                v.release();
    }

    void allNotesOff() { for (auto& v : voices) v.release(); }
    void setPitchBend (float semis) { bendSemis = semis; }
    void setModWheel (float m) { modWheel = std::clamp (m, 0.0f, 1.0f); }

    int activeVoices() const
    {
        int n = 0;
        for (auto& v : voices) n += v.isActive() ? 1 : 0;
        return n;
    }

    // UI表示用: 直近の Position(LFO込み)
    float getCurrentPosition() const { return currentPosition; }

    // L/R を上書きで書き込む
    void process (float* L, float* R, int numSamples)
    {
        std::fill (L, L + numSamples, 0.0f);
        std::fill (R, R + numSamples, 0.0f);

        for (int start = 0; start < numSamples; start += maxBlock)
        {
            const int n = std::min (maxBlock, numSamples - start);
            const float depth = std::clamp (params.lfoDepth + modWheel * 0.5f, 0.0f, 1.0f);
            for (int i = 0; i < n; ++i)
            {
                posBuf[(size_t) i] = params.position + depth * 0.5f * (float) std::sin (2.0 * kPi * lfoPhase);
                lfoPhase += params.lfoRate / sampleRate;
                if (lfoPhase >= 1.0) lfoPhase -= 1.0;
            }
            currentPosition = std::clamp (posBuf[(size_t) n - 1], 0.0f, 1.0f);

            for (auto& v : voices)
                if (v.isActive())
                    v.render (L + start, R + start, n, params, posBuf.data(), bendSemis);
        }

        const float g = std::pow (10.0f, params.gainDb / 20.0f);
        for (int i = 0; i < numSamples; ++i) { L[i] *= g; R[i] *= g; }
    }

private:
    double sampleRate = 48000.0;
    SynthParams params;
    std::array<Voice, numVoices> voices;
    std::array<float, maxBlock> posBuf {};
    double lfoPhase = 0.0;
    float bendSemis = 0.0f, modWheel = 0.0f, currentPosition = 0.0f;
    int lastNote = -1;
    uint64_t counter = 0;
};
} // namespace pocketwave
