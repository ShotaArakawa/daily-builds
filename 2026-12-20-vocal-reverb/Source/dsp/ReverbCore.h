// HaloVox — ボーカル用ワンノブ・リバーブの DSP(JUCE 非依存・ヘッダのみ)
//
// 信号の流れ:
//   入力 ─┬───────────────────────────────────────────────┬─► 出力
//         │                                               │
//         └► 中央成分 → プリディレイ → 拡散(オールパス×4)  │
//              → FDN(8本の遅延線 + ハウスホルダー行列 + 高域減衰)
//              → ローカット/ハイカット(濁り・刺さり除去) → 幅 → ダッキング ─┘
//
// SPACE(1ノブ)で 残響量・残響時間(RT60)・プリディレイ・高域の減衰・ローカット・ダッキング量 が連動する。
#pragma once

#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <vector>

namespace halovox
{
constexpr int kLines = 8;
constexpr float kPi = 3.14159265358979f;

enum Mode { Auto = 0, Room = 1, Plate = 2, Hall = 3 };

struct ReverbParams
{
    float amount   = 0.45f; // SPACE 0..1
    float outputDb = 0.0f;
    // Pro 版の個別調整(負の値 = SPACE から自動)
    int   mode       = Auto;
    float preDelayMs = -1.0f; // 0..200
    float duck       = -1.0f; // 0..1
    float width      = -1.0f; // 0..1.5
};

// SPACE から各値を決める(ここを耳で調整する)
struct Macro
{
    float wet;      // 残響の音量(原音比・リニア)
    float rt60;     // 残響時間 [s]
    float preMs;    // プリディレイ [ms]
    float dampHz;   // ループ内の高域減衰の効き始め
    float lowCut;   // 残響のローカット [Hz]
    float highCut;  // 残響のハイカット [Hz]
    float duck;     // ダッキング量 0..1
    float width;    // 残響の広がり
};

inline Macro macroFor (float a)
{
    a = std::clamp (a, 0.0f, 1.0f);
    Macro m;
    m.wet     = 0.5f * std::pow (a, 1.3f);           // 50% で約 -14dB、100% で -6dB
    m.rt60    = 0.35f + 2.85f * std::pow (a, 1.5f);   // 部屋 0.35s → ホール 3.2s
    m.preMs   = 8.0f + 37.0f * a;                     // 8 → 45ms(残響が長いほど歌から離す)
    m.dampHz  = 9000.0f - 4500.0f * a;                // 長いほど奥で暗く
    m.lowCut  = 280.0f - 100.0f * a;
    m.highCut = 10000.0f - 3000.0f * a;
    m.duck    = 0.3f + 0.3f * a;                      // 長いほど歌っている間は引っ込める
    m.width   = 0.8f + 0.2f * a;
    return m;
}

struct ModeSpec { float size; float diffusion; float dampScale; };
inline ModeSpec modeSpec (int mode)
{
    switch (mode)
    {
        case Room:  return { 0.45f, 0.62f, 1.00f };
        case Plate: return { 0.62f, 0.75f, 1.45f }; // 密度が高く明るい
        case Hall:  return { 1.00f, 0.70f, 0.85f };
        default:    return { 0.80f, 0.68f, 1.00f }; // Auto
    }
}

// size=1 のときの遅延線の長さ [ms](互いに素に近い値)
constexpr std::array<float, kLines> kLineMs { 29.7f, 37.1f, 41.1f, 43.7f, 53.3f, 59.9f, 67.7f, 73.9f };
constexpr std::array<float, 4> kDiffMs { 4.77f, 3.59f, 12.73f, 9.31f };
// 出力の取り出し方(L と R で直交する符号パターン → 左右の相関が低くなる)
constexpr std::array<float, kLines> kOutL { 1, 1, 1, 1, 1, 1, 1, 1 };
constexpr std::array<float, kLines> kOutR { 1, -1, 1, -1, 1, -1, 1, -1 };
constexpr std::array<float, kLines> kInSign { 1, -1, 1, 1, -1, 1, -1, -1 };

class DelayLine
{
public:
    void resize (int n) { buf.assign ((size_t) std::max (n, 4), 0.0f); pos = 0; }
    void clear() { std::fill (buf.begin(), buf.end(), 0.0f); pos = 0; }
    float read (int delay) const
    {
        int i = pos - delay;
        if (i < 0) i += (int) buf.size();
        return buf[(size_t) i];
    }
    float readFrac (float delay) const
    {
        const int d = (int) delay;
        const float f = delay - (float) d;
        return read (d) * (1.0f - f) + read (d + 1) * f;
    }
    void write (float v) { buf[(size_t) pos] = v; if (++pos >= (int) buf.size()) pos = 0; }
    int capacity() const { return (int) buf.size(); }
private:
    std::vector<float> buf;
    int pos = 0;
};

struct Biquad
{
    float b0 = 1, b1 = 0, b2 = 0, a1 = 0, a2 = 0, z1 = 0, z2 = 0;
    void setHighPass (double fs, double f) { set (fs, f, true); }
    void setLowPass  (double fs, double f) { set (fs, f, false); }
    void set (double fs, double f, bool hp)
    {
        f = std::clamp (f, 10.0, fs * 0.45);
        const double w = 2.0 * 3.14159265358979 * f / fs, c = std::cos (w), s = std::sin (w);
        const double alpha = s / (2.0 * 0.70710678);
        const double a0 = 1.0 + alpha;
        if (hp) { b0 = (float) ((1 + c) / 2 / a0); b1 = (float) (-(1 + c) / a0); b2 = b0; }
        else    { b0 = (float) ((1 - c) / 2 / a0); b1 = (float) ((1 - c) / a0);  b2 = b0; }
        a1 = (float) (-2 * c / a0); a2 = (float) ((1 - alpha) / a0);
    }
    float process (float x)
    {
        const float y = b0 * x + z1;
        z1 = b1 * x - a1 * y + z2;
        z2 = b2 * x - a2 * y;
        return y;
    }
    void reset() { z1 = z2 = 0; }
};

class ReverbCore
{
public:
    void prepare (double sampleRate)
    {
        fs = sampleRate;
        preDelay.resize ((int) std::ceil (0.25 * fs) + 4);
        for (int i = 0; i < 4; ++i)
            diff[(size_t) i].resize ((int) std::ceil (kDiffMs[(size_t) i] * 0.001 * fs) + 4);
        for (auto& l : lines)
            l.resize ((int) std::ceil (0.08 * fs) + 4);
        builtMode = -1;
        setParams (params);
        reset();
    }

    void reset()
    {
        preDelay.clear();
        for (auto& d : diff) d.clear();
        for (auto& l : lines) l.clear();
        damp.fill (0.0f);
        for (auto& b : hpL) b.reset();
        for (auto& b : hpR) b.reset();
        lpL.reset(); lpR.reset();
        env = 0.0f;
        const auto t = targets();
        wetSm = t.wet; duckSm = 1.0f; preSm = t.preSamples; outSm = t.out;
        duckDb = 0.0f;
    }

    void setParams (const ReverbParams& p)
    {
        params = p;
        if (fs <= 0) return;
        if (p.mode != builtMode) buildMode (p.mode);
        const auto m = macroFor (p.amount);
        const auto ms = modeSpec (p.mode);
        // 遅延線ごとのフィードバック量: RT60 で -60dB になる
        for (int i = 0; i < kLines; ++i)
            gain[(size_t) i] = (float) std::pow (10.0, -3.0 * (double) len[(size_t) i] / ((double) m.rt60 * fs));
        dampCoef = (float) (1.0 - std::exp (-2.0 * 3.14159265358979 * std::min (m.dampHz * ms.dampScale, (float) fs * 0.45f) / fs));
        if (std::abs (m.lowCut - curLowCut) > 0.5f || std::abs (m.highCut - curHighCut) > 1.0f)
        {
            curLowCut = m.lowCut; curHighCut = m.highCut;
            for (auto* b : { &hpL[0], &hpL[1], &hpR[0], &hpR[1] }) { const float z1 = b->z1, z2 = b->z2; b->setHighPass (fs, m.lowCut); b->z1 = z1; b->z2 = z2; }
            for (auto* b : { &lpL, &lpR }) { const float z1 = b->z1, z2 = b->z2; b->setLowPass (fs, m.highCut); b->z1 = z1; b->z2 = z2; }
        }
        rt60 = m.rt60;
    }

    // l, r をその場で処理(r == nullptr ならモノ)
    void process (float* l, float* r, int n)
    {
        const auto t = targets();
        const float sm  = (float) (1.0 - std::exp (-1.0 / (0.02 * fs)));   // 20ms で補間
        const float atk = (float) (1.0 - std::exp (-1.0 / (0.008 * fs)));
        const float rel = (float) (1.0 - std::exp (-1.0 / (0.06 * fs)));
        const float duckAtk = (float) (1.0 - std::exp (-1.0 / (0.03 * fs)));
        const float duckRel = (float) (1.0 - std::exp (-1.0 / (0.25 * fs)));
        const float diffG = diffusion;
        const float width = t.width;

        for (int i = 0; i < n; ++i)
        {
            const float inL = l[i];
            const float inR = r ? r[i] : inL;
            const float mid = 0.5f * (inL + inR);

            wetSm += sm * (t.wet - wetSm);
            preSm += sm * (t.preSamples - preSm);
            outSm += sm * (t.out - outSm);

            // ダッキング: 入力のエンベロープ(dB)が大きいほど残響を下げる(最大 -12dB × 量)
            const float a = std::max (std::abs (inL), std::abs (inR));
            env += (a > env ? atk : rel) * (a - env);
            const float envDb = 20.0f * std::log10 (env + 1e-9f);
            const float red = t.duck * 12.0f * std::clamp ((envDb + 42.0f) / 30.0f, 0.0f, 1.0f);
            const float dTarget = std::pow (10.0f, -red / 20.0f);
            duckSm += (dTarget < duckSm ? duckAtk : duckRel) * (dTarget - duckSm);

            // プリディレイ
            preDelay.write (mid);
            float x = preDelay.readFrac (std::max (preSm, 0.0f));

            // 拡散(オールパス)。2段目と4段目の出力を初期反射として左右に使う
            float early2 = 0.0f;
            for (int k = 0; k < 4; ++k)
            {
                auto& d = diff[(size_t) k];
                const float delayed = d.read (diffLen[(size_t) k]);
                const float v = x + diffG * delayed;
                d.write (v);
                x = delayed - diffG * v;
                if (k == 1) early2 = x;
            }

            // FDN
            std::array<float, kLines> o {};
            float sum = 0.0f;
            for (int k = 0; k < kLines; ++k)
            {
                float v = lines[(size_t) k].read (len[(size_t) k]);
                damp[(size_t) k] += dampCoef * (v - damp[(size_t) k]);
                v = damp[(size_t) k] * gain[(size_t) k];
                o[(size_t) k] = v;
                sum += v;
            }
            const float h = sum * (2.0f / (float) kLines);
            float wl = 0.0f, wr = 0.0f;
            for (int k = 0; k < kLines; ++k)
            {
                lines[(size_t) k].write (o[(size_t) k] - h + kInSign[(size_t) k] * x * 0.5f);
                wl += kOutL[(size_t) k] * o[(size_t) k];
                wr += kOutR[(size_t) k] * o[(size_t) k];
            }
            wl = wl * 0.35f + early2 * 0.3f;
            wr = wr * 0.35f + x * 0.3f;

            // 濁り(低域)・刺さり(高域)を除去
            wl = lpL.process (hpL[1].process (hpL[0].process (wl)));
            wr = lpR.process (hpR[1].process (hpR[0].process (wr)));

            // 幅(M/S)
            const float wm = 0.5f * (wl + wr), ws = 0.5f * (wl - wr) * width;
            wl = wm + ws; wr = wm - ws;

            const float g = wetSm * duckSm;
            if (t.wet <= 0.0f && wetSm < 1e-6f)
            {
                l[i] = inL * outSm;
                if (r) r[i] = inR * outSm;
            }
            else
            {
                lastWet = std::max (std::abs (wl), std::abs (wr)) * g;
                l[i] = (inL + g * wl) * outSm;
                if (r) r[i] = (inR + g * wr) * outSm;
            }
        }
        duckDb = 20.0f * std::log10 (std::max (duckSm, 1e-6f));
    }

    // 表示・テスト用
    float getRt60() const { return rt60; }
    float getPreDelayMs() const { return (float) (preSm / fs * 1000.0); }
    float getDuckDb() const { return duckDb; }   // 0 〜 -12
    float getWetLevel() const { return lastWet; }
    int   getLineLength (int k) const { return len[(size_t) k]; }
    double getSampleRate() const { return fs; }

    // 実際に使う値(自動 or Pro の個別値)
    struct Targets { float wet, preSamples, duck, width, out; };
    Targets targets() const
    {
        const auto m = macroFor (params.amount);
        Targets t;
        t.wet = params.amount <= 0.0f ? 0.0f : m.wet;
        const float pre = params.preDelayMs >= 0.0f ? std::min (params.preDelayMs, 200.0f) : m.preMs;
        t.preSamples = (float) (pre * 0.001 * fs);
        t.duck  = params.duck  >= 0.0f ? std::clamp (params.duck, 0.0f, 1.0f) : m.duck;
        t.width = params.width >= 0.0f ? std::clamp (params.width, 0.0f, 1.5f) : m.width;
        t.out = std::pow (10.0f, params.outputDb / 20.0f);
        return t;
    }

private:
    void buildMode (int mode)
    {
        const auto ms = modeSpec (mode);
        for (int k = 0; k < kLines; ++k)
        {
            int n = (int) std::lround (kLineMs[(size_t) k] * ms.size * 0.001 * fs);
            n |= 1;
            len[(size_t) k] = std::clamp (n, 2, lines[(size_t) k].capacity() - 2);
        }
        for (int k = 0; k < 4; ++k)
            diffLen[(size_t) k] = std::clamp ((int) std::lround (kDiffMs[(size_t) k] * 0.001 * fs), 1, diff[(size_t) k].capacity() - 2);
        diffusion = ms.diffusion;
        // 部屋の形が変わるので残響を消してから切り替える
        for (auto& l : lines) l.clear();
        damp.fill (0.0f);
        builtMode = mode;
    }

    double fs = 0.0;
    ReverbParams params;
    int builtMode = -1;

    DelayLine preDelay;
    std::array<DelayLine, 4> diff;
    std::array<int, 4> diffLen {};
    std::array<DelayLine, kLines> lines;
    std::array<int, kLines> len {};
    std::array<float, kLines> gain {};
    std::array<float, kLines> damp {};
    float dampCoef = 0.5f, diffusion = 0.68f;
    std::array<Biquad, 2> hpL, hpR;
    Biquad lpL, lpR;
    float curLowCut = -1, curHighCut = -1;

    float env = 0, wetSm = 0, duckSm = 1, preSm = 0, outSm = 1;
    float duckDb = 0, lastWet = 0, rt60 = 1;
};
} // namespace halovox
