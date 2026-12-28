// Zuun DSP テスト(JUCE 不要)
#include "../Source/dsp/LowCore.h"
#include <chrono>
#include <cstdio>
#include <random>
#include <string>
#include <vector>

using namespace zuun;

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

static LowParams lp (float amount, float character = 0.6f, float freq = 100.0f, float mono = 100.0f)
{
    LowParams p; p.amount = amount; p.character = character; p.freqHz = freq; p.monoHz = mono; return p;
}
static LowCore make (double fs, const LowParams& p) { LowCore c; c.setParams (p); c.prepare (fs); return c; }

static std::vector<float> sine (double fs, double hz, double amp, double seconds)
{
    std::vector<float> x ((size_t) (fs * seconds));
    for (size_t i = 0; i < x.size(); ++i) x[i] = (float) (amp * std::sin (2 * PI * hz * (double) i / fs));
    return x;
}

struct Stereo { std::vector<float> l, r; };
static Stereo run (LowCore& c, std::vector<float> l, std::vector<float> r, int block = 256)
{
    for (size_t i = 0; i < l.size(); i += (size_t) block)
    {
        const int n = (int) std::min ((size_t) block, l.size() - i);
        c.process (&l[i], &r[i], n);
    }
    return { l, r };
}
static std::vector<float> runMono (LowCore& c, const std::vector<float>& x, int block = 256)
{
    return run (c, x, x, block).l;
}

// 区間 [a, b) 秒の hz 成分の振幅(Goertzel 相当の DFT 1点)
static double mag (const std::vector<float>& x, double fs, double hz, double a = 0.5, double b = 1.5)
{
    double re = 0, im = 0; size_t n = 0;
    for (size_t i = (size_t) (a * fs); i < (size_t) (b * fs) && i < x.size(); ++i, ++n)
    {
        const double w = 2 * PI * hz * (double) i / fs;
        re += x[i] * std::cos (w); im += x[i] * std::sin (w);
    }
    return n ? 2.0 * std::sqrt (re * re + im * im) / (double) n : 0.0;
}
static double db (double v) { return 20.0 * std::log10 (v + 1e-15); }
static float peakOf (const std::vector<float>& v, size_t from = 0)
{
    float m = 0; for (size_t i = from; i < v.size(); ++i) m = std::max (m, std::abs (v[i])); return m;
}
// スマホ相当(220Hz より上)のエネルギー
static double phoneBand (const std::vector<float>& x, double fs)
{
    LR4 hp; hp.set (fs, 220.0);
    double e = 0; size_t n = 0;
    for (size_t i = 0; i < x.size(); ++i)
    {
        const double y = hp.hp (x[i]);
        if (i > (size_t) (0.5 * fs)) { e += y * y; ++n; }
    }
    return std::sqrt (e / (double) std::max<size_t> (1, n));
}

int main()
{
    const auto t0 = std::chrono::steady_clock::now();
    const double fs = 48000.0;
    const int lat = make (fs, lp (0)).getLatency();

    // 1. レイテンシ
    check (lat == 71, "48kHz でレイテンシ 71 サンプル(先読み 1.5ms)", fmt ("%.0f", lat));

    // 2. ZUUN 0 で原音(遅延のみ)とビット一致(モノ素材・ステレオ素材)
    {
        auto c = make (fs, lp (0));
        std::mt19937 rng (3); std::uniform_real_distribution<float> u (-0.8f, 0.8f);
        std::vector<float> x (48000); for (auto& v : x) v = u (rng) * 0.9f;
        auto y = runMono (c, x);
        bool same = true; for (size_t i = (size_t) lat; i < x.size(); ++i) same &= y[i] == x[i - (size_t) lat];
        check (same, "ZUUN 0 / モノ素材で原音(遅延 71)とビット一致");

        auto c2 = make (fs, lp (0, 0.6f, 100.0f, 0.0f));
        std::vector<float> r (48000); for (auto& v : r) v = u (rng) * 0.9f;
        auto o = run (c2, x, r);
        bool same2 = true;
        for (size_t i = (size_t) lat; i < x.size(); ++i) same2 &= o.l[i] == x[i - (size_t) lat] && o.r[i] == r[i - (size_t) lat];
        check (same2, "ZUUN 0 / MONO OFF でステレオ素材もビット一致");
    }

    // 3. BEFORE は ZUUN 100% でも原音(遅延補正済み)
    {
        auto p = lp (1.0f); p.bypass = true;
        auto c = make (fs, p);
        auto x = sine (fs, 55, 0.5, 1.0);
        auto y = runMono (c, x);
        bool same = true; for (size_t i = (size_t) lat; i < x.size(); ++i) same &= y[i] == x[i - (size_t) lat];
        check (same, "BEFORE は ZUUN 100% でも遅延をそろえた原音とビット一致");
    }

    // 4. 倍音: 50Hz のサインに 100 / 150Hz が足され、スマホ帯域が大きく増える
    {
        auto x = sine (fs, 50, 0.3, 1.6);
        auto c0 = make (fs, lp (0)); auto y0 = runMono (c0, x);
        auto c1 = make (fs, lp (1.0f, 1.0f)); auto y1 = runMono (c1, x);
        const double f0 = mag (y1, fs, 50), h2 = mag (y1, fs, 100), h3 = mag (y1, fs, 150);
        check (db (h2 / f0) > -20 && db (h2 / f0) < -3, "倍音のみ 100%: 2倍音(100Hz)が基音の −20〜−3dB", fmt ("%.1f dB", db (h2 / f0)));
        check (db (h3 / f0) > -20 && db (h3 / f0) < -3, "倍音のみ 100%: 3倍音(150Hz)が基音の −20〜−3dB", fmt ("%.1f dB", db (h3 / f0)));
        const double gain = db (phoneBand (y1, fs) / phoneBand (y0, fs));
        check (gain > 20, "50Hz のベース: スマホ帯域(220Hz〜)が +20dB 以上", fmt ("%+.1f dB", gain));
        check (std::abs (db (mag (y1, fs, 50) / mag (y0, fs, 50))) < 1.0, "基音(50Hz)はほぼそのまま(±1dB)", fmt ("%+.2f dB", db (mag (y1, fs, 50) / mag (y0, fs, 50))));
    }

    // 5. レベル非依存: −30dB と −6dB で倍音の比が同じ
    {
        double r[2]; int k = 0;
        for (double amp : { 0.0316, 0.5 })
        {
            auto c = make (fs, lp (1.0f, 1.0f));
            auto y = runMono (c, sine (fs, 60, amp, 1.6));
            r[k++] = db (mag (y, fs, 120) / mag (y, fs, 60));
        }
        check (std::abs (r[0] - r[1]) < 0.5, "−30dB と −6dB の入力で 2倍音の比が同じ(差 0.5dB 未満)", fmt ("%.2f / %.2f dB", r[0], r[1]));
    }

    // 6. サブ: 80Hz のサインに 40Hz が足される
    {
        auto x = sine (fs, 80, 0.3, 1.6);
        auto c0 = make (fs, lp (0)); auto y0 = runMono (c0, x);
        auto c = make (fs, lp (1.0f, 0.0f)); auto y = runMono (c, x);
        const double s = db (mag (y, fs, 40) / mag (y, fs, 80));
        const double s0 = db (mag (y0, fs, 40) / mag (y0, fs, 80));
        check (s > -12 && s < 3, "サブのみ 100%: 1オクターブ下(40Hz)が基音の −12〜+3dB", fmt ("%.1f dB(かける前 %.0f dB)", s, s0));
        check (db (mag (y, fs, 120) / mag (y, fs, 80)) < -15, "サブの副産物(120Hz)は基音の −15dB 未満", fmt ("%.1f dB", db (mag (y, fs, 120) / mag (y, fs, 80))));
    }

    // 7. 無料版の標準(CHARACTER 60%)は倍音とサブの両方が出る
    {
        auto c = make (fs, lp (1.0f)); auto y = runMono (c, sine (fs, 70, 0.3, 1.6));
        const double h = db (mag (y, fs, 140) / mag (y, fs, 70)), s = db (mag (y, fs, 35) / mag (y, fs, 70));
        check (h > -25 && s > -25, "標準(CHARACTER 60%)で 2倍音とサブの両方が −25dB より大きい", fmt ("倍音 %.1f / サブ %.1f dB", h, s));
    }

    // 8. 高域は触らない
    {
        auto x = sine (fs, 1000, 0.3, 1.6);
        auto c = make (fs, lp (1.0f)); auto y = runMono (c, x);
        check (std::abs (db (mag (y, fs, 1000) / 0.3)) < 0.05, "1kHz のサインは ZUUN 100% でも ±0.05dB", fmt ("%+.3f dB", db (mag (y, fs, 1000) / 0.3)));
        double e = 0; for (size_t i = 24000; i < 72000; ++i) { const double d = y[i] - x[i - (size_t) lat]; e += d * d; }
        check (std::sqrt (e / 48000) < 0.001, "1kHz に足される成分はごくわずか(残差 RMS < 0.001)", fmt ("%.6f", std::sqrt (e / 48000)));
    }

    // 9. リミッター: 割れない
    {
        auto c = make (fs, lp (1.0f, 0.5f));
        auto y = runMono (c, sine (fs, 50, 0.99, 1.5));
        const float ceil = dbToGain (-0.3f);
        check (peakOf (y) <= ceil + 1e-6f, "0.99 の 50Hz に ZUUN 100%: ピークが天井 −0.3dBFS 以下", fmt ("%.4f / %.4f", peakOf (y), ceil));

        std::mt19937 rng (11); std::normal_distribution<float> nd (0.0f, 1.0f);
        auto p = lp (1.0f); p.outputDb = 12.0f;
        auto c2 = make (fs, p);
        std::vector<float> l (48000), r (48000);
        for (size_t i = 0; i < l.size(); ++i) { l[i] = nd (rng) * 0.8f; r[i] = nd (rng) * 0.8f; }
        auto o = run (c2, l, r, 77);
        check (std::max (peakOf (o.l), peakOf (o.r)) <= ceil + 1e-6f, "大きなノイズ + OUTPUT +12dB でもピークが天井以下", fmt ("%.4f", std::max (peakOf (o.l), peakOf (o.r))));

        // 先読みのおかげで、リミッターは急に段差を作らない(隣のサンプルとの差が小さい)
        auto c3 = make (fs, lp (1.0f, 0.5f));
        auto x3 = sine (fs, 50, 0.2, 1.0); for (size_t i = 24000; i < x3.size(); ++i) x3[i] *= 5.0f;
        auto y3 = runMono (c3, x3);
        float jump = 0; for (size_t i = 24000; i < 26000; ++i) jump = std::max (jump, std::abs (y3[i] - y3[i - 1]));
        check (jump < 0.05f, "急に 14dB 大きくなっても出力に段差なし", fmt ("最大差 %.4f", jump));

        // 小さい音にはリミッターがかからない
        auto c4 = make (fs, lp (1.0f));
        runMono (c4, sine (fs, 50, 0.1, 0.5));
        check (c4.getLimiterGain() == 1.0f, "−20dB の素材ではリミッターのゲイン 1.0(かからない)");
    }

    // 10. 低域のモノ化
    {
        auto lo = sine (fs, 50, 0.3, 1.6), hi = sine (fs, 2000, 0.3, 1.6);
        auto neg = [] (std::vector<float> v) { for (auto& s : v) s = -s; return v; };
        auto side = [] (const Stereo& o) { std::vector<float> s (o.l.size()); for (size_t i = 0; i < s.size(); ++i) s[i] = 0.5f * (o.l[i] - o.r[i]); return s; };

        auto c = make (fs, lp (0, 0.6f, 100, 150));
        auto o = run (c, lo, neg (lo));
        check (db (mag (side (o), fs, 50) / 0.3) < -20, "MONO 150Hz: 逆相の 50Hz(サイド)が −20dB 以上消える", fmt ("%.1f dB", db (mag (side (o), fs, 50) / 0.3)));
        auto c2 = make (fs, lp (0, 0.6f, 100, 150));
        auto o2 = run (c2, hi, neg (hi));
        check (std::abs (db (mag (side (o2), fs, 2000) / 0.3)) < 0.1, "MONO 150Hz: 2kHz のステレオ感は残る(±0.1dB)", fmt ("%+.3f dB", db (mag (side (o2), fs, 2000) / 0.3)));
        auto c3 = make (fs, lp (0, 0.6f, 100, 0));
        auto o3 = run (c3, lo, neg (lo));
        check (std::abs (db (mag (side (o3), fs, 50) / 0.3)) < 0.01, "MONO OFF: 低域のサイドもそのまま", fmt ("%+.3f dB", db (mag (side (o3), fs, 50) / 0.3)));
        // 足す成分は左右同じ(センターに定位)
        auto c4 = make (fs, lp (1.0f));
        auto o4 = run (c4, lo, lo);
        float d = 0; for (size_t i = 0; i < o4.l.size(); ++i) d = std::max (d, std::abs (o4.l[i] - o4.r[i]));
        check (d == 0.0f, "モノ素材に足した低音は左右で完全に同じ");
    }

    // 11. 無音・ノイズの床は持ち上げない
    {
        auto c = make (fs, lp (1.0f));
        std::vector<float> z (48000, 0.0f);
        auto y = runMono (c, z);
        check (peakOf (y) == 0.0f, "無音は無音のまま");
        std::mt19937 rng (5); std::uniform_real_distribution<float> u (-1.0f, 1.0f);
        std::vector<float> nz (96000); for (auto& v : nz) v = u (rng) * 3.0e-5f; // 約 −90dB
        auto c2 = make (fs, lp (1.0f)); auto y2 = runMono (c2, nz);
        double e = 0; for (size_t i = 48000; i < 96000; ++i) { const double dd = y2[i] - nz[i - (size_t) lat]; e += dd * dd; }
        check (std::sqrt (e / 48000) < 1e-7, "−90dB のノイズには何も足さない(ゲート −60dB)", fmt ("残差 RMS %.2e", std::sqrt (e / 48000)));
    }

    // 12. BEFORE/AFTER・PHONE の切替で段差なし
    {
        auto x = sine (fs, 50, 0.6, 1.0);
        auto c = make (fs, lp (1.0f));
        std::vector<float> y (x);
        c.process (y.data(), nullptr, 24000);
        auto p = lp (1.0f); p.bypass = true; c.setParams (p);
        c.process (y.data() + 24000, nullptr, 24000);
        float jump = 0; for (size_t i = 23000; i < 26000; ++i) jump = std::max (jump, std::abs (y[i] - y[i - 1]));
        check (jump < 0.02f, "AFTER→BEFORE の切替で段差なし(10ms クロスフェード)", fmt ("最大差 %.4f", jump));

        auto c2 = make (fs, lp (1.0f));
        std::vector<float> y2 (x);
        c2.process (y2.data(), nullptr, 24000);
        auto p2 = lp (1.0f); p2.phone = true; c2.setParams (p2);
        c2.process (y2.data() + 24000, nullptr, 24000);
        float j2 = 0; for (size_t i = 23000; i < 26000; ++i) j2 = std::max (j2, std::abs (y2[i] - y2[i - 1]));
        check (j2 < 0.02f, "PHONE ON の切替で段差なし", fmt ("最大差 %.4f", j2));
    }

    // 13. PHONE: スマホ相当で聴くと差が分かる
    {
        auto x = sine (fs, 50, 0.3, 1.6);
        auto p0 = lp (0); p0.phone = true;
        auto p1 = lp (1.0f); p1.phone = true;
        auto c0 = make (fs, p0); auto y0 = runMono (c0, x);
        auto c1 = make (fs, p1); auto y1 = runMono (c1, x);
        check (db (mag (y0, fs, 50) / 0.3) < -30, "PHONE ON: 50Hz は −30dB 以上下がる(スマホで聞こえない状態)", fmt ("%.1f dB", db (mag (y0, fs, 50) / 0.3)));
        auto c2 = make (fs, p0); auto y2 = runMono (c2, sine (fs, 1000, 0.3, 1.6));
        check (std::abs (db (mag (y2, fs, 1000) / 0.3)) < 0.1, "PHONE ON: 1kHz はそのまま(±0.1dB)", fmt ("%+.3f dB", db (mag (y2, fs, 1000) / 0.3)));
        const double rms0 = phoneBand (y0, fs), rms1 = phoneBand (y1, fs);
        check (db (rms1 / rms0) > 20, "PHONE ON のまま ZUUN 0→100% で聞こえる量が +20dB 以上", fmt ("%+.1f dB", db (rms1 / rms0)));
    }

    // 14. サンプルレート・ブロックサイズ・FREQ
    {
        double r[3]; int k = 0;
        for (double f : { 44100.0, 48000.0, 96000.0 })
        {
            auto c = make (f, lp (1.0f, 1.0f));
            auto y = runMono (c, sine (f, 50, 0.3, 1.6));
            r[k++] = db (mag (y, f, 100) / mag (y, f, 50));
        }
        check (std::abs (r[0] - r[1]) < 0.5 && std::abs (r[2] - r[1]) < 0.5, "44.1k / 48k / 96k で倍音の量が同じ(差 0.5dB 未満)", fmt ("%.2f / %.2f / %.2f", r[0], r[1], r[2]));
        check (make (96000.0, lp (0)).getLatency() == 143, "96kHz でレイテンシ 143 サンプル");

        auto x = sine (fs, 45, 0.7, 1.0);
        for (auto& v : x) v += 0.05f;
        auto ca = make (fs, lp (0.8f)); auto ya = runMono (ca, x, 1);
        auto cb = make (fs, lp (0.8f)); auto yb = runMono (cb, x, 512);
        check (ya == yb, "ブロックサイズ 1 と 512 で結果が一致");

        auto ci = make (fs, lp (0)); auto cn = make (fs, lp (0));
        std::vector<float> l = x, rr = x;
        auto o = run (ci, l, rr); auto m = runMono (cn, x);
        check (o.l == m, "ステレオ(L=R)とモノで結果が一致");

        // FREQ 250Hz にすると 200Hz の音にも倍音が足される(40Hz だとほぼ足されない)
        auto cw = make (fs, lp (1.0f, 1.0f, 250)); auto yw = runMono (cw, sine (fs, 200, 0.3, 1.6));
        auto cn2 = make (fs, lp (1.0f, 1.0f, 40)); auto yn = runMono (cn2, sine (fs, 200, 0.3, 1.6));
        check (db (mag (yw, fs, 400) / mag (yw, fs, 200)) > db (mag (yn, fs, 400) / mag (yn, fs, 200)) + 15,
               "FREQ 250Hz は 200Hz にも倍音を足す(40Hz より +15dB 以上)",
               fmt ("%.1f / %.1f dB", db (mag (yw, fs, 400) / mag (yw, fs, 200)), db (mag (yn, fs, 400) / mag (yn, fs, 200))));
    }

    // 15. 壊れない
    {
        std::mt19937 rng (9); std::uniform_real_distribution<float> u (0.0f, 1.0f);
        bool ok = true;
        for (int t = 0; t < 30; ++t)
        {
            LowParams p; p.amount = u (rng); p.character = u (rng); p.freqHz = 40 + 210 * u (rng);
            p.monoHz = u (rng) < 0.2f ? 0.0f : 20 + 280 * u (rng); p.outputDb = -12 + 24 * u (rng);
            p.phone = u (rng) < 0.3f; p.bypass = u (rng) < 0.2f;
            auto c = make (fs, p);
            std::vector<float> l (8192), r (8192);
            for (size_t i = 0; i < l.size(); ++i)
            {
                const int kind = t % 4;
                l[i] = kind == 0 ? (i == 100 ? 1.0f : 0.0f) : kind == 1 ? 1.0f : kind == 2 ? 1e-30f : (u (rng) * 2 - 1) * 4.0f;
                r[i] = -l[i] * 0.5f;
            }
            auto o = run (c, l, r, 1 + t * 37);
            for (size_t i = 0; i < l.size(); ++i) ok &= std::isfinite (o.l[i]) && std::isfinite (o.r[i]);
        }
        check (ok, "ランダムなパラメータ・インパルス・DC・極小値・過大入力で NaN/Inf なし");
    }

    // 16. 速さ
    {
        auto c = make (fs, lp (0.7f));
        std::vector<float> l = sine (fs, 55, 0.5, 10.0), r = l;
        const auto a = std::chrono::steady_clock::now();
        run (c, l, r, 512);
        const double sec = std::chrono::duration<double> (std::chrono::steady_clock::now() - a).count();
        check (10.0 / sec > 50, "48kHz ステレオで実時間の 50 倍速以上", fmt ("%.0f 倍速", 10.0 / sec));
    }

    const double total = std::chrono::duration<double> (std::chrono::steady_clock::now() - t0).count();
    std::printf ("\n%d passed, %d failed (%.2fs)\n", passes, failures, total);
    return failures == 0 ? 0 : 1;
}
