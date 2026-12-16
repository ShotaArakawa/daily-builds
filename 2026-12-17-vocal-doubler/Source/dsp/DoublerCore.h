// WingVox — ボーカル用ダブラー(ADT)の DSP 本体(JUCE 非依存)
//
// 処理の流れ:
//   入力(L/R) ─┬────────────────────────────── ドライ(そのまま中央)
//              └ 中央成分 (L+R)/2 → ローカット(HPF 2次) → 軽いハイカット
//                   → 声部 ×N(それぞれ別のディレイ時間+ゆっくり揺れる遅延=微小なピッチ揺れ)
//                   → 左右にパン → ドライに足す
//
// - 揺れはスムーズな乱数(コサイン補間)で、遅延時間を数 ms 動かす → 数〜十数セントのピッチ揺れ
//   (テープ ADT / 人が2回歌ったときのズレに近い)。声部ごとに別の乱数・別の速さなので、
//   モノラルにまとめても櫛形フィルタの谷が一か所に固定されない。
// - shift(半音)≠0 のときは 2タップのクロスフェード型ピッチシフト(ハモり・オクターブ用、Pro)。
// - ドライは遅延なし(レイテンシ 0)。
#pragma once

#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <vector>

namespace wingvox
{
constexpr int kMaxVoices = 6;
constexpr double kPi = 3.14159265358979323846;

struct DoublerParams
{
    float amount   = 0.5f;   // 1ノブ(0..1): 声部の音量・揺れの深さ・ズレ時間が連動
    float outputDb = 0.0f;
    bool  monoCheck = false; // モノラルで聴く(互換チェック用)
    // ここから下は Pro 版で変更できる(無料版は既定値のまま)
    int   voices   = 2;      // 2 / 4 / 6
    int   shiftSemis = 0;    // ダブルのピッチ(半音, -12..+12)
    float lowCutHz = 150.0f; // ダブルのローカット
    float spread   = -1.0f;  // 左右の広がり 0..1(負なら amount から自動)
    // テスト用(プラグインでは常に 1)
    float dry = 1.0f;
};

// amount から決まる値(UI 表示とテストでも使う)
struct Macro
{
    float wetGain;   // ダブル全体の音量(声部数に依存しない)
    float depthMs;   // 遅延の揺れ幅(±)
    float timeScale; // 声部ごとの基本ディレイ時間の倍率
    float spread;    // 左右の広がり
};

inline Macro macroFor (float amount)
{
    const float a = std::clamp (amount, 0.0f, 1.0f);
    Macro m;
    m.wetGain   = 0.85f * std::pow (a, 0.7f);
    m.depthMs   = 0.5f + 4.0f * a;
    m.timeScale = 0.8f + 0.4f * a;
    m.spread    = 0.65f + 0.35f * a;
    return m;
}

// 声部ごとの設定: 基本ディレイ(ms)・揺れの速さ(Hz)・パンの向き/位置(-1..1)
struct VoiceSpec { float baseMs, rateHz, pan; };
constexpr std::array<VoiceSpec, kMaxVoices> kVoiceSpecs { {
    { 14.0f, 0.73f, -1.0f },
    { 21.0f, 0.61f,  1.0f },
    { 27.0f, 0.89f, -0.55f },
    { 11.0f, 1.07f,  0.55f },
    { 33.0f, 0.52f, -0.8f },
    { 24.0f, 0.97f,  0.8f },
} };

// 決定的な乱数(テストで同じ結果になるように)
struct Rng
{
    uint32_t s = 1;
    float next() // -1..1
    {
        s ^= s << 13; s ^= s >> 17; s ^= s << 5;
        return (float) ((double) s / 4294967295.0 * 2.0 - 1.0);
    }
};

// コサイン補間のなめらかな乱数(-1..1)
struct SmoothNoise
{
    Rng rng;
    float p0 = 0.0f, p1 = 0.0f, t = 0.0f, inc = 0.0f;
    void reset (uint32_t seed, float rateHz, double sr)
    {
        rng.s = seed * 2654435761u + 12345u;
        p0 = rng.next() * 0.5f; p1 = rng.next();
        t = 0.0f;
        inc = (float) (rateHz / sr);
    }
    float tick()
    {
        t += inc;
        if (t >= 1.0f)
        {
            t -= 1.0f;
            p0 = p1;
            p1 = rng.next();
        }
        const float w = 0.5f - 0.5f * (float) std::cos (kPi * t);
        return p0 + (p1 - p0) * w;
    }
};

// RBJ バイカッド(ハイパス)
struct Biquad
{
    float b0 = 1, b1 = 0, b2 = 0, a1 = 0, a2 = 0, z1 = 0, z2 = 0;
    void setHighPass (double fc, double sr, double q = 0.70710678)
    {
        fc = std::clamp (fc, 5.0, sr * 0.45);
        const double w = 2.0 * kPi * fc / sr, c = std::cos (w), al = std::sin (w) / (2.0 * q);
        const double a0 = 1.0 + al;
        b0 = (float) ((1.0 + c) * 0.5 / a0); b1 = (float) (-(1.0 + c) / a0); b2 = b0;
        a1 = (float) (-2.0 * c / a0); a2 = (float) ((1.0 - al) / a0);
    }
    float process (float x)
    {
        const float y = b0 * x + z1;
        z1 = b1 * x - a1 * y + z2;
        z2 = b2 * x - a2 * y;
        return y;
    }
    void clear() { z1 = z2 = 0.0f; }
};

class DoublerCore
{
public:
    void prepare (double sampleRate)
    {
        sr = sampleRate;
        // 最大: 基本 40ms + 揺れ 4.5ms + ピッチシフト窓 40ms → 余裕をみて 120ms
        bufSize = 1;
        while (bufSize < (int) (sr * 0.12) + 8) bufSize <<= 1;
        buf.assign ((size_t) bufSize, 0.0f);
        windowSamples = (float) (0.040 * sr);
        lpCoef = (float) (1.0 - std::exp (-2.0 * kPi * 9000.0 / sr));
        smoothCoef = (float) (1.0 - std::exp (-1.0 / (0.02 * sr)));
        corrCoef = (float) (1.0 - std::exp (-1.0 / (0.3 * sr)));
        reset();
    }

    void reset()
    {
        std::fill (buf.begin(), buf.end(), 0.0f);
        writePos = 0;
        hpf.clear();
        lpState = 0.0f;
        for (int i = 0; i < kMaxVoices; ++i)
        {
            auto& v = voices[(size_t) i];
            v.noise.reset ((uint32_t) (i + 1), kVoiceSpecs[(size_t) i].rateHz, sr);
            v.shiftPhase = (float) i / kMaxVoices;
            v.mod = 0.0f;
            v.gain = 0.0f;
        }
        cur = target = computeTargets (params);
        appliedLowCut = -1.0f;
        sLL = sRR = sLR = 0.0f;
    }

    void setParams (const DoublerParams& p)
    {
        params = p;
        target = computeTargets (p);
        if (std::abs (p.lowCutHz - appliedLowCut) > 0.01f)
        {
            hpf.setHighPass (p.lowCutHz, sr);
            appliedLowCut = p.lowCutHz;
        }
    }

    // l, r: 入出力(r が nullptr ならモノラル入力 → l に左だけ書く。プラグインでは常にステレオ出力で呼ぶ)
    // inR: モノラル入力をステレオに広げる場合は l と r に同じ入力を入れて呼べばよい
    void process (float* l, float* r, int n)
    {
        const int nv = std::clamp (params.voices, 1, kMaxVoices);
        const int shift = std::clamp (params.shiftSemis, -24, 24);
        const float ratio = (float) std::pow (2.0, shift / 12.0);
        const float shiftRate = 1.0f - ratio; // 1サンプルあたりのオフセット変化
        const bool useShift = shift != 0;
        const float msToS = (float) (sr / 1000.0);
        const int mask = bufSize - 1;

        for (int i = 0; i < n; ++i)
        {
            // パラメータの補間(約 20ms)
            cur.wetGain  += smoothCoef * (target.wetGain  - cur.wetGain);
            cur.depthMs  += smoothCoef * (target.depthMs  - cur.depthMs);
            cur.timeScale += smoothCoef * (target.timeScale - cur.timeScale);
            cur.spread   += smoothCoef * (target.spread   - cur.spread);
            cur.outGain  += smoothCoef * (target.outGain  - cur.outGain);
            cur.dry      += smoothCoef * (target.dry      - cur.dry);

            const float inL = l[i];
            const float inR = r != nullptr ? r[i] : inL;
            float mid = 0.5f * (inL + inR);
            mid = hpf.process (mid);
            lpState += lpCoef * (mid - lpState);
            buf[(size_t) writePos] = lpState;

            float wl = 0.0f, wr = 0.0f;
            const float perVoice = cur.wetGain * std::sqrt (2.0f / (float) nv);
            for (int k = 0; k < kMaxVoices; ++k)
            {
                auto& v = voices[(size_t) k];
                const float m = v.noise.tick(); // 声部が使われていなくても位相は進める(切替で揃わないように)
                v.mod = m;
                const float gTarget = k < nv ? perVoice : 0.0f;
                v.gain += smoothCoef * (gTarget - v.gain);
                if (v.gain < 1.0e-6f && gTarget <= 0.0f)
                    continue;

                const auto& spec = kVoiceSpecs[(size_t) k];
                const float d = (spec.baseMs * cur.timeScale + cur.depthMs * m) * msToS;
                float y;
                if (! useShift)
                {
                    y = read ((float) writePos - d, mask);
                }
                else
                {
                    v.shiftPhase += shiftRate / windowSamples;
                    v.shiftPhase -= std::floor (v.shiftPhase);
                    float pb = v.shiftPhase + 0.5f;
                    pb -= std::floor (pb);
                    const float ga = (float) std::sin (kPi * v.shiftPhase);
                    const float gb = (float) std::sin (kPi * pb);
                    y = ga * ga * read ((float) writePos - d - v.shiftPhase * windowSamples, mask)
                      + gb * gb * read ((float) writePos - d - pb * windowSamples, mask);
                }
                const float pan = spec.pan * cur.spread;
                const float ang = (float) ((pan + 1.0f) * kPi * 0.25);
                wl += y * v.gain * std::cos (ang);
                wr += y * v.gain * std::sin (ang);
            }

            float oL = (cur.dry * inL + wl) * cur.outGain;
            float oR = (cur.dry * inR + wr) * cur.outGain;

            // 相関(-1..+1)メーター用
            sLL += corrCoef * (oL * oL - sLL);
            sRR += corrCoef * (oR * oR - sRR);
            sLR += corrCoef * (oL * oR - sLR);

            if (params.monoCheck)
                oL = oR = 0.5f * (oL + oR);

            l[i] = oL;
            if (r != nullptr) r[i] = oR;
            writePos = (writePos + 1) & mask;
        }
    }

    float getCorrelation() const
    {
        const float den = std::sqrt (sLL * sRR);
        return den > 1.0e-9f ? std::clamp (sLR / den, -1.0f, 1.0f) : 1.0f;
    }
    float getVoiceMod (int k) const { return voices[(size_t) k].mod; }

private:
    struct Targets { float wetGain, depthMs, timeScale, spread, outGain, dry; };
    struct Voice { SmoothNoise noise; float shiftPhase = 0.0f, mod = 0.0f, gain = 0.0f; };

    static Targets computeTargets (const DoublerParams& p)
    {
        const auto m = macroFor (p.amount);
        Targets t;
        t.wetGain = m.wetGain;
        t.depthMs = m.depthMs;
        t.timeScale = m.timeScale;
        t.spread = p.spread >= 0.0f ? std::clamp (p.spread, 0.0f, 1.0f) : m.spread;
        t.outGain = std::pow (10.0f, p.outputDb / 20.0f);
        t.dry = p.dry;
        return t;
    }

    // 4点エルミート補間
    float read (float pos, int mask) const
    {
        const float fl = std::floor (pos);
        const float f = pos - fl;
        const int i1 = (int) fl & mask;
        const float y0 = buf[(size_t) ((i1 - 1) & mask)], y1 = buf[(size_t) i1];
        const float y2 = buf[(size_t) ((i1 + 1) & mask)], y3 = buf[(size_t) ((i1 + 2) & mask)];
        const float c1 = 0.5f * (y2 - y0);
        const float c2 = y0 - 2.5f * y1 + 2.0f * y2 - 0.5f * y3;
        const float c3 = 0.5f * (y3 - y0) + 1.5f * (y1 - y2);
        return ((c3 * f + c2) * f + c1) * f + y1;
    }

    double sr = 48000.0;
    std::vector<float> buf;
    int bufSize = 0, writePos = 0;
    float windowSamples = 1920.0f, lpCoef = 0.7f, lpState = 0.0f, smoothCoef = 0.001f, corrCoef = 0.0001f;
    float appliedLowCut = -1.0f;
    float sLL = 0, sRR = 0, sLR = 0;
    Biquad hpf;
    std::array<Voice, kMaxVoices> voices {};
    DoublerParams params;
    Targets cur {}, target {};
};
} // namespace wingvox
