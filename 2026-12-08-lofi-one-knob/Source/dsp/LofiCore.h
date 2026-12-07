// HazeFi の DSP 本体(JUCE 非依存。tests/ からそのまま使う)
//
// 信号の流れ:
//   入力 → [Wobble: 揺れる遅延] → [Bits: ビット落とし] → [Rate: サンプルレート低下]
//        → [Tone: ソフトサチュレーション + ローパス] → [Noise: レコード/テープ/ハム] → Mix → Output
//
// 1ノブ(Amount)は各セクションの深さ(Depth、0〜1)に掛け算で効く。
//   無料版: Depth は固定値(defaultDepths)。 Pro 版: Depth を個別に調整できる。
// Wobble 用に常に一定の遅延(latencySamples)が入る。Dry 側も同じだけ遅らせて位相をそろえる。
#pragma once

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <vector>

namespace hazefi
{
enum class NoiseType { Vinyl = 0, Tape = 1, Hum = 2 };

struct Depths
{
    float bits = 0.6f, rate = 0.5f, noise = 0.6f, tone = 0.7f, wobble = 0.5f;
};

inline Depths defaultDepths() { return {}; }

struct LofiParams
{
    float amount = 0.5f;     // 0〜1(メインノブ)
    float mix = 1.0f;        // 0〜1
    float outputDb = 0.0f;   // -12〜+12
    Depths depths {};
    NoiseType noiseType = NoiseType::Vinyl;
};

// Amount × Depth(0〜1)から実際の値に変換する(UI 表示やテストでも使う)
struct Mapping
{
    static float bits (float x)       { return 16.0f - 12.0f * x; }                                  // 16bit → 4bit
    static float rateHz (float x, double sr) { return (float) (sr * std::pow (3000.0 / sr, (double) x)); } // sr → 3kHz
    static float toneHz (float x)     { return 20000.0f * std::pow (1500.0f / 20000.0f, x); }          // 20k → 1.5kHz
    static float driveK (float x)     { return 1.0f + 2.5f * x; }
    static float wobbleMs (float x)   { return 3.0f * x; }
    static float noiseDb (float x)    { return -66.0f + 34.0f * x; }                                  // -66 → -32 dBFS
};

class LofiCore
{
public:
    static constexpr float baseDelayMs = 4.0f;

    void prepare (double sampleRate)
    {
        sr = sampleRate;
        latency = (int) std::lround (baseDelayMs * 0.001 * sr);
        bufSize = 1;
        while (bufSize < latency * 2 + 8) bufSize <<= 1;
        for (auto& c : ch) { c.buf.assign ((size_t) bufSize, 0.0f); c.reset(); }
        writePos = 0;
        wowPhase = flutterPhase = humPhase = 0.0;
        ratePhase = 0.0;
        crackleEnv = 0.0f; crackleSign = 1.0f;
        rng = 0x9E3779B9u;
        smoothed = target;
        snapOnNextParams = true; // prepare 直後の最初の setParams は補間せず即座に反映
        updateCoefficients();
    }

    int getLatencySamples() const { return latency; }

    void setParams (const LofiParams& p)
    {
        params = p;
        const float a = std::clamp (p.amount, 0.0f, 1.0f);
        target.bits   = a * std::clamp (p.depths.bits,   0.0f, 1.0f);
        target.rate   = a * std::clamp (p.depths.rate,   0.0f, 1.0f);
        target.noise  = a * std::clamp (p.depths.noise,  0.0f, 1.0f);
        target.tone   = a * std::clamp (p.depths.tone,   0.0f, 1.0f);
        target.wobble = a * std::clamp (p.depths.wobble, 0.0f, 1.0f);
        target.mix    = std::clamp (p.mix, 0.0f, 1.0f);
        target.gain   = std::pow (10.0f, std::clamp (p.outputDb, -24.0f, 24.0f) / 20.0f);
        if (snapOnNextParams) { smoothed = target; snapOnNextParams = false; updateCoefficients(); }
    }

    // r は nullptr ならモノラル
    void process (float* l, float* r, int numSamples)
    {
        int done = 0;
        while (done < numSamples)
        {
            const int n = std::min (subBlock, numSamples - done);
            stepSmoothing();
            updateCoefficients();
            processChunk (l + done, r ? r + done : nullptr, n);
            done += n;
        }
    }

private:
    struct Values { float bits = 0, rate = 0, noise = 0, tone = 0, wobble = 0, mix = 1, gain = 1; };

    struct Channel
    {
        std::vector<float> buf;
        float held = 0.0f;
        float z1 = 0.0f, z2 = 0.0f;   // ローパス2段の状態
        float hissLp = 0.0f;
        void reset() { held = z1 = z2 = hissLp = 0.0f; }
    };

    static constexpr int subBlock = 32;

    void stepSmoothing()
    {
        // 約 20ms の一次遅れ(32サンプルごとに更新)
        const float k = 1.0f - std::exp (-(float) subBlock / (0.02f * (float) sr));
        auto step = [k] (float& v, float t) { v += (t - v) * k; if (std::fabs (t - v) < 1.0e-5f) v = t; };
        step (smoothed.bits, target.bits);   step (smoothed.rate, target.rate);
        step (smoothed.noise, target.noise); step (smoothed.tone, target.tone);
        step (smoothed.wobble, target.wobble);
        step (smoothed.mix, target.mix);     step (smoothed.gain, target.gain);
    }

    void updateCoefficients()
    {
        // 一次ローパス×2段(12dB/oct)。共振がないので係数を動かしてもリンギングしない
        const double fc = std::min ((double) Mapping::toneHz (smoothed.tone), sr * 0.45);
        lpCoef = (float) (1.0 - std::exp (-2.0 * 3.14159265358979323846 * fc / sr));
    }

    float nextRandom() // -1〜1(xorshift32、再現性のため固定シード)
    {
        rng ^= rng << 13; rng ^= rng >> 17; rng ^= rng << 5;
        return (float) ((double) rng / 4294967295.0 * 2.0 - 1.0);
    }

    float readDelay (const Channel& c, float delaySamples) const
    {
        float pos = (float) writePos - delaySamples;
        while (pos < 0.0f) pos += (float) bufSize;
        const int i0 = (int) pos;
        const float frac = pos - (float) i0;
        const float s0 = c.buf[(size_t) (i0 & (bufSize - 1))];
        const float s1 = c.buf[(size_t) ((i0 + 1) & (bufSize - 1))];
        return s0 + (s1 - s0) * frac;
    }

    void processChunk (float* l, float* r, int n)
    {
        const Values v = smoothed;
        const int numCh = r ? 2 : 1;
        float* io[2] = { l, r };

        const bool doBits = v.bits > 0.0f, doRate = v.rate > 0.0f, doTone = v.tone > 0.0f, doNoise = v.noise > 0.0f;
        const float steps = std::pow (2.0f, Mapping::bits (v.bits) - 1.0f);
        const double rateInc = (double) Mapping::rateHz (v.rate, sr) / sr;
        const float k = Mapping::driveK (v.tone);
        const float wobbleDepth = Mapping::wobbleMs (v.wobble) * 0.001f * (float) sr;
        const float noiseAmp = doNoise ? std::pow (10.0f, Mapping::noiseDb (v.noise) / 20.0f) : 0.0f;
        const double twoPi = 2.0 * 3.14159265358979323846;
        const double hissCoef = 1.0 - std::exp (-twoPi * 6000.0 / sr);

        for (int i = 0; i < n; ++i)
        {
            // --- Wobble(ワウ 0.5Hz + フラッター 5.3Hz) ---
            const float mod = v.wobble > 0.0f
                ? wobbleDepth * (0.8f * (float) std::sin (wowPhase) + 0.2f * (float) std::sin (flutterPhase))
                : 0.0f;
            wowPhase += twoPi * 0.5 / sr;     if (wowPhase > twoPi) wowPhase -= twoPi;
            flutterPhase += twoPi * 5.3 / sr; if (flutterPhase > twoPi) flutterPhase -= twoPi;

            // --- Rate: サンプル&ホールドの更新タイミング(左右共通) ---
            bool latch = true;
            if (doRate) { ratePhase += rateInc; latch = ratePhase >= 1.0; if (latch) ratePhase -= 1.0; }

            // --- ノイズ(左右共通のクラックル/ハム + 左右別のヒス) ---
            float crackle = 0.0f, hum = 0.0f;
            if (doNoise)
            {
                if (params.noiseType == NoiseType::Vinyl)
                {
                    const float perSec = 2.0f + 28.0f * v.noise;
                    if ((nextRandom() * 0.5f + 0.5f) < perSec / (float) sr)
                    {
                        crackleEnv = 0.3f + 0.7f * (nextRandom() * 0.5f + 0.5f);
                        crackleSign = nextRandom() >= 0.0f ? 1.0f : -1.0f;
                    }
                    crackle = crackleEnv * crackleSign * noiseAmp * 6.0f;
                    crackleSign = -crackleSign * 0.9f;            // 細かく振動して減衰する「プチッ」
                    crackleEnv *= 0.94f;
                }
                else if (params.noiseType == NoiseType::Hum)
                {
                    hum = noiseAmp * 1.2f * (float) (std::sin (humPhase) + 0.5 * std::sin (2.0 * humPhase) + 0.25 * std::sin (3.0 * humPhase));
                    humPhase += twoPi * 50.0 / sr; if (humPhase > twoPi) humPhase -= twoPi;
                }
            }
            const float hissGain = params.noiseType == NoiseType::Tape ? 1.6f : (params.noiseType == NoiseType::Vinyl ? 0.5f : 0.3f);

            for (int c = 0; c < numCh; ++c)
            {
                auto& st = ch[(size_t) c];
                const float in = io[c][i];
                st.buf[(size_t) writePos] = in;
                const float dry = st.buf[(size_t) ((writePos - latency) & (bufSize - 1))];

                float s = v.wobble > 0.0f ? readDelay (st, (float) latency + mod) : dry;

                if (doBits) s = std::round (s * steps) / steps;
                if (doRate) { if (latch) st.held = s; s = st.held; }
                {
                    // Tone を使わないときもフィルタは回しておく(オンにした瞬間の段差を防ぐ)
                    const float sat = doTone ? std::tanh (k * s) / k : s;
                    st.z1 += lpCoef * (sat - st.z1);
                    st.z2 += lpCoef * (st.z1 - st.z2);
                    if (doTone) s = st.z2;
                }
                if (doNoise)
                {
                    st.hissLp += (float) hissCoef * (nextRandom() - st.hissLp);
                    s += st.hissLp * noiseAmp * hissGain * 2.0f + crackle + hum;
                }

                io[c][i] = (s * v.mix + dry * (1.0f - v.mix)) * v.gain;
            }
            writePos = (writePos + 1) & (bufSize - 1);
        }
    }

    double sr = 48000.0;
    int latency = 192, bufSize = 512, writePos = 0;
    Channel ch[2];
    LofiParams params {};
    Values target {}, smoothed {};
    float lpCoef = 1.0f;
    double wowPhase = 0, flutterPhase = 0, humPhase = 0, ratePhase = 0;
    float crackleEnv = 0.0f, crackleSign = 1.0f;
    std::uint32_t rng = 0x9E3779B9u;
    bool snapOnNextParams = true;
};
} // namespace hazefi
