// Hajiki DSP テスト(JUCE 不要)
#include "../Source/dsp/ShaperCore.h"
#include <chrono>
#include <cstdio>
#include <random>
#include <string>
#include <vector>

using namespace hajiki;

static int failures = 0, passes = 0;
static void check (bool ok, const std::string& name, const std::string& detail = "")
{
    std::printf ("%s  %s%s%s\n", ok ? "[ OK ]" : "[FAIL]", name.c_str(), detail.empty() ? "" : "  — ", detail.c_str());
    (ok ? passes : failures)++;
}
static std::string fmt (const char* f, double a, double b = 0, double c = 0)
{
    char s[256]; std::snprintf (s, sizeof s, f, a, b, c); return s;
}
static const double PI = 3.14159265358979;

static ShaperParams sp (float attack, float sustain = 0.0f)
{
    ShaperParams p; p.attack = attack; p.sustain = sustain; return p;
}

// キック風: 60Hz → 45Hz に下がるサイン + 頭のクリック、減衰 120ms。level は倍率
static std::vector<float> kick (double fs, double level, double seconds = 0.6, double startSec = 0.05)
{
    std::vector<float> x ((size_t) (fs * seconds), 0.0f);
    std::mt19937 rng (7); std::uniform_real_distribution<float> u (-1.0f, 1.0f);
    double ph = 0;
    for (size_t i = (size_t) (startSec * fs); i < x.size(); ++i)
    {
        const double t = (double) i / fs - startSec;
        ph += 2 * PI * (45.0 + 15.0 * std::exp (-t / 0.03)) / fs;
        const double body = std::sin (ph) * std::exp (-t / 0.12);
        const double click = u (rng) * std::exp (-t / 0.003) * 0.5;
        x[i] = (float) (level * (body + click));
    }
    return x;
}

// 1サンプルごとのゲイン[dB]を取り出す(block ごとに処理)
static std::vector<float> gainTrace (ShaperCore& c, std::vector<float> x, int block = 64)
{
    std::vector<float> g;
    g.reserve (x.size());
    for (size_t i = 0; i < x.size(); i += (size_t) block)
    {
        const int n = (int) std::min ((size_t) block, x.size() - i);
        for (int k = 0; k < n; ++k) { c.process (&x[i + (size_t) k], nullptr, 1); g.push_back (c.getGainDb()); }
    }
    return g;
}

static ShaperCore make (double fs, const ShaperParams& p) { ShaperCore c; c.setParams (p); c.prepare (fs); return c; }

static float maxIn (const std::vector<float>& v, double fs, double a, double b)
{
    float m = -1e9f; for (size_t i = (size_t) (a * fs); i < (size_t) (b * fs) && i < v.size(); ++i) m = std::max (m, v[i]); return m;
}
static float minIn (const std::vector<float>& v, double fs, double a, double b)
{
    float m = 1e9f; for (size_t i = (size_t) (a * fs); i < (size_t) (b * fs) && i < v.size(); ++i) m = std::min (m, v[i]); return m;
}

int main()
{
    const auto t0 = std::chrono::steady_clock::now();
    const double fs = 48000.0;

    // 1. ATTACK=0 / SUSTAIN=0 で原音と完全一致
    {
        auto c = make (fs, sp (0, 0));
        auto x = kick (fs, 0.8); auto y = x;
        c.process (y.data(), nullptr, (int) y.size());
        bool same = true; for (size_t i = 0; i < x.size(); ++i) same &= x[i] == y[i];
        check (same, "ATTACK 0 / SUSTAIN 0 で原音とビット一致");
    }

    // 2〜3. アタックを立てる / 丸める
    {
        auto c = make (fs, sp (1.0f));
        auto g = gainTrace (c, kick (fs, 0.5));
        const float peak = maxIn (g, fs, 0.05, 0.07), later = std::fabs (maxIn (g, fs, 0.20, 0.30));
        check (peak >= 8.0f && peak <= maxAttackDb + 0.01f, "ATTACK +100% で鳴り始めが持ち上がる", fmt ("最初の20ms で最大 %+.1f dB", peak));
        check (later < 0.5f, "アタックを過ぎると元の音量に戻る", fmt ("150〜250ms 後 %+.2f dB", later));
    }
    {
        auto c = make (fs, sp (-1.0f));
        auto g = gainTrace (c, kick (fs, 0.5));
        const float dip = minIn (g, fs, 0.05, 0.07);
        check (dip <= -8.0f && dip >= -maxAttackDb - 0.01f, "ATTACK −100% で鳴り始めが丸まる", fmt ("最初の20ms で最小 %+.1f dB", dip));
    }

    // 4. レベル非依存(−30dB と −6dB の入力で同じかかり方)
    {
        auto c1 = make (fs, sp (0.8f, 0.5f)); auto c2 = make (fs, sp (0.8f, 0.5f));
        auto g1 = gainTrace (c1, kick (fs, 0.0316)), g2 = gainTrace (c2, kick (fs, 0.5));
        // 余韻がゲートに入る前まで比べる
        float d = 0; for (size_t i = 0; i < (size_t) (0.35 * fs); ++i) d = std::max (d, std::fabs (g1[i] - g2[i]));
        check (d < 0.05f, "入力レベルが 24dB 違ってもゲインの動きが同じ", fmt ("最大差 %.4f dB", d));
    }
    {
        auto c1 = make (fs, sp (1.0f)); auto c2 = make (fs, sp (1.0f));
        auto g1 = gainTrace (c1, kick (fs, 0.01)), g2 = gainTrace (c2, kick (fs, 1.0));
        float d = 0; for (size_t i = 0; i < g1.size(); ++i) d = std::max (d, std::fabs (g1[i] - g2[i]));
        check (d < 0.05f, "−40dB と 0dB でも同じ", fmt ("最大差 %.4f dB", d));
    }

    // 5. サステイン
    {
        auto c = make (fs, sp (0, 1.0f));
        auto g = gainTrace (c, kick (fs, 0.5));
        const float tail = maxIn (g, fs, 0.25, 0.30);
        check (tail >= 3.0f, "SUSTAIN +100% で余韻が持ち上がる", fmt ("200ms 後 %+.1f dB", tail));
        check (maxIn (g, fs, 0, 0.6) <= maxSustainDb + 0.01f, "サステインの持ち上げは上限まで");
    }
    {
        auto c = make (fs, sp (0, -1.0f));
        auto g = gainTrace (c, kick (fs, 0.5));
        const float tail = minIn (g, fs, 0.25, 0.30);
        check (tail <= -3.0f, "SUSTAIN −100% で余韻が締まる", fmt ("200ms 後 %+.1f dB", tail));
        check (std::fabs (minIn (g, fs, 0.05, 0.053)) < 1.0f, "SUSTAIN だけならアタックは触らない", fmt ("頭3ms %+.2f dB", minIn (g, fs, 0.05, 0.053)));
    }

    // 6. 鳴りっぱなしの音(ベース・パッド)はほぼ触らない
    for (double f : { 40.0, 60.0, 110.0, 1000.0 })
    {
        auto c = make (fs, sp (1.0f, 1.0f));
        std::vector<float> x ((size_t) fs);
        for (size_t i = 0; i < x.size(); ++i) x[i] = (float) (0.5 * std::sin (2 * PI * f * (double) i / fs));
        auto g = gainTrace (c, x);
        const float m = std::max (std::fabs (maxIn (g, fs, 0.5, 1.0)), std::fabs (minIn (g, fs, 0.5, 1.0)));
        check (m < 0.6f, fmt ("一定の %.0f Hz サインはゲインがほぼ動かない", f), fmt ("±%.2f dB", m));
    }

    // 7. 無音・ノイズの床は持ち上げない
    {
        auto c = make (fs, sp (1.0f, 1.0f));
        std::mt19937 rng (3); std::normal_distribution<float> nd (0.0f, 3.0e-5f); // 約 −90dBFS
        std::vector<float> x ((size_t) fs); for (auto& v : x) v = nd (rng);
        auto g = gainTrace (c, x);
        check (std::fabs (maxIn (g, fs, 0, 1)) < 0.01f, "−90dB のノイズは持ち上げない(ゲート)");
        auto c2 = make (fs, sp (1.0f, 1.0f));
        std::vector<float> z ((size_t) fs, 0.0f); c2.process (z.data(), nullptr, (int) z.size());
        bool zero = true; for (float v : z) zero &= v == 0.0f;
        check (zero, "無音は無音のまま");
    }

    // 8. FOCUS: 分けた帯域を足すと原音に戻る / 片側だけにかかる
    {
        ShaperParams p = sp (0, 0); p.focus = Low; p.focusHz = 150;
        auto c = make (fs, p);
        auto x = kick (fs, 0.5); auto y = x;
        c.process (y.data(), nullptr, (int) y.size());
        float d = 0; for (size_t i = 0; i < x.size(); ++i) d = std::max (d, std::fabs (x[i] - y[i]));
        check (d < 1e-6f, "FOCUS LOW でもゲイン0なら原音に戻る", fmt ("最大誤差 %.2e", d));
    }
    {
        // 6kHz の短いバースト。LOW にすると高域は触らず、HIGH にするとしっかりかかる
        std::vector<float> x ((size_t) (fs * 0.3), 0.0f);
        for (size_t i = (size_t) (0.05 * fs); i < x.size(); ++i)
        {
            const double t = (double) i / fs - 0.05;
            x[i] = (float) (0.5 * std::sin (2 * PI * 6000 * t) * std::exp (-t / 0.05));
        }
        auto energy = [&] (int focus)
        {
            ShaperParams p = sp (1.0f); p.focus = focus; p.focusHz = 150;
            auto c = make (fs, p); auto y = x; c.process (y.data(), nullptr, (int) y.size());
            double e = 0; for (size_t i = (size_t) (0.05 * fs); i < (size_t) (0.07 * fs); ++i) e += (double) y[i] * y[i];
            return e;
        };
        double e0 = 0; for (size_t i = (size_t) (0.05 * fs); i < (size_t) (0.07 * fs); ++i) e0 += (double) x[i] * x[i];
        const double low = 10 * std::log10 (energy (Low) / e0), high = 10 * std::log10 (energy (High) / e0);
        check (std::fabs (low) < 0.5 && high > 4.0, "FOCUS LOW は高域を残し、HIGH は高域にかける", fmt ("LOW %+.2f dB / HIGH %+.2f dB", low, high));
    }

    // 9. Before/After・MIX・OUTPUT
    {
        ShaperParams p = sp (1.0f, 1.0f); p.bypass = true; p.outputDb = 6.0f;
        auto c = make (fs, p);
        auto x = kick (fs, 0.5); auto y = x;
        c.process (y.data(), nullptr, (int) y.size());
        bool same = true; for (size_t i = 0; i < x.size(); ++i) same &= x[i] == y[i];
        check (same, "BEFORE(バイパス)は原音とビット一致(OUTPUT も通さない)");
    }
    {
        ShaperParams p = sp (1.0f, 1.0f);
        auto c = make (fs, p);
        std::vector<float> x ((size_t) fs);
        for (size_t i = 0; i < x.size(); ++i) x[i] = (float) (0.3 * std::sin (2 * PI * 440 * (double) i / fs));
        auto y = x;
        const int half = (int) (fs / 2);
        c.process (y.data(), nullptr, half);
        p.bypass = true; c.setParams (p);
        c.process (y.data() + half, nullptr, half);
        float jump = 0; for (int i = half - 50; i < half + 1000; ++i) jump = std::max (jump, std::fabs (y[(size_t) i] - y[(size_t) i - 1]));
        float maxStep = 0; for (int i = 1; i < half; ++i) maxStep = std::max (maxStep, std::fabs (x[(size_t) i] - x[(size_t) i - 1]));
        const bool after = y[(size_t) half + 1000] == x[(size_t) half + 1000];
        check (jump < maxStep * 1.3f && after, "AFTER→BEFORE の切替でプチッといわない(10ms クロスフェード)", fmt ("最大変化 %.4f(原音 %.4f)", jump, maxStep));
    }
    {
        ShaperParams p = sp (1.0f, 1.0f); p.mix = 0.0f;
        auto c = make (fs, p);
        auto x = kick (fs, 0.5); auto y = x; c.process (y.data(), nullptr, (int) y.size());
        float d = 0; for (size_t i = 0; i < x.size(); ++i) d = std::max (d, std::fabs (x[i] - y[i]));
        check (d < 1e-6f, "MIX 0% は原音", fmt ("最大誤差 %.2e", d));
    }
    {
        ShaperParams p = sp (0, 0); p.outputDb = 6.0f;
        auto c = make (fs, p);
        std::vector<float> x ((size_t) fs, 0.25f); c.process (x.data(), nullptr, (int) x.size());
        check (std::fabs (x.back() / 0.25f - 1.9953f) < 1e-3f, "OUTPUT +6dB で約2倍", fmt ("%.4f 倍", x.back() / 0.25f));
    }

    // 10. サンプルレート・ブロックサイズ・モノ/ステレオに依存しない
    {
        auto peakAt = [] (double rate)
        {
            auto c = make (rate, sp (1.0f)); auto g = gainTrace (c, kick (rate, 0.5));
            return maxIn (g, rate, 0.05, 0.07);
        };
        const float a = peakAt (44100), b = peakAt (96000);
        check (std::fabs (a - b) < 0.8f, "44.1kHz と 96kHz でかかり方がほぼ同じ", fmt ("%+.2f / %+.2f dB", a, b));
    }
    {
        auto c1 = make (fs, sp (0.7f, -0.5f)); auto c2 = make (fs, sp (0.7f, -0.5f));
        auto x = kick (fs, 0.5); auto y1 = x, y2 = x;
        for (size_t i = 0; i < y1.size(); ++i) c1.process (&y1[i], nullptr, 1);
        for (size_t i = 0; i < y2.size(); i += 512) c2.process (&y2[i], nullptr, (int) std::min ((size_t) 512, y2.size() - i));
        bool same = true; for (size_t i = 0; i < x.size(); ++i) same &= y1[i] == y2[i];
        check (same, "ブロックサイズ 1 と 512 で結果が一致");
    }
    {
        auto c1 = make (fs, sp (0.7f, 0.5f)); auto c2 = make (fs, sp (0.7f, 0.5f));
        auto x = kick (fs, 0.5); auto m = x, l = x, r = x;
        c1.process (m.data(), nullptr, (int) m.size());
        c2.process (l.data(), r.data(), (int) l.size());
        bool same = true; for (size_t i = 0; i < x.size(); ++i) same &= m[i] == l[i] && l[i] == r[i];
        check (same, "モノラルとステレオ(左右同じ)で結果が一致");
    }
    {
        // 左だけ鳴っても左右に同じゲイン(定位が崩れない)
        auto c = make (fs, sp (1.0f));
        auto l = kick (fs, 0.5); std::vector<float> r (l.size());
        for (size_t i = 0; i < r.size(); ++i) r[i] = 0.5f * l[i];
        auto l0 = l, r0 = r;
        c.process (l.data(), r.data(), (int) l.size());
        float d = 0; for (size_t i = 0; i < l.size(); ++i) if (std::fabs (l0[i]) > 1e-3f) d = std::max (d, std::fabs (l[i] / l0[i] - r[i] / r0[i]));
        check (d < 1e-4f, "左右のゲインが常に同じ(ステレオリンク)", fmt ("最大差 %.2e", d));
    }

    // 11. PUNCH 1ノブ・SPEED
    {
        float a, s; punchToShape (1.0f, a, s);
        float a2, s2; punchToShape (-0.5f, a2, s2);
        check (a == 1.0f && std::fabs (s + 0.4f) < 1e-6f && a2 == -0.5f && std::fabs (s2 - 0.2f) < 1e-6f,
               "PUNCH: 立てるほど余韻を少し締め、丸めるほど少し伸ばす");
    }
    {
        auto widthAt = [&] (float speed)
        {
            ShaperParams p = sp (1.0f); p.speed = speed;
            auto c = make (fs, p); auto g = gainTrace (c, kick (fs, 0.5));
            int n = 0; for (float v : g) n += v > 3.0f; return (double) n / fs * 1000.0;
        };
        const double fast = widthAt (0.0f), mid = widthAt (0.5f), slow = widthAt (1.0f);
        check (fast < mid && mid < slow, "SPEED を遅くするほどアタックの持ち上げが長く続く", fmt ("+3dB 以上の長さ %.1f / %.1f / %.1f ms", fast, mid, slow));
    }

    // 12. 連打(16分のスネア)でも毎回かかる
    {
        auto c = make (fs, sp (1.0f));
        std::vector<float> x ((size_t) fs, 0.0f);
        const double step = 60.0 / 140.0 / 4.0;
        for (int k = 0; k < 7; ++k) { auto h = kick (fs, 0.5, step, 0.0); for (size_t i = 0; i < h.size(); ++i) x[(size_t) (k * step * fs) + i] += h[i]; }
        auto g = gainTrace (c, x);
        float worst = 1e9f;
        for (int k = 1; k < 7; ++k) worst = std::min (worst, maxIn (g, fs, k * step, k * step + 0.02));
        check (worst > 4.0f, "140BPM の16分連打でも毎回アタックが立つ", fmt ("一番弱い打点 %+.1f dB", worst));
    }

    // 13. 安定性(ランダムなパラメータ・極端な入力)
    {
        std::mt19937 rng (11); std::uniform_real_distribution<float> u (-1.0f, 1.0f);
        bool finite = true; float worstGain = 0;
        for (int trial = 0; trial < 40; ++trial)
        {
            ShaperParams p; p.attack = u (rng); p.sustain = u (rng); p.speed = 0.5f + 0.5f * u (rng);
            p.focus = trial % 3; p.focusHz = 100 + 200 * (0.5f + 0.5f * u (rng)); p.mix = 0.5f + 0.5f * u (rng);
            auto c = make (trial % 2 ? 44100.0 : 192000.0, p);
            std::vector<float> l (8192), r (8192);
            for (size_t i = 0; i < l.size(); ++i)
            {
                const int kind = trial % 4;
                l[i] = kind == 0 ? u (rng) * 4.0f : kind == 1 ? (i % 1000 == 0 ? 1.0f : 0.0f) : kind == 2 ? (i < 4096 ? 1.0f : 0.0f) : 1e-30f;
                r[i] = -l[i];
            }
            for (int i = 0; i < 8192; i += 128)
            {
                c.process (&l[(size_t) i], &r[(size_t) i], 128);
                worstGain = std::max (worstGain, std::fabs (c.getGainDb()));
            }
            for (size_t i = 0; i < l.size(); ++i) finite &= std::isfinite (l[i]) && std::isfinite (r[i]);
        }
        check (finite, "ランダムなパラメータ・インパルス・DC・極小値でも NaN/Inf が出ない");
        check (worstGain <= maxAttackDb + maxSustainDb + 0.01f, "ゲインは上限内", fmt ("最大 %.1f dB", worstGain));
    }

    // 14. 処理の重さ
    {
        ShaperParams p = sp (0.8f, 0.4f); p.focus = Low;
        auto c = make (fs, p);
        std::vector<float> l ((size_t) fs * 10), r ((size_t) fs * 10);
        std::mt19937 rng (5); std::normal_distribution<float> nd (0.0f, 0.2f);
        for (size_t i = 0; i < l.size(); ++i) { l[i] = nd (rng); r[i] = nd (rng); }
        const auto a = std::chrono::steady_clock::now();
        for (size_t i = 0; i < l.size(); i += 512) c.process (&l[i], &r[i], 512);
        const double sec = std::chrono::duration<double> (std::chrono::steady_clock::now() - a).count();
        check (sec < 1.0, "ステレオ10秒の処理が実時間の1/10未満", fmt ("%.1f ms(実時間の %.0f 倍速)", sec * 1000.0, 10.0 / sec));
    }

    const double total = std::chrono::duration<double> (std::chrono::steady_clock::now() - t0).count();
    std::printf ("\n%d passed, %d failed (%.2fs)\n", passes, failures, total);
    return failures == 0 ? 0 : 1;
}
