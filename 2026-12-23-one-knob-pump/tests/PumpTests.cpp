// NoriPump DSP テスト(JUCE 不要)
#include "../Source/dsp/PumpCore.h"
#include <chrono>
#include <cstdio>
#include <functional>
#include <random>
#include <string>
#include <vector>

using namespace noripump;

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
static double toDb (double g) { return 20.0 * std::log10 (std::max (g, 1e-12)); }

static PumpParams params (float amount, int curve = Smooth, int rate = defaultRate)
{
    PumpParams p; p.amount = amount; p.curve = curve; p.rate = rate; return p;
}

static PumpCore make (double fs, const PumpParams& p)
{
    PumpCore c; c.setParams (p); c.prepare (fs); return c;
}

// DC(=1.0)を流して、サンプルごとのゲインを取り出す。再生中として ppq を渡す
static std::vector<float> gainTrace (PumpCore& c, double fs, double bpm, int n, int block = 256, double startPpq = 0.0, bool playing = true)
{
    std::vector<float> l ((size_t) n, 1.0f), r ((size_t) n, 1.0f);
    for (int i = 0; i < n; i += block)
    {
        c.setTransport (playing, startPpq + (double) i * bpm / 60.0 / fs, bpm);
        c.process (l.data() + i, r.data() + i, std::min (block, n - i));
    }
    return l;
}

static double rms (const std::vector<float>& x, size_t a, size_t b)
{
    double e = 0; for (size_t i = a; i < b; ++i) e += (double) x[i] * x[i]; return std::sqrt (e / (double) (b - a));
}

int main()
{
    const auto t0 = std::chrono::steady_clock::now();

    // 1. PUMP=0 で原音と完全一致
    {
        auto c = make (48000, params (0.0f));
        std::mt19937 rng (1); std::normal_distribution<float> nd (0.0f, 0.3f);
        std::vector<float> l (48000), r (48000);
        for (auto& v : l) v = nd (rng);
        for (auto& v : r) v = nd (rng);
        auto l0 = l, r0 = r;
        for (int i = 0; i < 48000; i += 256) { c.setTransport (true, i / 24000.0, 120); c.process (l.data() + i, r.data() + i, std::min (256, 48000 - i)); }
        bool same = l == l0 && r == r0;
        check (same, "PUMP=0 で原音と完全一致(レイテンシ 0)");
    }

    // 2. 120BPM・1/4 で 0.5 秒周期。拍の頭で下がり、次の拍の前に戻る
    {
        auto c = make (48000, params (0.6f));
        auto g = gainTrace (c, 48000, 120, 48000 * 2);
        // 2拍目(サンプル 24000〜48000)を見る
        size_t minAt = 24000; float mn = 2.0f;
        for (size_t i = 24000; i < 48000; ++i) if (g[i] < mn) { mn = g[i]; minAt = i; }
        const double minMs = (double) (minAt - 24000) / 48.0;
        const double endGain = g[47990];
        check (minMs < 15.0, "拍の頭ですぐ下がる(最小点までの時間)", fmt ("%.1f ms", minMs));
        check (std::abs (toDb (mn) - depthDb (0.6f)) < 0.3, "下がる深さが PUMP の設計値どおり", fmt ("%.2f dB(設計 %.2f dB)", toDb (mn), depthDb (0.6f)));
        check (toDb (endGain) > -0.1, "次の拍の直前には戻っている", fmt ("%.3f dB", toDb (endGain)));
        // 周期性: 2拍目と3拍目の形が一致
        auto g2 = gainTrace (c, 48000, 120, 48000, 256, 2.0);
        double diff = 0; for (size_t i = 0; i < 24000; ++i) diff = std::max (diff, (double) std::abs (g2[i] - g[24000 + i]));
        check (diff < 1e-4, "毎拍同じ形でくり返す(拍位置から決まる)", fmt ("最大差 %.2e", diff));
    }

    // 3. PUMP を上げるほど深い。最大 −26dB 程度
    {
        double prev = 1.0; bool mono = true; double maxDb = 0;
        for (float a : { 0.1f, 0.3f, 0.5f, 0.7f, 0.9f, 1.0f })
        {
            auto c = make (48000, params (a));
            auto g = gainTrace (c, 48000, 120, 48000);
            const double mn = *std::min_element (g.begin() + 24000, g.end());
            if (mn >= prev) mono = false;
            prev = mn; maxDb = toDb (mn);
        }
        check (mono, "PUMP に対して深さが単調に増える");
        check (maxDb < -24.0 && maxDb > -28.0, "PUMP 100% の深さ", fmt ("%.1f dB", maxDb));
        check (std::abs (depthDb (0.5f) - (-6.3)) < 1.0, "PUMP 50% は約 −6dB(やりすぎない初期値)", fmt ("%.2f dB", depthDb (0.5f)));
    }

    // 4. RATE: 1/8 は1拍に2回、1/1 は4拍に1回、1/4T は1拍の 2/3 周期
    {
        auto countDips = [] (const std::vector<float>& g)
        {
            int dips = 0; bool down = false;
            for (float v : g) { if (! down && v < 0.7f) { dips++; down = true; } if (down && v > 0.95f) down = false; }
            return dips;
        };
        for (auto [rate, expect] : { std::pair<int,int> { 3, 8 }, { 0, 1 }, { 4, 16 }, { 5, 6 } })
        {
            auto c = make (48000, params (0.8f, Hard, rate));
            auto g = gainTrace (c, 48000, 120, 96000); // 4拍
            const int d = countDips (g);
            check (d == expect, std::string ("RATE ") + rates[rate].name + " の回数(4拍で)", fmt ("%.0f 回(期待 %.0f)", d, expect));
        }
    }

    // 5. DAW の拍位置に追従: 0.5拍から再生を始めたら周期の真ん中から
    {
        auto c = make (48000, params (0.6f));
        auto g = gainTrace (c, 48000, 120, 4800, 256, 0.5);
        const double phase = c.getPhase();
        check (g[0] > 0.97f, "0.5拍から始めると下がっていない位置から始まる", fmt ("最初のゲイン %.3f", g[0]));
        check (std::abs (phase - (0.5 + 0.2)) < 0.01, "周期内の位置がDAWの拍に合う", fmt ("phase %.3f(期待 0.700)", phase));
    }

    // 6. ループで拍位置が戻ったら即座に合わせる
    {
        auto c = make (48000, params (0.8f, Hard));
        std::vector<float> l (512, 1.0f), r (512, 1.0f);
        c.setTransport (true, 3.9, 120); c.process (l.data(), r.data(), 256);   // 拍の終わり近く(戻っている)
        c.setTransport (true, 0.0, 120); c.process (l.data() + 256, r.data() + 256, 256); // ループ先頭へ
        const float mn = *std::min_element (l.begin() + 256, l.end());
        check (l[200] > 0.95f && mn < 0.3f, "ループで頭に戻ると、その拍の頭のダッキングが入る", fmt ("戻る前 %.2f / 戻った後の最小 %.2f", l[200], mn));
    }

    // 7. 停止中は BPM で自走(プレビューで確認できる)
    {
        auto c = make (48000, params (0.6f));
        auto g = gainTrace (c, 48000, 100, 48000 * 3, 256, 0.0, false);
        int dips = 0; bool down = false;
        for (float v : g) { if (! down && v < 0.8f) { dips++; down = true; } if (down && v > 0.97f) down = false; }
        check (dips == 5, "停止中も BPM(100)で自走", fmt ("3秒で %.0f 回(期待 5)", dips));
    }

    // 8. サンプルレートを変えても時間(ms)で同じ形
    {
        std::vector<double> at;
        for (double fs : { 44100.0, 48000.0, 96000.0 })
        {
            auto c = make (fs, params (0.6f, Punch));
            auto g = gainTrace (c, fs, 128, (int) fs);
            // −3dB まで戻る時刻
            const size_t start = (size_t) (fs * 60.0 / 128.0);
            size_t i = start + (size_t) (fs * 0.02);
            while (i < g.size() && toDb (g[i]) < -3.0) ++i;
            at.push_back ((double) (i - start) / fs * 1000.0);
        }
        const double spread = *std::max_element (at.begin(), at.end()) - *std::min_element (at.begin(), at.end());
        check (spread < 0.5, "44.1k / 48k / 96k で戻りの時刻がそろう", fmt ("%.1f / %.1f / %.1f ms", at[0], at[1], at[2]));
    }

    // 9. クリック(段差)がない: すべてのカーブ・RATE でサンプル間のゲイン変化が小さい
    {
        double worst = 0; std::string where;
        for (int curve : { Smooth, Punch, Hard, Custom })
            for (int rate = 0; rate < numRates; ++rate)
            {
                auto p = params (1.0f, curve, rate);
                p.hold = 0.0f; p.release = 0.05f; p.tension = -1.0f; // Custom はいちばん急な形
                auto c = make (48000, p);
                auto g = gainTrace (c, 48000, 174, 48000);
                for (size_t i = 1; i < g.size(); ++i)
                {
                    const double d = std::abs (g[i] - g[i - 1]);
                    if (d > worst) { worst = d; where = std::string (rates[rate].name) + " curve " + std::to_string (curve); }
                }
            }
        // 1サンプルで 2% 以内(PUMP 100% の −26dB の落差を 1ms 以上かけて動かす目安)
        check (worst < 0.02, "段差なし(全カーブ×全RATE、174BPM、PUMP 100%)", fmt ("最大 %.4f/サンプル", worst) + "(" + where + ")");
    }

    // 10. カーブの違い: Punch は早く戻り、Hard は粘ってから戻る
    {
        auto at = [] (int curve, double frac)
        {
            auto c = make (48000, params (0.7f, curve));
            auto g = gainTrace (c, 48000, 120, 48000);
            return toDb (g[24000 + (size_t) (24000 * frac)]);
        };
        const double sm = at (Smooth, 0.25), pu = at (Punch, 0.25), ha = at (Hard, 0.15);
        check (pu > sm, "周期の 1/4 で Punch は Smooth より戻っている", fmt ("Punch %.1f dB / Smooth %.1f dB", pu, sm));
        check (ha < -10.0, "Hard は周期の 15% までほぼ下がったまま", fmt ("%.1f dB", ha));
        const double haEnd = at (Hard, 0.5);
        check (haEnd > -0.1, "Hard も周期の半分では戻りきる", fmt ("%.2f dB", haEnd));
    }

    // 11. Custom の TENSION: +1 は −1 より戻りが遅い
    {
        auto mid = [] (float t)
        {
            auto p = params (0.8f, Custom); p.hold = 0.0f; p.release = 0.8f; p.tension = t;
            auto c = make (48000, p);
            auto g = gainTrace (c, 48000, 120, 48000);
            return toDb (g[24000 + 24000 * 4 / 10]);
        };
        const double neg = mid (-1.0f), zero = mid (0.0f), pos = mid (1.0f);
        check (neg > zero && zero > pos, "TENSION −1 / 0 / +1 で戻り方が変わる", fmt ("%.1f / %.1f / %.1f dB", neg, zero, pos));
    }

    // 12. LOW ONLY: 50Hz は大きく揺れ、5kHz はほぼ揺れない
    {
        auto modDepth = [] (bool lowOnly, double freq)
        {
            auto p = params (1.0f, Hard); p.lowOnly = lowOnly; p.xoverHz = 150.0f;
            auto c = make (48000, p);
            const int n = 48000 * 2;
            std::vector<float> l ((size_t) n), r ((size_t) n);
            for (int i = 0; i < n; ++i) l[(size_t) i] = r[(size_t) i] = (float) (0.5 * std::sin (2 * 3.14159265358979 * freq * i / 48000.0));
            for (int i = 0; i < n; i += 256) { c.setTransport (true, i / 24000.0, 120); c.process (l.data() + i, r.data() + i, std::min (256, n - i)); }
            // 1周期を 10ms ごとに区切り、RMS の最大/最小
            double mx = 0, mn = 1e9;
            for (size_t s = 48000; s + 480 <= 72000; s += 480) { const double v = rms (l, s, s + 480); mx = std::max (mx, v); mn = std::min (mn, v); }
            return toDb (mx / mn);
        };
        const double lo = modDepth (true, 50.0), hi = modDepth (true, 5000.0), full = modDepth (false, 5000.0);
        check (lo > 12.0, "LOW ONLY: 50Hz はしっかり揺れる", fmt ("%.1f dB", lo));
        check (hi < 0.5, "LOW ONLY: 5kHz はほぼ揺れない(ハイハット・ボーカルが残る)", fmt ("%.2f dB", hi));
        check (full > 20.0, "全帯域モードでは 5kHz も揺れる", fmt ("%.1f dB", full));
    }

    // 13. LOW ONLY で深さ 0 のとき、帯域の和が平ら(LR4)
    {
        double worst = 0;
        for (double f : { 40.0, 100.0, 150.0, 220.0, 1000.0, 8000.0 })
        {
            auto p = params (0.0f); p.lowOnly = true; p.xoverHz = 150.0f;
            auto c = make (48000, p);
            const int n = 48000;
            std::vector<float> l ((size_t) n), r ((size_t) n);
            for (int i = 0; i < n; ++i) l[(size_t) i] = r[(size_t) i] = (float) std::sin (2 * 3.14159265358979 * f * i / 48000.0);
            for (int i = 0; i < n; i += 256) c.process (l.data() + i, r.data() + i, std::min (256, n - i));
            worst = std::max (worst, std::abs (toDb (rms (l, 24000, 48000) / std::sqrt (0.5))));
        }
        check (worst < 0.05, "LOW ONLY の帯域分割を足すと平ら(40Hz〜8kHz)", fmt ("最大 %.3f dB", worst));
    }

    // 14. ブロックサイズに依存しない
    {
        auto a = make (48000, params (0.7f, Punch)), b = make (48000, params (0.7f, Punch));
        auto ga = gainTrace (a, 48000, 140, 48000, 64), gb = gainTrace (b, 48000, 140, 48000, 512);
        double diff = 0; for (size_t i = 0; i < ga.size(); ++i) diff = std::max (diff, (double) std::abs (ga[i] - gb[i]));
        check (diff < 1e-5, "ブロックサイズ 64 / 512 で同じ出力", fmt ("最大差 %.2e", diff));
    }

    // 15. 左右に同じゲイン(モノ互換)・NaN なし
    {
        auto p = params (1.0f, Hard); p.lowOnly = true;
        auto c = make (48000, p);
        std::mt19937 rng (7); std::normal_distribution<float> nd (0.0f, 2.0f);
        const int n = 48000 * 5;
        std::vector<float> l ((size_t) n), r ((size_t) n);
        for (int i = 0; i < n; ++i) l[(size_t) i] = r[(size_t) i] = nd (rng);
        for (int i = 0; i < n; i += 256) { c.setTransport (true, i / 24000.0, 120); c.process (l.data() + i, r.data() + i, std::min (256, n - i)); }
        bool finite = true, same = true;
        for (int i = 0; i < n; ++i) { if (! std::isfinite (l[(size_t) i]) || ! std::isfinite (r[(size_t) i])) finite = false; if (l[(size_t) i] != r[(size_t) i]) same = false; }
        check (finite, "+6dB のノイズ 5秒で NaN/Inf なし");
        check (same, "同じ入力なら左右の出力が一致(モノ互換)");
    }

    // 16. OUTPUT と PUMP の急変がなめらか
    {
        auto c = make (48000, params (0.0f));
        std::vector<float> l (14400, 1.0f), r (14400, 1.0f);
        c.setTransport (true, 0.25, 120); c.process (l.data(), r.data(), 4800);
        auto p = params (0.0f); p.outputDb = -12.0f; c.setParams (p);
        c.setTransport (true, 0.25 + 0.1, 120); c.process (l.data() + 4800, r.data() + 4800, 9600);
        double step = 0; for (int i = 4800; i < 14400; ++i) step = std::max (step, (double) std::abs (l[(size_t) i] - l[(size_t) i - 1]));
        check (step < 0.01 && std::abs (toDb (l[14399]) + 12.0) < 0.05, "OUTPUT −12dB への切替で段差なし・200ms 後に設定値", fmt ("最大段差 %.4f / 最終 %.2f dB", step, toDb (l[14399])));
    }

    // 17. 負荷
    {
        auto p = params (0.7f, Punch); p.lowOnly = true;
        auto c = make (48000, p);
        const int n = 48000 * 10;
        std::vector<float> l ((size_t) n, 0.1f), r ((size_t) n, 0.1f);
        const auto a = std::chrono::steady_clock::now();
        for (int i = 0; i < n; i += 256) { c.setTransport (true, i / 24000.0, 120); c.process (l.data() + i, r.data() + i, std::min (256, n - i)); }
        const double sec = std::chrono::duration<double> (std::chrono::steady_clock::now() - a).count();
        check (sec / 10.0 < 0.02, "CPU 負荷(1コア比、LOW ONLY あり)", fmt ("%.2f%%", sec / 10.0 * 100.0));
    }

    const double total = std::chrono::duration<double> (std::chrono::steady_clock::now() - t0).count();
    std::printf ("\n%d passed, %d failed (%.1fs)\n", passes, failures, total);
    return failures == 0 ? 0 : 1;
}
