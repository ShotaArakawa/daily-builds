// HaloVox DSP テスト(JUCE 不要)
#include "../Source/dsp/ReverbCore.h"
#include <chrono>
#include <cstdio>
#include <functional>
#include <memory>
#include <random>
#include <string>
#include <vector>

using namespace halovox;

static int failures = 0, passes = 0;
static void check (bool ok, const std::string& name, const std::string& detail = "")
{
    std::printf ("%s  %s%s%s\n", ok ? "[ OK ]" : "[FAIL]", name.c_str(), detail.empty() ? "" : "  — ", detail.c_str());
    (ok ? passes : failures)++;
}
static std::string fmt (const char* f, double a, double b = 0, double c = 0, double d = 0)
{
    char s[256]; std::snprintf (s, sizeof s, f, a, b, c, d); return s;
}

struct Stereo { std::vector<float> l, r; };

static Stereo run (ReverbCore& core, int n, const std::function<float(int)>& gen, int block = 256)
{
    Stereo s; s.l.resize ((size_t) n); s.r.resize ((size_t) n);
    for (int i = 0; i < n; ++i) s.l[(size_t) i] = s.r[(size_t) i] = gen (i);
    for (int i = 0; i < n; i += block)
        core.process (s.l.data() + i, s.r.data() + i, std::min (block, n - i));
    return s;
}
static double energy (const std::vector<float>& x, size_t a, size_t b)
{
    double e = 0; for (size_t i = a; i < std::min (b, x.size()); ++i) e += (double) x[i] * x[i]; return e;
}
static double db (double v) { return 10.0 * std::log10 (std::max (v, 1e-30)); } // エネルギー → dB

static ReverbCore make (double fs, float amount, int mode = Auto, float duck = 0.0f, float pre = -1.0f, float width = -1.0f)
{
    ReverbCore c; ReverbParams p; p.amount = amount; p.mode = mode; p.duck = duck; p.preDelayMs = pre; p.width = width;
    c.setParams (p); c.prepare (fs); return c;
}

// インパルス応答から残響だけ(0サンプル目の原音を除く)
static Stereo impulse (ReverbCore& c, double fs, double seconds)
{
    auto s = run (c, (int) (seconds * fs), [] (int i) { return i == 0 ? 1.0f : 0.0f; });
    s.l[0] = s.r[0] = 0.0f;
    return s;
}

// Schroeder 積分で T20(-5〜-25dB)から RT60 を求める
static double measureRt60 (const Stereo& s, double fs)
{
    const size_t n = s.l.size();
    std::vector<double> edc (n + 1, 0.0);
    for (size_t i = n; i-- > 0;) edc[i] = edc[i + 1] + (double) s.l[i] * s.l[i] + (double) s.r[i] * s.r[i];
    const double total = edc[0];
    size_t a = 0, b = 0;
    for (size_t i = 0; i < n; ++i) { if (! a && db (edc[i] / total) < -5)  a = i; if (db (edc[i] / total) < -25) { b = i; break; } }
    if (! a || ! b) return -1;
    return (double) (b - a) / fs * 3.0;
}
static size_t firstArrival (const Stereo& s, float thr = 1e-4f)
{
    for (size_t i = 1; i < s.l.size(); ++i) if (std::abs (s.l[i]) > thr || std::abs (s.r[i]) > thr) return i;
    return 0;
}
static double correlation (const std::vector<float>& a, const std::vector<float>& b, size_t from)
{
    double ab = 0, aa = 0, bb = 0;
    for (size_t i = from; i < a.size(); ++i) { ab += (double) a[i] * b[i]; aa += (double) a[i] * a[i]; bb += (double) b[i] * b[i]; }
    return ab / std::sqrt (aa * bb + 1e-30);
}
// 声の帯域っぽいノイズ(再現性のため固定シード)
static std::function<float(int)> noise (float amp, unsigned seed = 1)
{
    auto rng = std::make_shared<std::mt19937> (seed);
    auto lp = std::make_shared<float> (0.0f);
    return [=] (int) { std::uniform_real_distribution<float> u (-1, 1); *lp += 0.3f * (u (*rng) - *lp); return amp * *lp * 2.0f; };
}

int main()
{
    const auto t0 = std::chrono::steady_clock::now();

    // 1. SPACE=0 で原音と完全一致(レイテンシ 0)
    {
        auto c = make (48000, 0.0f, Auto, -1.0f);
        auto in = noise (0.3f);
        std::vector<float> ref; auto in2 = noise (0.3f);
        for (int i = 0; i < 48000; ++i) ref.push_back (in2 (i));
        auto s = run (c, 48000, in);
        double maxDiff = 0; for (size_t i = 0; i < ref.size(); ++i) maxDiff = std::max (maxDiff, (double) std::abs (s.l[i] - ref[i]) + std::abs (s.r[i] - ref[i]));
        check (maxDiff == 0.0, "SPACE=0 で原音と完全一致", fmt ("最大差 %.3g", maxDiff));
    }

    // 2. RT60 が設計値どおり(SPACE 25/50/75/100%)、SPACE に対して単調に長くなる
    {
        double prev = 0; bool mono = true;
        for (float a : { 0.25f, 0.5f, 0.75f, 1.0f })
        {
            auto c = make (48000, a);
            const double target = macroFor (a).rt60;
            auto s = impulse (c, 48000, target * 2.5 + 0.5);
            const double rt = measureRt60 (s, 48000);
            const double ratio = rt / target;
            check (ratio > 0.6 && ratio < 1.15, fmt ("RT60 SPACE %.0f%%", a * 100), fmt ("測定 %.2fs / 設計 %.2fs(比 %.2f。高域減衰ぶん短め)", rt, target, ratio));
            if (rt <= prev) mono = false;
            prev = rt;
        }
        check (mono, "SPACE を上げるほど残響が長い");
    }

    // 3. サンプルレートが変わっても残響時間・プリディレイが同じ
    {
        double rts[3]; double pre[3]; int k = 0;
        for (double fs : { 44100.0, 48000.0, 96000.0 })
        {
            auto c = make (fs, 0.6f);
            auto s = impulse (c, fs, 3.5);
            rts[k] = measureRt60 (s, fs);
            pre[k] = (double) firstArrival (s) / fs * 1000.0;
            ++k;
        }
        const double spread = (std::max ({ rts[0], rts[1], rts[2] }) - std::min ({ rts[0], rts[1], rts[2] })) / rts[1];
        check (spread < 0.08, "44.1k / 48k / 96k で RT60 がそろう", fmt ("%.2f / %.2f / %.2f s", rts[0], rts[1], rts[2]));
        const double ps = std::max ({ pre[0], pre[1], pre[2] }) - std::min ({ pre[0], pre[1], pre[2] });
        check (ps < 0.5, "44.1k / 48k / 96k で最初の反射の時刻がそろう", fmt ("%.2f / %.2f / %.2f ms", pre[0], pre[1], pre[2]));
    }

    // 4. プリディレイ: 自動(SPACE に連動)と Pro の手動値
    {
        auto c1 = make (48000, 0.2f); auto c2 = make (48000, 0.9f);
        const double p1 = (double) firstArrival (impulse (c1, 48000, 0.3)) / 48.0;
        const double p2 = (double) firstArrival (impulse (c2, 48000, 0.3)) / 48.0;
        check (p2 > p1 + 20.0, "自動プリディレイ: SPACE が大きいほど残響が遅れて始まる", fmt ("20%% → %.1fms / 90%% → %.1fms", p1, p2));
        auto c3 = make (48000, 0.5f, Auto, 0.0f, 120.0f);
        const double p3 = (double) firstArrival (impulse (c3, 48000, 0.4)) / 48.0;
        check (p3 >= 119.5 && p3 < 121.0, "手動プリディレイ 120ms", fmt ("最初の反射 %.2fms", p3));
    }

    // 5. 残響のローカット: 低い音ほど残響が少ない(濁り防止)
    {
        auto wetEnergy = [] (double f)
        {
            auto c = make (48000, 0.7f);
            const int n = 48000 * 2;
            auto s = run (c, n, [f] (int i) { return 0.3f * (float) std::sin (2.0 * 3.14159265358979 * f * i / 48000.0); });
            // 原音を引いて残響だけ
            for (int i = 0; i < n; ++i) { const float d = 0.3f * (float) std::sin (2.0 * 3.14159265358979 * f * i / 48000.0); s.l[(size_t) i] -= d; s.r[(size_t) i] -= d; }
            return energy (s.l, 48000, (size_t) n) + energy (s.r, 48000, (size_t) n);
        };
        const double e60 = wetEnergy (60), e1k = wetEnergy (1000), e12k = wetEnergy (12000);
        check (db (e60 / e1k) < -15.0, "残響の 60Hz は 1kHz より小さい(ローカット)", fmt ("%.1f dB", db (e60 / e1k)));
        check (db (e12k / e1k) < -6.0, "残響の 12kHz は 1kHz より小さい(刺さり防止)", fmt ("%.1f dB", db (e12k / e1k)));
    }

    // 6. ダッキング: 歌っている間は残響が下がり、歌い終わると戻る
    {
        auto measure = [] (float duck, double& during, double& after, float& minDuck)
        {
            auto c = make (48000, 0.7f, Auto, duck);
            const int n = 48000 * 3, stop = 48000 * 2;
            auto gen = noise (0.3f, 7);
            std::vector<float> dry ((size_t) n);
            for (int i = 0; i < n; ++i) dry[(size_t) i] = i < stop ? gen (i) : 0.0f;
            Stereo s { dry, dry };
            minDuck = 0;
            for (int i = 0; i < n; i += 256)
            {
                c.process (s.l.data() + i, s.r.data() + i, std::min (256, n - i));
                minDuck = std::min (minDuck, c.getDuckDb());
            }
            for (int i = 0; i < n; ++i) { s.l[(size_t) i] -= dry[(size_t) i]; s.r[(size_t) i] -= dry[(size_t) i]; }
            during = energy (s.l, 48000, (size_t) stop) + energy (s.r, 48000, (size_t) stop);
            after  = energy (s.l, (size_t) stop + 24000, (size_t) stop + 36000) + energy (s.r, (size_t) stop + 24000, (size_t) stop + 36000);
        };
        double d0, a0, d1, a1; float m0, m1;
        measure (0.0f, d0, a0, m0);
        measure (1.0f, d1, a1, m1);
        check (db (d1 / d0) < -8.0, "DUCK 100%: 歌っている間の残響が下がる", fmt ("%.1f dB(最大 %.1f dB)", db (d1 / d0), m1));
        check (db (a1 / a0) > -2.0, "DUCK 100%: 歌い終わって 0.5 秒後には残響が戻る", fmt ("%.1f dB", db (a1 / a0)));
        check (m0 == 0.0f, "DUCK 0% ならダッキングしない");
    }

    // 7. 左右の広がり: 残響は左右で相関が低い、WIDTH 0 でモノ
    {
        auto c = make (48000, 0.6f, Auto, 0.0f);
        auto s = impulse (c, 48000, 1.5);
        const double corr = correlation (s.l, s.r, 0);
        check (std::abs (corr) < 0.3, "残響の L/R 相関が低い(広がる)", fmt ("%.3f", corr));
        auto c0 = make (48000, 0.6f, Auto, 0.0f, -1.0f, 0.0f);
        auto s0 = impulse (c0, 48000, 1.5);
        check (correlation (s0.l, s0.r, 0) > 0.999, "WIDTH 0% で残響がモノ", fmt ("%.4f", correlation (s0.l, s0.r, 0)));
    }

    // 8. モード: 全モードで安定、Room は Hall より最初の密度が早い
    {
        const char* names[] = { "Auto", "Room", "Plate", "Hall" };
        for (int m = 0; m < 4; ++m)
        {
            auto c = make (48000, 1.0f, m);
            const double rt = macroFor (1.0f).rt60;
            auto s = impulse (c, 48000, rt * 2.2);
            const size_t n = s.l.size();
            const double head = energy (s.l, 0, n / 10) + energy (s.r, 0, n / 10);
            const double tail = energy (s.l, n - n / 10, n) + energy (s.r, n - n / 10, n);
            bool finite = true; for (float v : s.l) if (! std::isfinite (v)) finite = false;
            check (finite && db (tail / head) < -45.0, std::string ("モード ") + names[m] + "(SPACE 100%)が減衰して止まる",
                   fmt ("末尾/先頭 %.1f dB", db (tail / head)));
        }
    }

    // 9. 長い入力・大音量でも NaN なし、出力が暴れない
    {
        auto c = make (48000, 1.0f, Hall, 0.0f);
        auto s = run (c, 48000 * 10, noise (2.0f, 3));
        bool ok = true; float peak = 0;
        for (size_t i = 0; i < s.l.size(); ++i) { if (! std::isfinite (s.l[i]) || ! std::isfinite (s.r[i])) ok = false; peak = std::max (peak, std::abs (s.l[i])); }
        check (ok && peak < 20.0f, "+6dB のノイズ 10秒で NaN なし・発振なし", fmt ("ピーク %.2f", peak));
    }

    // 10. ブロックサイズが違っても同じ出力・reset で残響が消える
    {
        auto c1 = make (48000, 0.6f); auto c2 = make (48000, 0.6f);
        auto s1 = run (c1, 48000, noise (0.3f, 5), 64);
        auto s2 = run (c2, 48000, noise (0.3f, 5), 512);
        double md = 0; for (size_t i = 0; i < s1.l.size(); ++i) md = std::max (md, (double) std::abs (s1.l[i] - s2.l[i]));
        check (md < 1e-6, "ブロックサイズ 64 / 512 で同じ出力", fmt ("最大差 %.2g", md));
        c1.reset();
        auto s3 = run (c1, 4800, [] (int) { return 0.0f; });
        check (energy (s3.l, 0, s3.l.size()) == 0.0, "reset 後は無音");
    }

    // 11. SPACE を急に動かしても段差(クリック)が出ない
    {
        auto c = make (48000, 0.1f, Auto, -1.0f);
        const int n = 48000;
        std::vector<float> l ((size_t) n), r;
        for (int i = 0; i < n; ++i) l[(size_t) i] = 0.3f * (float) std::sin (2.0 * 3.14159265358979 * 220.0 * i / 48000.0);
        r = l;
        double maxStep = 0;
        for (int i = 0; i < n; i += 256)
        {
            ReverbParams p; p.amount = (i / 256) % 2 ? 1.0f : 0.1f;
            c.setParams (p);
            c.process (l.data() + i, r.data() + i, std::min (256, n - i));
        }
        for (int i = 1; i < n; ++i) maxStep = std::max (maxStep, (double) std::abs (l[(size_t) i] - l[(size_t) i - 1]));
        check (maxStep < 0.12, "SPACE 10%⇄100% を 256 サンプルごとに切替えても段差なし", fmt ("最大の1サンプル差 %.3f(220Hz 0.3 の正弦波は 0.009)", maxStep));
    }

    // 12. 出力音量: SPACE 50% でも原音より大きくなりすぎない(マスキングしない)
    {
        auto c = make (48000, 0.5f);
        const int n = 48000 * 3;
        auto gen = noise (0.3f, 9);
        std::vector<float> dry ((size_t) n); for (int i = 0; i < n; ++i) dry[(size_t) i] = gen (i);
        Stereo s { dry, dry };
        for (int i = 0; i < n; i += 256) c.process (s.l.data() + i, s.r.data() + i, std::min (256, n - i));
        double wet = 0, d = 0;
        for (int i = 48000; i < n; ++i) { const double w = s.l[(size_t) i] - dry[(size_t) i]; wet += w * w; d += (double) dry[(size_t) i] * dry[(size_t) i]; }
        const double rel = db (wet / d);
        check (rel < -10.0 && rel > -28.0, "SPACE 50% の残響は原音より 10〜28dB 小さい(ダッキング込み)", fmt ("%.1f dB", rel));
    }

    // 13. 負荷
    {
        auto c = make (48000, 0.7f, Hall);
        const int n = 48000 * 10;
        std::vector<float> l ((size_t) n, 0.1f), r ((size_t) n, 0.1f);
        const auto a = std::chrono::steady_clock::now();
        for (int i = 0; i < n; i += 256) c.process (l.data() + i, r.data() + i, std::min (256, n - i));
        const double sec = std::chrono::duration<double> (std::chrono::steady_clock::now() - a).count();
        check (sec / 10.0 < 0.05, "CPU 負荷(1コア比)", fmt ("%.2f%%", sec / 10.0 * 100.0));
    }

    const double total = std::chrono::duration<double> (std::chrono::steady_clock::now() - t0).count();
    std::printf ("\n%d passed, %d failed (%.1fs)\n", passes, failures, total);
    return failures == 0 ? 0 : 1;
}
