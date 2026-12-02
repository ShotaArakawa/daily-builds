// JUCE不要のDSPユニットテスト。 cmake -DSILK_BUILD_PLUGIN=OFF でも動く。
#include "../Source/dsp/DeEsserCore.h"

#include <cmath>
#include <cstdio>
#include <vector>

static int failures = 0;
#define CHECK(cond, msg) do { if (!(cond)) { std::printf ("FAIL: %s\n", msg); ++failures; } else { std::printf ("ok  : %s\n", msg); } } while (0)

static constexpr double sr = 48000.0;
static constexpr double pi = 3.14159265358979323846;

static std::vector<float> sine (double hz, float amp, int n)
{
    std::vector<float> v ((size_t) n);
    for (int i = 0; i < n; ++i) v[(size_t) i] = amp * (float) std::sin (2.0 * pi * hz * i / sr);
    return v;
}

static float rms (const std::vector<float>& v, int from)
{
    double s = 0; int n = 0;
    for (int i = from; i < (int) v.size(); ++i) { s += (double) v[(size_t) i] * v[(size_t) i]; ++n; }
    return (float) std::sqrt (s / std::max (n, 1));
}

static float db (float ratio) { return 20.0f * std::log10 (std::max (ratio, 1.0e-9f)); }

// 単一サイン(L=R)を処理して入出力のRMS比(dB)を返す
static float runSine (const silkess::DeEsserParams& p, double hz, float amp, float* grOut = nullptr)
{
    silkess::DeEsserCore d; d.prepare (sr); d.setParams (p);
    auto L = sine (hz, amp, 24000), R = L, in = L;
    d.process (L.data(), R.data(), (int) L.size());
    if (grOut) *grOut = d.getGainReductionDb();
    return db (rms (L, 12000) / rms (in, 12000));
}

int main()
{
    silkess::DeEsserParams base;
    base.freqHz = 6500.0f; base.thresholdDb = -30.0f; base.rangeDb = 8.0f;

    // 1) 大きな歯擦音帯域(7kHz)は削られ、range を超えない
    {
        float gr = 0;
        const float change = runSine (base, 7000.0, 0.5f, &gr);
        std::printf ("      7kHz change = %.2f dB, GR meter = %.2f dB\n", change, gr);
        CHECK (change < -6.0f, "7kHz の大きな音は 6dB 以上削られる");
        CHECK (change > -8.5f, "削り量は Range(8dB) を超えない");
        CHECK (gr > 6.0f && gr <= 8.01f, "GRメーター値が妥当(6〜8dB)");
    }

    // 2) 低い帯域(300Hz)は大きくてもほぼ触らない
    {
        const float change = runSine (base, 300.0, 0.5f);
        std::printf ("      300Hz change = %.2f dB\n", change);
        CHECK (std::fabs (change) < 0.5f, "300Hz の音はほぼ変化しない(±0.5dB)");
    }

    // 3) しきい値より小さい歯擦音は触らない
    {
        const float change = runSine (base, 7000.0, 0.005f); // ≒ -46dBFS
        CHECK (std::fabs (change) < 0.1f, "しきい値未満の 7kHz は変化しない");
    }

    // 4) Split: 低域(300Hz)はそのまま、高域(8kHz)だけ下がる
    {
        auto p = base; p.mode = silkess::Mode::Split;
        silkess::DeEsserCore d; d.prepare (sr); d.setParams (p);
        auto lo = sine (300.0, 0.4f, 24000), hi = sine (8000.0, 0.4f, 24000);
        std::vector<float> L (lo.size());
        for (size_t i = 0; i < L.size(); ++i) L[i] = lo[i] + hi[i];
        auto R = L;
        d.process (L.data(), R.data(), (int) L.size());
        // 出力から 300Hz 成分を取り出す(単一周波数へのDFT射影)
        auto amp = [&] (const std::vector<float>& v, double hz)
        {
            double re = 0, im = 0; int n = 0;
            for (int i = 12000; i < (int) v.size(); ++i) { re += v[(size_t) i] * std::cos (2 * pi * hz * i / sr); im += v[(size_t) i] * std::sin (2 * pi * hz * i / sr); ++n; }
            return (float) (2.0 * std::sqrt (re * re + im * im) / n);
        };
        const float lowDb = db (amp (L, 300.0) / 0.4f), highDb = db (amp (L, 8000.0) / 0.4f);
        std::printf ("      split: 300Hz %.2f dB / 8kHz %.2f dB\n", lowDb, highDb);
        CHECK (std::fabs (lowDb) < 0.3f, "Split: 300Hz 成分は保たれる");
        CHECK (highDb < -5.0f, "Split: 8kHz 成分だけ下がる");
    }

    // 5) 透明性: 何も削らない設定(range=0)では Wide/Split とも入力と一致
    {
        for (int m = 0; m < 2; ++m)
        {
            auto p = base; p.rangeDb = 0.0f; p.mode = (silkess::Mode) m;
            silkess::DeEsserCore d; d.prepare (sr); d.setParams (p);
            auto a = sine (5000.0, 0.7f, 4800), b = sine (440.0, 0.3f, 4800);
            std::vector<float> L (a.size());
            for (size_t i = 0; i < L.size(); ++i) L[i] = a[i] + b[i];
            auto in = L; auto R = L;
            d.process (L.data(), R.data(), (int) L.size());
            float maxErr = 0;
            for (size_t i = 0; i < L.size(); ++i) maxErr = std::max (maxErr, std::fabs (L[i] - in[i]));
            CHECK (maxErr < 1.0e-5f, m == 0 ? "Wide: range=0 で入力と一致" : "Split: range=0 で入力と完全再構成");
        }
    }

    // 6) Listen: 検出帯域だけが出る(300Hz はほぼ消える)
    {
        auto p = base; p.listen = true;
        const float change = runSine (p, 300.0, 0.5f);
        CHECK (change < -20.0f, "Listen: 帯域外(300Hz)は -20dB 以下");
    }

    // 7) Relative: 入力音量が 20dB 違っても削り量がほぼ同じ
    {
        auto p = base; p.detect = silkess::Detect::Relative; p.thresholdDb = -30.0f;
        const float loud = runSine (p, 7000.0, 0.5f), quiet = runSine (p, 7000.0, 0.05f);
        std::printf ("      relative: loud %.2f dB / quiet %.2f dB\n", loud, quiet);
        CHECK (loud < -3.0f && std::fabs (loud - quiet) < 1.0f, "Relative: 音量に依存せず同じだけ削る");
    }

    // 8) 出力ゲイン +6dB
    {
        auto p = base; p.outputDb = 6.0f;
        const float change = runSine (p, 300.0, 0.1f);
        CHECK (std::fabs (change - 6.0f) < 0.3f, "Output +6dB が反映される");
    }

    // 9) 極端な入力(フルスケールのノイズ+最大設定)で NaN/Inf が出ない、モノラルでも動く
    {
        auto p = base; p.rangeDb = 24.0f; p.thresholdDb = -60.0f; p.freqHz = 12000.0f; p.mode = silkess::Mode::Split;
        silkess::DeEsserCore d; d.prepare (44100.0); d.setParams (p);
        std::vector<float> L (44100);
        unsigned s = 12345;
        for (auto& x : L) { s = s * 1664525u + 1013904223u; x = ((s >> 9) / 8388608.0f) * 2.0f - 1.0f; }
        d.process (L.data(), nullptr, (int) L.size());
        bool finite = true; float peak = 0;
        for (float x : L) { finite = finite && std::isfinite (x); peak = std::max (peak, std::fabs (x)); }
        std::printf ("      finite=%d peak=%.3f\n", (int) finite, peak);
        CHECK (finite && peak < 2.0f, "ノイズ・最大設定・モノラルでも発散しない");
    }

    // 10) ゲインコンピュータの形
    {
        using C = silkess::DeEsserCore;
        CHECK (C::computeReductionDb (-10.0f, 24.0f) == 0.0f, "ニー下は 0dB");
        CHECK (std::fabs (C::computeReductionDb (20.0f, 24.0f) - 15.0f) < 1e-4f, "20dB超過 → 15dB(4:1)");
        CHECK (C::computeReductionDb (100.0f, 6.0f) == 6.0f, "Range で頭打ち");
    }

    std::printf (failures == 0 ? "\nALL PASSED\n" : "\n%d FAILED\n", failures);
    return failures == 0 ? 0 : 1;
}
