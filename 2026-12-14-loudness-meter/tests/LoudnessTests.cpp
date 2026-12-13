// JUCE 不要の計測テスト。 cmake -DLOUDNAVI_BUILD_PLUGIN=OFF でも動く。
// 期待値は EBU Tech 3341(ラウドネス)/ 3342(LRA)の最小要件テストに合わせている。
#include "../Source/dsp/LoudnessCore.h"

#include <chrono>
#include <cmath>
#include <cstdio>
#include <random>
#include <vector>

static int failures = 0;
#define CHECK(cond, msg) do { if (!(cond)) { std::printf ("FAIL: %s\n", msg); ++failures; } else { std::printf ("ok  : %s\n", msg); } } while (0)

using loudnavi::LoudnessCore;
static constexpr double pi = 3.14159265358979323846;

struct Seg { double seconds; double dbfs; double hz = 1000.0; };

// 区間ごとにレベルを変えたステレオ(L=R)のサイン波を作る
static std::vector<float> tone (const std::vector<Seg>& segs, double sr)
{
    std::vector<float> v;
    double ph = 0.0;
    for (const auto& s : segs)
    {
        const int n = (int) std::lround (s.seconds * sr);
        const double amp = s.dbfs <= -200 ? 0.0 : std::pow (10.0, s.dbfs / 20.0);
        for (int i = 0; i < n; ++i)
        {
            v.push_back ((float) (amp * std::sin (ph)));
            ph += 2.0 * pi * s.hz / sr;
        }
    }
    return v;
}

// ブロック長 512 で計測(stereo = false ならモノラル)
static LoudnessCore measure (const std::vector<float>& x, double sr, bool stereo = true, int block = 512)
{
    LoudnessCore core;
    core.prepare (sr);
    for (size_t i = 0; i < x.size(); i += (size_t) block)
    {
        const int n = (int) std::min ((size_t) block, x.size() - i);
        const float* ch[2] = { x.data() + i, x.data() + i };
        core.process (ch, stereo ? 2 : 1, n);
    }
    return core;
}

static bool near (double a, double b, double tol) { return std::abs (a - b) <= tol; }

int main()
{
    char msg[256];

    // 1. K 特性の係数が BS.1770 の 48kHz 規格値と一致
    {
        loudnavi::Biquad s, h;
        loudnavi::kWeighting (48000.0, s, h);
        const bool ok = near (s.b0, 1.53512485958697, 1e-8) && near (s.b1, -2.69169618940638, 1e-8)
                     && near (s.b2, 1.19839281085285, 1e-8) && near (s.a1, -1.69065929318241, 1e-8)
                     && near (s.a2, 0.73248077421585, 1e-8) && near (h.a1, -1.99004745483398, 1e-8)
                     && near (h.a2, 0.99007225036621, 1e-8);
        CHECK (ok, "K 特性の係数が BS.1770 の 48kHz 規格値と一致(誤差 1e-8 以内)");
    }

    // 2. EBU 3341 ケース1: 1kHz -23dBFS 20秒 → M/S/I = -23.0 ±0.1
    {
        auto c = measure (tone ({ { 20.0, -23.0 } }, 48000.0), 48000.0);
        std::snprintf (msg, sizeof msg, "3341-1: -23dBFS → M %.2f / S %.2f / I %.2f LUFS(±0.1)", c.getMomentary(), c.getShortTerm(), c.getIntegrated());
        CHECK (near (c.getMomentary(), -23, 0.1) && near (c.getShortTerm(), -23, 0.1) && near (c.getIntegrated(), -23, 0.1), msg);
    }
    // 3. ケース2: -33dBFS → -33
    {
        auto c = measure (tone ({ { 20.0, -33.0 } }, 48000.0), 48000.0);
        std::snprintf (msg, sizeof msg, "3341-2: -33dBFS → I %.2f LUFS(±0.1)", c.getIntegrated());
        CHECK (near (c.getIntegrated(), -33, 0.1), msg);
    }
    // 4. ケース3: -36/-23/-36 dBFS(10/60/10秒)→ 相対ゲートで -23
    {
        auto c = measure (tone ({ { 10, -36 }, { 60, -23 }, { 10, -36 } }, 48000.0), 48000.0);
        std::snprintf (msg, sizeof msg, "3341-3: 相対ゲート → I %.2f LUFS(±0.1)", c.getIntegrated());
        CHECK (near (c.getIntegrated(), -23, 0.1), msg);
    }
    // 5. ケース4: -72/-36/-23/-36/-72 → 絶対+相対ゲートで -23
    {
        auto c = measure (tone ({ { 10, -72 }, { 10, -36 }, { 60, -23 }, { 10, -36 }, { 10, -72 } }, 48000.0), 48000.0);
        std::snprintf (msg, sizeof msg, "3341-4: 絶対+相対ゲート → I %.2f LUFS(±0.1)", c.getIntegrated());
        CHECK (near (c.getIntegrated(), -23, 0.1), msg);
    }
    // 6. サンプルレートが違っても同じ値
    for (double sr : { 44100.0, 88200.0, 96000.0, 192000.0 })
    {
        auto c = measure (tone ({ { 10.0, -23.0 } }, sr), sr);
        std::snprintf (msg, sizeof msg, "%.1fkHz でも -23dBFS → I %.2f LUFS(±0.1)", sr / 1000.0, c.getIntegrated());
        CHECK (near (c.getIntegrated(), -23, 0.1), msg);
    }
    // 7. モノラルはステレオより 3.01 LU 小さい(片チャンネルぶん)
    {
        auto x = tone ({ { 10.0, -20.0 } }, 48000.0);
        auto m = measure (x, 48000.0, false), s = measure (x, 48000.0, true);
        std::snprintf (msg, sizeof msg, "モノラル %.2f / ステレオ %.2f LUFS(差 3.01 ±0.05)", m.getIntegrated(), s.getIntegrated());
        CHECK (near (s.getIntegrated() - m.getIntegrated(), 3.01, 0.05), msg);
    }
    // 8. 無音・-80dBFS は絶対ゲートで計測されない(-inf)、NaN なし
    {
        auto c = measure (tone ({ { 5.0, -300 } }, 48000.0), 48000.0);
        auto d = measure (tone ({ { 5.0, -80 } }, 48000.0), 48000.0);
        const bool ok = std::isinf (c.getIntegrated()) && std::isinf (d.getIntegrated())
                     && ! std::isnan (c.getMomentary()) && ! std::isnan (c.getLoudnessRange()) && c.getLoudnessRange() == 0.0f;
        CHECK (ok, "無音・-80dBFS はインテグレーテッド -inf、LRA 0、NaN なし");
    }
    // 9. ブロック長に依存しない(1 / 64 / 4096 サンプル)
    {
        auto x = tone ({ { 4, -30 }, { 6, -18 }, { 3, -40 } }, 48000.0);
        auto a = measure (x, 48000.0, true, 1), b = measure (x, 48000.0, true, 64), c = measure (x, 48000.0, true, 4096);
        const bool ok = a.getIntegrated() == b.getIntegrated() && b.getIntegrated() == c.getIntegrated()
                     && a.getShortTerm() == c.getShortTerm() && a.getTruePeakDb() == c.getTruePeakDb();
        CHECK (ok, "ブロック長 1 / 64 / 4096 で結果が完全一致");
    }
    // 10. モーメンタリは 400ms で追いつく(無音 → -20dBFS の 0.4 秒後)
    {
        auto c = measure (tone ({ { 2.0, -300 }, { 0.4, -20 } }, 48000.0), 48000.0);
        auto ref = measure (tone ({ { 5.0, -20 } }, 48000.0), 48000.0);
        std::snprintf (msg, sizeof msg, "モーメンタリは 0.4 秒で %.2f LUFS(定常値 %.2f ±0.2)", c.getMomentary(), ref.getMomentary());
        CHECK (near (c.getMomentary(), ref.getMomentary(), 0.2), msg);
    }
    // 11. 最大値の記録
    {
        auto c = measure (tone ({ { 5, -30 }, { 1, -12 }, { 5, -30 } }, 48000.0), 48000.0);
        std::snprintf (msg, sizeof msg, "モーメンタリ最大 %.2f(-12dBFS の 1 秒 → 約 -12.0)、ショートターム最大 %.2f(計算値 -16.6)",
                       c.getMomentaryMax(), c.getShortTermMax());
        CHECK (near (c.getMomentaryMax(), -12.0, 0.2) && near (c.getShortTermMax(), -16.63, 0.15), msg);
    }
    // 12. EBU 3342 ケース1: -20/-30 dBFS 各20秒 → LRA 10 ±1
    {
        auto c = measure (tone ({ { 20, -20 }, { 20, -30 } }, 48000.0), 48000.0);
        std::snprintf (msg, sizeof msg, "3342-1: LRA %.2f LU(10 ±1)", c.getLoudnessRange());
        CHECK (near (c.getLoudnessRange(), 10, 1), msg);
    }
    // 13. ケース2: -20/-15 → LRA 5 ±1
    {
        auto c = measure (tone ({ { 20, -20 }, { 20, -15 } }, 48000.0), 48000.0);
        std::snprintf (msg, sizeof msg, "3342-2: LRA %.2f LU(5 ±1)", c.getLoudnessRange());
        CHECK (near (c.getLoudnessRange(), 5, 1), msg);
    }
    // 14. ケース3: -40/-20 → LRA 20 ±1
    {
        auto c = measure (tone ({ { 20, -40 }, { 20, -20 } }, 48000.0), 48000.0);
        std::snprintf (msg, sizeof msg, "3342-3: LRA %.2f LU(20 ±1)", c.getLoudnessRange());
        CHECK (near (c.getLoudnessRange(), 20, 1), msg);
    }
    // 15. ケース4: -50/-35/-20/-35/-50 → LRA 15 ±1
    {
        auto c = measure (tone ({ { 20, -50 }, { 20, -35 }, { 20, -20 }, { 20, -35 }, { 20, -50 } }, 48000.0), 48000.0);
        std::snprintf (msg, sizeof msg, "3342-4: LRA %.2f LU(15 ±1)", c.getLoudnessRange());
        CHECK (near (c.getLoudnessRange(), 15, 1), msg);
    }
    // 16. トゥルーピーク: fs/4 で位相 45° のサイン(サンプル上は -3dB 低く見える)
    {
        const double sr = 48000.0;
        std::vector<float> x ((size_t) sr);
        for (size_t i = 0; i < x.size(); ++i) x[i] = (float) (0.5 * std::sin (2.0 * pi * (double) i / 4.0 + pi / 4.0));
        auto c = measure (x, sr);
        std::snprintf (msg, sizeof msg, "fs/4・45° のサイン: サンプルピーク %.2f / トゥルーピーク %.2f dBTP(-6.02、+0.2/-0.4)",
                       c.getSamplePeakDb(), c.getTruePeakDb());
        CHECK (near (c.getSamplePeakDb(), -9.03, 0.05) && c.getTruePeakDb() <= -6.02 + 0.2 && c.getTruePeakDb() >= -6.02 - 0.4, msg);
    }
    // 17. トゥルーピーク: 高めの周波数(9.5kHz)でもサンプル間のピークを拾う
    {
        const double sr = 44100.0;
        std::vector<float> x ((size_t) sr);
        for (size_t i = 0; i < x.size(); ++i) x[i] = (float) (0.9 * std::sin (2.0 * pi * 9500.0 * (double) i / sr + 0.3));
        auto c = measure (x, sr);
        std::snprintf (msg, sizeof msg, "9.5kHz 0.9 振幅: トゥルーピーク %.2f dBTP(-0.92、+0.2/-0.4)、サンプルピーク %.2f",
                       c.getTruePeakDb(), c.getSamplePeakDb());
        CHECK (c.getTruePeakDb() <= -0.92 + 0.2 && c.getTruePeakDb() >= -0.92 - 0.4, msg);
    }
    // 18. ノイズでもトゥルーピーク >= サンプルピーク
    {
        std::mt19937 rng (3);
        std::normal_distribution<float> nd (0.0f, 0.2f);
        std::vector<float> x (48000 * 5);
        for (auto& v : x) v = nd (rng);
        auto c = measure (x, 48000.0);
        std::snprintf (msg, sizeof msg, "ノイズ: トゥルーピーク %.2f >= サンプルピーク %.2f", c.getTruePeakDb(), c.getSamplePeakDb());
        CHECK (c.getTruePeakDb() >= c.getSamplePeakDb() && c.getTruePeakDb() - c.getSamplePeakDb() < 3.0f, msg);
    }
    // 19. リセットで全部クリア
    {
        auto x = tone ({ { 5.0, -10.0 } }, 48000.0);
        LoudnessCore c; c.prepare (48000.0);
        const float* ch[2] = { x.data(), x.data() };
        c.process (ch, 2, (int) x.size());
        c.reset();
        const bool ok = std::isinf (c.getIntegrated()) && std::isinf (c.getMomentary()) && std::isinf (c.getTruePeakDb())
                     && c.getMeasuredSeconds() == 0.0;
        CHECK (ok, "reset() でインテグレーテッド・モーメンタリ・ピーク・経過時間がクリアされる");
    }
    // 20. 履歴用の 100ms ごとの値
    {
        auto x = tone ({ { 1.0, -20.0 } }, 48000.0);
        LoudnessCore c; c.prepare (48000.0);
        int total = 0;
        for (size_t i = 0; i < x.size(); i += 1000)
        {
            const float* ch[2] = { x.data() + i, x.data() + i };
            c.process (ch, 2, (int) std::min<size_t> (1000, x.size() - i));
            total += c.getNumNewSlots();
        }
        std::snprintf (msg, sizeof msg, "1 秒で履歴が 10 点(%d 点)、最後のショートターム %.2f", total, c.getNewSlotShortTerm (0));
        CHECK (total == 10, msg);
    }
    // 21. 目標との差
    {
        CHECK (near (loudnavi::differenceToTarget (-9.0f, -14.0f), 5.0, 1e-6) && near (loudnavi::differenceToTarget (-18.0f, -14.0f), -4.0, 1e-6)
               && loudnavi::differenceToTarget (loudnavi::kNegInf, -14.0f) == 0.0f,
               "目標との差: -9 → +5 LU、-18 → -4 LU、未計測は 0");
    }
    // 22. 長時間(1 時間相当)でもメモリが増えず、値が安定
    {
        auto x = tone ({ { 10.0, -16.0 } }, 48000.0);
        LoudnessCore c; c.prepare (48000.0);
        const float* ch[2] = { x.data(), x.data() };
        for (int k = 0; k < 360; ++k) c.process (ch, 2, (int) x.size());
        std::snprintf (msg, sizeof msg, "1 時間計測: I %.2f LUFS(-16 ±0.1)、経過 %.0f 秒", c.getIntegrated(), c.getMeasuredSeconds());
        CHECK (near (c.getIntegrated(), -16, 0.1) && near (c.getMeasuredSeconds(), 3600, 0.5), msg);
    }
    // 23. 負荷
    {
        std::mt19937 rng (5);
        std::uniform_real_distribution<float> u (-0.5f, 0.5f);
        std::vector<float> L (48000 * 10), R (48000 * 10);
        for (size_t i = 0; i < L.size(); ++i) { L[i] = u (rng); R[i] = u (rng); }
        LoudnessCore c; c.prepare (48000.0);
        const auto t0 = std::chrono::steady_clock::now();
        for (size_t i = 0; i < L.size(); i += 512)
        {
            const float* ch[2] = { L.data() + i, R.data() + i };
            c.process (ch, 2, (int) std::min<size_t> (512, L.size() - i));
        }
        const double ms = std::chrono::duration<double, std::milli> (std::chrono::steady_clock::now() - t0).count();
        std::snprintf (msg, sizeof msg, "負荷: ステレオ 10 秒を %.1f ms で計測(CPU 約 %.2f%%)", ms, ms / 100.0);
        CHECK (ms < 1000.0, msg);
    }

    std::printf ("\n%s (%d failure%s)\n", failures == 0 ? "ALL PASSED" : "FAILED", failures, failures == 1 ? "" : "s");
    return failures == 0 ? 0 : 1;
}
