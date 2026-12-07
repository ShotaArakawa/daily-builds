// JUCE 不要の DSP ユニットテスト。 cmake -DHAZE_BUILD_PLUGIN=OFF でも動く。
#include "../Source/dsp/LofiCore.h"

#include <chrono>
#include <cmath>
#include <cstdio>
#include <set>
#include <string>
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

static float rms (const std::vector<float>& v, int from, int to = -1)
{
    if (to < 0) to = (int) v.size();
    double s = 0; int n = 0;
    for (int i = from; i < to; ++i) { s += (double) v[(size_t) i] * v[(size_t) i]; ++n; }
    return (float) std::sqrt (s / std::max (n, 1));
}

static float db (float x) { return 20.0f * std::log10 (std::max (x, 1.0e-12f)); }

static hazefi::Depths only (const char* which, float d = 1.0f)
{
    hazefi::Depths z { 0, 0, 0, 0, 0 };
    std::string w = which;
    if (w == "bits") z.bits = d;
    if (w == "rate") z.rate = d;
    if (w == "noise") z.noise = d;
    if (w == "tone") z.tone = d;
    if (w == "wobble") z.wobble = d;
    return z;
}

// L=R のバッファを処理して L を返す(ブロック長 512 で分割)
static std::vector<float> run (const hazefi::LofiParams& p, std::vector<float> in, hazefi::LofiCore* out = nullptr)
{
    hazefi::LofiCore core; core.prepare (sr); core.setParams (p);
    auto L = in, R = in;
    for (int i = 0; i < (int) L.size(); i += 512)
        core.process (L.data() + i, R.data() + i, std::min (512, (int) L.size() - i));
    if (out) *out = core;
    return L;
}

int main()
{
    hazefi::LofiCore probe; probe.prepare (sr);
    const int lat = probe.getLatencySamples();
    std::printf ("      latency = %d samples (%.2f ms)\n", lat, lat * 1000.0 / sr);
    CHECK (lat == 192, "レイテンシは 4ms(48kHz で 192 サンプル)で一定");

    const auto in = sine (440.0, 0.5f, 48000);

    // 1) Amount=0 なら入力を遅らせただけ(完全に一致)
    {
        hazefi::LofiParams p; p.amount = 0.0f;
        const auto out = run (p, in);
        float maxErr = 0;
        for (int i = lat; i < (int) in.size(); ++i) maxErr = std::max (maxErr, std::fabs (out[(size_t) i] - in[(size_t) (i - lat)]));
        std::printf ("      amount=0 max error = %g\n", maxErr);
        CHECK (maxErr < 1.0e-6f, "Amount=0 は原音(レイテンシ分だけ遅延)と一致");
    }

    // 2) Mix=0 なら Amount 最大でも原音
    {
        hazefi::LofiParams p; p.amount = 1.0f; p.mix = 0.0f;
        const auto out = run (p, in);
        float maxErr = 0;
        for (int i = lat + 4800; i < (int) in.size(); ++i) maxErr = std::max (maxErr, std::fabs (out[(size_t) i] - in[(size_t) (i - lat)]));
        CHECK (maxErr < 1.0e-6f, "Mix=0 は Amount 最大でも原音のまま");
    }

    // 3) Bits: 4bit まで落ちると値の種類が 17 個以下
    {
        hazefi::LofiParams p; p.amount = 1.0f; p.depths = only ("bits");
        const auto out = run (p, sine (440.0, 0.9f, 48000));
        std::set<float> levels (out.begin() + 4800, out.end());
        std::printf ("      bits=4: distinct levels = %zu\n", levels.size());
        CHECK (levels.size() <= 17, "Bits 最大で 4bit 相当(値の種類 ≤ 17)");
    }

    // 4) Rate: 3kHz まで落ちると、値が変わる回数が 1秒あたり約 3000 回
    {
        hazefi::LofiParams p; p.amount = 1.0f; p.depths = only ("rate");
        const auto out = run (p, sine (440.0, 0.5f, 48000));
        int changes = 0;
        for (size_t i = 24001; i < out.size(); ++i) if (out[i] != out[i - 1]) ++changes;
        std::printf ("      rate=3kHz: changes in 0.5s = %d\n", changes);
        CHECK (changes > 1400 && changes < 1600, "Rate 最大で約 3kHz のサンプル&ホールド");
    }

    // 5) Tone: 10kHz は大きく下がり、200Hz はほぼそのまま
    {
        hazefi::LofiParams p; p.amount = 1.0f; p.depths = only ("tone");
        const float hi = db (rms (run (p, sine (10000.0, 0.1f, 24000)), 12000) / rms (sine (10000.0, 0.1f, 24000), 12000));
        const float lo = db (rms (run (p, sine (200.0, 0.1f, 24000)), 12000) / rms (sine (200.0, 0.1f, 24000), 12000));
        std::printf ("      tone max: 10kHz %.1f dB / 200Hz %.2f dB\n", hi, lo);
        CHECK (hi < -30.0f, "Tone 最大で 10kHz は -30dB 以下");
        CHECK (std::fabs (lo) < 1.0f, "Tone 最大でも 200Hz は ±1dB 以内");
    }

    // 6) Noise: 無音入力にノイズが乗る(タイプごとに妥当な量)、Amount=0 なら完全無音
    {
        const std::vector<float> silence (96000, 0.0f);
        const char* names[] = { "Vinyl", "Tape", "Hum" };
        for (int t = 0; t < 3; ++t)
        {
            hazefi::LofiParams p; p.amount = 1.0f; p.depths = only ("noise"); p.noiseType = (hazefi::NoiseType) t;
            const auto out = run (p, silence);
            const float level = db (rms (out, 4800));
            float peak = 0; for (float x : out) peak = std::max (peak, std::fabs (x));
            std::printf ("      noise %s: rms %.1f dBFS, peak %.1f dBFS\n", names[t], level, db (peak));
            CHECK (level > -50.0f && level < -24.0f, "ノイズ量は -50〜-24 dBFS");
            CHECK (peak < 0.5f, "ノイズのピークは -6dBFS 未満");
        }
        hazefi::LofiParams p; p.amount = 0.0f;
        const auto out = run (p, silence);
        CHECK (rms (out, 0) == 0.0f, "Amount=0 ならノイズも完全に無音");
    }

    // 7) Wobble: ピッチが揺れる(ゼロクロス間隔のばらつきが増える)
    {
        auto periodSpread = [] (const std::vector<float>& v)
        {
            std::vector<double> crossings;
            for (size_t i = 4800; i < v.size(); ++i)
                if (v[i - 1] < 0.0f && v[i] >= 0.0f)
                    crossings.push_back ((double) (i - 1) + v[i - 1] / (v[i - 1] - v[i]));
            double mn = 1e9, mx = 0;
            for (size_t i = 1; i < crossings.size(); ++i) { const double d = crossings[i] - crossings[i - 1]; mn = std::min (mn, d); mx = std::max (mx, d); }
            return mx - mn;
        };
        hazefi::LofiParams off; off.amount = 0.0f;
        hazefi::LofiParams on; on.amount = 1.0f; on.depths = only ("wobble");
        const auto a = run (off, sine (440.0, 0.5f, 96000)), b = run (on, sine (440.0, 0.5f, 96000));
        std::printf ("      period spread: off %.3f / on %.3f samples\n", periodSpread (a), periodSpread (b));
        CHECK (periodSpread (a) < 0.01, "Wobble なしなら周期は一定");
        CHECK (periodSpread (b) > 0.5, "Wobble ありで周期が揺れる(ピッチ揺れ)");
    }

    // 8) 無料版の既定の深さで、Amount を上げるほど原音から離れる(単調)
    {
        float prev = -1.0f; bool mono = true;
        for (float a : { 0.0f, 0.25f, 0.5f, 0.75f, 1.0f })
        {
            hazefi::LofiParams p; p.amount = a; p.noiseType = hazefi::NoiseType::Tape;
            p.depths = hazefi::defaultDepths(); p.depths.wobble = 0.0f; // 揺れは位相がずれるので除外
            const auto out = run (p, in);
            double e = 0; for (size_t i = 9600; i < out.size(); ++i) { const double d = out[i] - in[i - (size_t) lat]; e += d * d; }
            const float diff = (float) std::sqrt (e / (out.size() - 9600));
            std::printf ("      amount %.2f: diff rms %.4f\n", a, diff);
            if (diff < prev) mono = false;
            prev = diff;
        }
        CHECK (mono, "Amount を上げるほど変化量が増える");
    }

    // 9) 全部最大+大音量でも NaN・発散なし
    {
        hazefi::LofiParams p; p.amount = 1.0f; p.depths = { 1, 1, 1, 1, 1 }; p.outputDb = 12.0f;
        auto loud = sine (60.0, 1.0f, 96000);
        for (size_t i = 0; i < loud.size(); i += 7) loud[i] = (i % 14 == 0) ? 4.0f : -4.0f; // クリップ超えのスパイク
        const auto out = run (p, loud);
        bool finite = true; float peak = 0;
        for (float x : out) { finite = finite && std::isfinite (x); peak = std::max (peak, std::fabs (x)); }
        std::printf ("      stress peak = %.2f\n", peak);
        CHECK (finite, "NaN/Inf が出ない");
        CHECK (peak < 6.0f, "出力が発散しない(+12dB 出力でもピーク < 6)");
    }

    // 10) Amount を急に動かしてもプチッとならない(サンプル間の跳びが小さい)
    {
        hazefi::LofiCore core; core.prepare (sr);
        hazefi::LofiParams p; p.amount = 0.0f; p.depths = only ("tone"); core.setParams (p);
        auto L = sine (220.0, 0.5f, 48000), R = L;
        core.process (L.data(), R.data(), 24000);
        p.amount = 1.0f; core.setParams (p);
        core.process (L.data() + 24000, R.data() + 24000, 24000);
        float maxJump = 0;
        for (size_t i = 23900; i < 25000; ++i) maxJump = std::max (maxJump, std::fabs (L[i] - L[i - 1]));
        const float natural = (float) (0.5 * 2.0 * pi * 220.0 / sr);
        std::printf ("      max jump %.4f (sine slope %.4f)\n", maxJump, natural);
        CHECK (maxJump < natural * 1.5f, "Amount 変更時に段差ノイズが出ない");
    }

    // 11) モノラルでも動く
    {
        hazefi::LofiCore core; core.prepare (sr);
        hazefi::LofiParams p; p.amount = 0.8f; core.setParams (p);
        auto m = sine (440.0, 0.5f, 4800);
        core.process (m.data(), nullptr, (int) m.size());
        bool finite = true; for (float x : m) finite = finite && std::isfinite (x);
        CHECK (finite && rms (m, 2400) > 0.05f, "モノラル(右 ch なし)でも処理できる");
    }

    // 12) 負荷: ステレオ 10 秒分の処理時間
    {
        hazefi::LofiCore core; core.prepare (sr);
        hazefi::LofiParams p; p.amount = 1.0f; p.depths = { 1, 1, 1, 1, 1 }; core.setParams (p);
        auto L = sine (440.0, 0.5f, 480000), R = L;
        const auto t0 = std::chrono::steady_clock::now();
        for (int i = 0; i < (int) L.size(); i += 256) core.process (L.data() + i, R.data() + i, 256);
        const double sec = std::chrono::duration<double> (std::chrono::steady_clock::now() - t0).count();
        std::printf ("      10s stereo processed in %.3f s (CPU %.2f%%)\n", sec, sec / 10.0 * 100.0);
        CHECK (sec < 1.0, "全セクション最大でも CPU 10% 未満(1コア)");
    }

    std::printf ("\n%s (%d failure%s)\n", failures ? "FAILED" : "ALL PASSED", failures, failures == 1 ? "" : "s");
    return failures ? 1 : 0;
}
