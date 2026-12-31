// Atsu DSP テスト(JUCE 不要)
#include "../Source/dsp/AtsuCore.h"
#include <chrono>
#include <cstdio>
#include <random>
#include <string>
#include <vector>

using namespace atsu;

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
static double db (double v) { return 20.0 * std::log10 (v + 1e-15); }

static AtsuParams ap (float amount, int style = styleSmooth, float ceiling = -1.0f, float release = 80.0f, float width = 1.0f)
{
    AtsuParams p; p.amount = amount; p.style = style; p.ceilingDb = ceiling; p.releaseMs = release; p.width = width; return p;
}
static AtsuCore make (double fs, const AtsuParams& p) { AtsuCore c; c.setParams (p); c.prepare (fs); return c; }

struct Stereo { std::vector<float> l, r; };
static Stereo run (AtsuCore& c, Stereo s, int block = 256)
{
    for (size_t i = 0; i < s.l.size(); i += (size_t) block)
    {
        const int n = (int) std::min ((size_t) block, s.l.size() - i);
        c.process (&s.l[i], &s.r[i], n);
    }
    return s;
}

static std::vector<float> sine (double fs, double hz, double amp, double seconds, double phase = 0.0)
{
    std::vector<float> x ((size_t) (fs * seconds));
    for (size_t i = 0; i < x.size(); ++i) x[i] = (float) (amp * std::sin (2 * PI * hz * (double) i / fs + phase));
    return x;
}

// 曲っぽい合成素材: 120BPM のキック・ベース・ハット(ノイズ)・和音(パッド)。ステレオ
static Stereo music (double fs, double seconds, double gainDb = -6.0, unsigned seed = 1)
{
    std::mt19937 rng (seed);
    std::normal_distribution<float> nd (0.0f, 1.0f);
    const size_t n = (size_t) (fs * seconds);
    Stereo s { std::vector<float> (n), std::vector<float> (n) };
    const double g = std::pow (10.0, gainDb / 20.0);
    float hpPrevIn = 0, hpPrevOut = 0;
    for (size_t i = 0; i < n; ++i)
    {
        const double t = (double) i / fs;
        const double sb = std::fmod (t, 0.5);
        const double kick = 0.9 * std::sin (2 * PI * (50.0 * sb + 1.5 * (1 - std::exp (-sb / 0.03)))) * std::exp (-sb / 0.15);
        const int eighth = (int) (t / 0.25);
        const double se = t - eighth * 0.25;
        const double bf = (eighth / 8) % 2 == 0 ? 55.0 : 73.4;
        const double bass = 0.35 * std::sin (2 * PI * bf * t) * std::min (1.0, se / 0.005) * std::exp (-se / 0.3);
        // ハット(ハイパスしたノイズを 16分で)
        const float w = nd (rng);
        const float hp = 0.95f * (hpPrevOut + w - hpPrevIn);
        hpPrevIn = w; hpPrevOut = hp;
        const double sh = std::fmod (t, 0.125);
        const double hat = 0.12 * hp * std::exp (-sh / 0.02);
        const double pad = 0.08 * (std::sin (2 * PI * 220 * t) + std::sin (2 * PI * 277.2 * t + 0.3) + std::sin (2 * PI * 329.6 * t + 0.7));
        const double snare = (std::fmod (t + 0.5, 1.0) < 0.12) ? 0.25 * nd (rng) * std::exp (-std::fmod (t + 0.5, 1.0) / 0.05) : 0.0;
        s.l[i] = (float) (g * (kick + bass + hat + pad * 1.1 + snare));
        s.r[i] = (float) (g * (kick + bass + hat * 0.7 + pad * 0.9 + snare));
    }
    return s;
}

// 独立したトゥルーピーク(16倍・片側 64 タップの Kaiser 窓 sinc)。区間 [from, end) を見る
static double truePeak (const std::vector<float>& x, size_t from = 0)
{
    const int up = 16, half = 64;
    auto kaiser = [] (double u)
    {
        auto i0 = [] (double v) { double s = 1, t = 1; for (int k = 1; k < 30; ++k) { t *= (v / 2) / k; s += t * t; } return s; };
        const double beta = 9.0;
        return std::abs (u) >= 1 ? 0.0 : i0 (beta * std::sqrt (1 - u * u)) / i0 (beta);
    };
    static std::vector<double> table;
    if (table.empty())
    {
        table.resize ((size_t) (up * 2 * half));
        for (int p = 1; p < up; ++p)
            for (int k = -half + 1; k <= half; ++k)
            {
                const double t = (double) p / up - k;
                table[(size_t) (p * 2 * half + (k + half - 1))] = std::sin (PI * t) / (PI * t) * kaiser (t / half);
            }
    }
    double peak = 0;
    for (size_t n = std::max<size_t> (from, (size_t) half); n + (size_t) half < x.size(); ++n)
    {
        peak = std::max (peak, (double) std::abs (x[n]));
        for (int p = 1; p < up; ++p)
        {
            const double* c = &table[(size_t) (p * 2 * half)];
            double acc = 0;
            for (int k = -half + 1; k <= half; ++k) acc += x[n + (size_t) k] * c[k + half - 1];
            peak = std::max (peak, std::abs (acc));
        }
    }
    return peak;
}
static double truePeakDb (const Stereo& s, size_t from = 0) { return db (std::max (truePeak (s.l, from), truePeak (s.r, from))); }

static float integrated (const Stereo& s, double fs, size_t from = 0)
{
    LoudnessCore m; m.prepare (fs);
    const float* ch[2] = { s.l.data() + from, s.r.data() + from };
    m.process (ch, 2, (int) (s.l.size() - from));
    return m.getIntegrated();
}

int main()
{
    const double fs = 48000.0;

    // ---------------- 素通し ----------------
    {
        auto c = make (fs, ap (0.0f, styleSmooth));
        const int lat = c.getLatency();
        check (lat == 96 + 64, "レイテンシ = 先読み 2ms + トゥルーピーク検出 64 サンプル(48kHz で 160)", fmt ("%.0f samples", lat));
        Stereo in = music (fs, 2.0, -12.0);
        const auto out = run (c, in);
        bool exact = true;
        for (size_t i = (size_t) lat; i < in.l.size(); ++i)
            if (out.l[i] != in.l[i - (size_t) lat] || out.r[i] != in.r[i - (size_t) lat]) { exact = false; break; }
        check (exact, "ATSU 0%・天井より小さい素材は原音とビット一致(SMOOTH)");
    }
    {
        auto c = make (fs, ap (0.0f, styleClean, -1.0f, 80.0f, 1.0f));
        auto pr = c.getParams(); pr.amount = 1.0f; pr.bypass = true; c.setParams (pr); c.reset();
        Stereo in = music (fs, 2.0, -3.0);
        const auto out = run (c, in);
        const int lat = c.getLatency();
        bool exact = true;
        for (size_t i = (size_t) lat; i < in.l.size(); ++i)
            if (out.l[i] != in.l[i - (size_t) lat] || out.r[i] != in.r[i - (size_t) lat]) { exact = false; break; }
        check (exact, "BEFORE は ATSU 100% でも遅延をそろえた原音とビット一致");
    }
    {
        // 小さい音: ATSU 50% = +9dB、リミッターはかからない
        auto c = make (fs, ap (0.5f, styleClean));
        Stereo in { sine (fs, 1000, 0.03, 1.5), sine (fs, 1000, 0.03, 1.5) };
        const auto out = run (c, in);
        float pk = 0; for (size_t i = (size_t) (0.5 * fs); i < out.l.size(); ++i) pk = std::max (pk, std::abs (out.l[i]));
        check (std::abs (db (pk) - db (0.03) - 9.0) < 0.02, "ATSU 50% は +9dB(小さい音はそのまま持ち上がる)", fmt ("%+.3f dB", db (pk) - db (0.03)));
        c.resetMeters();
        auto in2 = in; run (c, in2);
        check (c.getLimiterGain() == 1.0f, "天井に届かない音ではリミッターが動かない");
    }

    // ---------------- 天井(トゥルーピーク) ----------------
    {
        bool allOk = true; double worst = -100;
        for (double rate : { 44100.0, 48000.0, 96000.0 })
            for (int st : { styleClean, styleSmooth, styleLoud })
                for (float ceil : { -1.0f, -0.1f, -3.0f })
                {
                    auto c = make (rate, ap (1.0f, st, ceil));
                    const auto out = run (c, music (rate, 3.0, -3.0, (unsigned) (st + 7)));
                    const double t = truePeakDb (out, (size_t) (0.3 * rate)) - ceil;
                    worst = std::max (worst, t);
                    if (t > 0.1) { allOk = false; std::printf ("   %.0fHz style%d ceil %.1f: %+.3f dB over\n", rate, st, ceil, t); }
                }
        check (allOk, "曲素材 + ATSU 100%: 3スタイル×天井3種×44.1/48/96kHz でトゥルーピークが天井 +0.1dB 以内", fmt ("最悪 %+.3f dB(天井比)", worst));
    }
    {
        // サンプル間ピークが出やすい fs/4・45度の正弦(サンプル値は 0.707 倍しか出ない)
        Stereo in { sine (fs, fs / 4, 1.0, 1.0, PI / 4), sine (fs, fs / 4, 1.0, 1.0, PI / 4) };
        auto c = make (fs, ap (0.6f, styleClean, -1.0f));
        const auto out = run (c, in);
        const double tpdb = truePeakDb (out, (size_t) (0.2 * fs));
        float sp = 0; for (size_t i = (size_t) (0.2 * fs); i < out.l.size(); ++i) sp = std::max (sp, std::abs (out.l[i]));
        check (tpdb <= -1.0 + 0.05, "fs/4・45度の正弦(サンプル間ピーク +3dB)でもトゥルーピーク −1dBTP 以下", fmt ("TP %.3f dBTP / サンプルピーク %.2f dBFS", tpdb, db (sp)));
    }
    {
        // 急な立ち上がり(無音 → 0dBFS + 18dB のドライブ)
        Stereo in { std::vector<float> ((size_t) fs, 0.0f), std::vector<float> ((size_t) fs, 0.0f) };
        std::mt19937 rng (3); std::uniform_real_distribution<float> u (-1, 1);
        for (size_t i = (size_t) (0.5 * fs); i < in.l.size(); ++i) { in.l[i] = u (rng); in.r[i] = u (rng); }
        auto c = make (fs, ap (1.0f, styleClean, -1.0f));
        const auto out = run (c, in);
        check (truePeakDb (out) <= -1.0 + 0.1, "無音から急に +18dB のノイズでも天井を超えない(先読み)", fmt ("%.3f dBTP", truePeakDb (out)));
    }

    // ---------------- 音圧 ----------------
    {
        Stereo in = music (fs, 6.0, -10.0);
        const float l0 = integrated (in, fs);
        float prev = -100; bool mono = true; float l100 = 0;
        std::string list;
        for (float a : { 0.0f, 0.25f, 0.5f, 0.75f, 1.0f })
        {
            auto c = make (fs, ap (a));
            const float L = integrated (run (c, in), fs);
            if (L < prev - 0.05f) mono = false;
            prev = L; l100 = L;
            list += fmt ("%.1f ", L);
        }
        check (mono, "ATSU を上げるほどラウドネスが上がる(単調)", list + "LUFS");
        check (l100 - l0 > 8.0f, "ATSU 100% で +8LU 以上", fmt ("%.1f → %.1f LUFS", l0, l100));
        float ls[3];
        for (int st = 0; st < 3; ++st) { auto c = make (fs, ap (1.0f, st)); ls[st] = integrated (run (c, in), fs); }
        check (ls[2] >= ls[1] - 0.05f && ls[1] >= ls[0] - 0.05f, "同じ ATSU なら LOUD ≥ SMOOTH ≥ CLEAN", fmt ("CLEAN %.2f / SMOOTH %.2f / LOUD %.2f", ls[0], ls[1], ls[2]));
    }
    {
        // ラウドネス計測の基準: 1kHz −20dBFS の正弦(両ch) = −20.0 LUFS
        Stereo in { sine (fs, 997, 0.1, 5.0), sine (fs, 997, 0.1, 5.0) };
        const float L = integrated (in, fs);
        check (std::abs (L + 20.0f) < 0.1f, "計測の基準: 997Hz −20dBFS ステレオ = −20.0 LUFS", fmt ("%.2f LUFS", L));
        auto c = make (fs, ap (0.0f));
        run (c, in);
        check (std::abs (c.getOutIntegrated() + 20.0f) < 0.1f, "プラグイン内の出力メーターも同じ値", fmt ("%.2f LUFS", c.getOutIntegrated()));
    }

    // ---------------- リリース ----------------
    {
        // 大きい音 1秒 → 小さい音。リリース 50ms と 300ms で戻りの速さが違う
        auto recover = [&] (float rel)
        {
            const size_t n = (size_t) (2.0 * fs);
            Stereo in { std::vector<float> (n), std::vector<float> (n) };
            for (size_t i = 0; i < n; ++i)
            {
                const float a = i < (size_t) fs ? 0.9f : 0.05f;
                in.l[i] = in.r[i] = a * (float) std::sin (2 * PI * 200 * (double) i / fs);
            }
            auto c = make (fs, ap (0.5f, styleClean, -1.0f, rel));
            const auto out = run (c, in, 64);
            // 小さい音の本来の大きさ(0.05 × +9dB)の −1dB まで戻るまでの時間
            const double want = 0.05 * std::pow (10.0, 9.0 / 20.0) * std::pow (10.0, -1.0 / 20.0);
            const size_t start = (size_t) fs + (size_t) c.getLatency();
            for (size_t i = start; i + 240 < n; i += 240)
            {
                float pk = 0; for (size_t k = i; k < i + 240; ++k) pk = std::max (pk, std::abs (out.l[k]));
                if (pk >= want) return (double) (i - start) / fs * 1000.0;
            }
            return 9999.0;
        };
        const double fast = recover (50.0f), slow = recover (300.0f);
        check (fast < 250 && slow > fast * 3 && slow < 1500, "リリース 50ms / 300ms で戻りの速さが変わる", fmt ("%.0f ms / %.0f ms(−1dB まで)", fast, slow));
    }

    // ---------------- 切替・MATCH ----------------
    {
        Stereo in = music (fs, 8.0, -10.0);
        auto c = make (fs, ap (1.0f));
        float maxJump = 0, prevL = 0;
        Stereo out = in;
        for (size_t i = 0; i < in.l.size(); i += 256)
        {
            const int n = (int) std::min ((size_t) 256, in.l.size() - i);
            auto p = c.getParams();
            const double t = (double) i / fs;
            p.bypass = std::fmod (t, 1.0) > 0.5;
            p.match = t > 4.0;
            c.setParams (p);
            c.process (&out.l[i], &out.r[i], n);
        }
        // 切替の瞬間の段差: 原音とかけた音の差よりずっと小さいか(10ms で滑らか)
        for (size_t i = (size_t) (0.1 * fs); i < out.l.size(); ++i)
        {
            maxJump = std::max (maxJump, std::abs (out.l[i] - prevL));
            prevL = out.l[i];
        }
        float natural = 0; for (size_t i = 1; i < out.l.size(); ++i) natural = std::max (natural, std::abs (in.l[i] - in.l[i - 1]) * 2.8f);
        check (maxJump < std::max (natural, 0.25f), "BEFORE/AFTER・MATCH の切替で段差(プチッ)がない", fmt ("最大の変化 %.3f / 素材の変化の目安 %.3f", maxJump, natural));
    }
    {
        Stereo in = music (fs, 8.0, -14.0);
        auto p = ap (1.0f); p.match = true;
        auto c = make (fs, p);
        const auto out = run (c, in);
        const float li = integrated (in, fs, (size_t) (4 * fs)), lo = integrated (out, fs, (size_t) (4 * fs));
        auto c2 = make (fs, ap (1.0f));
        const float lnm = integrated (run (c2, in), fs, (size_t) (4 * fs));
        check (std::abs (lo - li) < 1.0f, "MATCH ON: かけた音が原音と同じ大きさで聴ける(±1LU)",
               fmt ("原音 %.1f / MATCH %.1f / MATCH なし %.1f LUFS", li, lo, lnm));
        check (c.getMatchDb() < -6.0f, "MATCH の下げ幅を表示用に取得できる", fmt ("%.1f dB", c.getMatchDb()));
        check (c.getOutIntegrated() > li + 6.0f, "MATCH ON でもメーターは書き出される音(MATCH 前)を測る", fmt ("%.1f LUFS", c.getOutIntegrated()));
    }

    // ---------------- ステレオ幅 ----------------
    {
        Stereo in { sine (fs, 500, 0.1, 1.0), sine (fs, 700, 0.1, 1.0) };
        auto c0 = make (fs, ap (0.0f, styleSmooth, -1.0f, 80.0f, 0.0f));
        const auto o0 = run (c0, in);
        bool same = true; for (size_t i = 0; i < o0.l.size(); ++i) if (o0.l[i] != o0.r[i]) same = false;
        check (same, "WIDTH 0% で完全なモノ(L = R)");
        auto c2 = make (fs, ap (0.0f, styleSmooth, -1.0f, 80.0f, 2.0f));
        const auto o2 = run (c2, in);
        double sIn = 0, sOut = 0, mIn = 0, mOut = 0;
        const int lat = c2.getLatency();
        for (size_t i = (size_t) (0.2 * fs); i < in.l.size(); ++i)
        {
            const double si = 0.5 * (in.l[i - (size_t) lat] - in.r[i - (size_t) lat]), so = 0.5 * (o2.l[i] - o2.r[i]);
            const double mi = 0.5 * (in.l[i - (size_t) lat] + in.r[i - (size_t) lat]), mo = 0.5 * (o2.l[i] + o2.r[i]);
            sIn += si * si; sOut += so * so; mIn += mi * mi; mOut += mo * mo;
        }
        check (std::abs (10 * std::log10 (sOut / sIn) - 6.02) < 0.05 && std::abs (10 * std::log10 (mOut / mIn)) < 0.05,
               "WIDTH 200% でサイドだけ +6dB(センターはそのまま)", fmt ("S %+.2f dB / M %+.2f dB", 10 * std::log10 (sOut / sIn), 10 * std::log10 (mOut / mIn)));
    }

    // ---------------- ソフトクリップ ----------------
    {
        bool ok = true; float prev = -1;
        for (int st : { styleSmooth, styleLoud })
        {
            const auto sh = clipShapeFor (st);
            prev = -1;
            for (float x = 0; x < 20; x += 0.001f)
            {
                const float y = softClip (x, sh.kneeRatio, sh.topRatio);
                if (y < prev || y > sh.topRatio + 1e-6f) ok = false;
                prev = y;
            }
            const float e = 1e-3f;
            const float d = (softClip (sh.kneeRatio + e, sh.kneeRatio, sh.topRatio) - softClip (sh.kneeRatio - e, sh.kneeRatio, sh.topRatio)) / (2 * e);
            if (std::abs (d - 1.0f) > 0.01f) ok = false;
        }
        check (ok, "ソフトクリップは単調・上限を超えない・ひざで傾き 1(角がない)");
    }

    // ---------------- LUFS 自動合わせ ----------------
    {
        Stereo in = music (fs, 8.0, -16.0, 5);
        const auto r = findAmountForTarget (in.l, in.r, fs, ap (0.0f), -14.0f);
        auto c = make (fs, ap (r.amount));
        const float L = integrated (run (c, in), fs);
        check (r.reached && std::abs (L + 14.0f) < 0.5f, "自動合わせ: −14 LUFS になる ATSU を見つける", fmt ("ATSU %.1f%% → %.2f LUFS", r.amount * 100.0, L));
        const auto r16 = findAmountForTarget (in.l, in.r, fs, ap (0.0f), -16.0f);
        check (r16.reached && r16.amount < r.amount, "自動合わせ: −16 LUFS(Apple Music)は −14 より小さい ATSU", fmt ("ATSU %.1f%%", r16.amount * 100.0));
        const auto rHi = findAmountForTarget (in.l, in.r, fs, ap (0.0f, styleClean), -3.0f);
        check (! rHi.reached && rHi.amount == 1.0f, "届かない目標(−3 LUFS)は ATSU 100% で止めて届かないと返す", fmt ("最大 %.1f LUFS", rHi.lufs));
        const auto rLo = findAmountForTarget (in.l, in.r, fs, ap (0.0f), -40.0f);
        check (rLo.amount == 0.0f, "もともと目標より大きい素材は ATSU 0%", fmt ("%.1f LUFS", rLo.lufs));
        std::vector<float> z ((size_t) fs, 0.0f);
        const auto rz = findAmountForTarget (z, z, fs, ap (0.0f), -14.0f);
        check (rz.amount == 0.0f && ! rz.reached, "無音では何もしない");
    }

    // ---------------- 安定性 ----------------
    {
        Stereo in = music (fs, 2.0, -6.0);
        auto a = make (fs, ap (0.8f));
        auto b = make (fs, ap (0.8f));
        const auto o1 = run (a, in, 1), o512 = run (b, in, 512);
        bool same = true; for (size_t i = 0; i < in.l.size(); ++i) if (o1.l[i] != o512.l[i]) { same = false; break; }
        check (same, "ブロックサイズ 1 と 512 で結果が一致");
    }
    {
        // モノ入力(right = nullptr)は L=R のステレオ処理と同じ
        Stereo in = music (fs, 2.0, -6.0);
        in.r = in.l;
        auto a = make (fs, ap (0.8f)), b = make (fs, ap (0.8f));
        const auto st = run (a, in);
        std::vector<float> m = in.l;
        for (size_t i = 0; i < m.size(); i += 256) b.process (&m[i], nullptr, (int) std::min<size_t> (256, m.size() - i));
        double maxd = 0; for (size_t i = 0; i < m.size(); ++i) maxd = std::max (maxd, (double) std::abs (m[i] - st.l[i]));
        check (maxd < 1e-6, "モノ処理と L=R のステレオ処理が一致", fmt ("差 %.2e", maxd));
    }
    {
        auto c = make (fs, ap (1.0f, styleLoud));
        Stereo z { std::vector<float> ((size_t) fs, 0.0f), std::vector<float> ((size_t) fs, 0.0f) };
        const auto o = run (c, z);
        bool silent = true; for (float v : o.l) if (v != 0.0f) silent = false;
        check (silent, "無音は無音のまま");
    }
    {
        std::mt19937 rng (11);
        std::uniform_real_distribution<float> u (0, 1);
        bool finite = true; double worst = -100;
        for (int trial = 0; trial < 40; ++trial)
        {
            AtsuParams p = ap (u (rng), (int) (u (rng) * 2.99f), -3.0f + 3.0f * u (rng), 10.0f + 490.0f * u (rng), 2.0f * u (rng));
            p.bypass = false; p.match = u (rng) > 0.5f;
            const double rate = trial % 3 == 0 ? 44100.0 : (trial % 3 == 1 ? 48000.0 : 96000.0);
            auto c = make (rate, p);
            Stereo in = music (rate, 0.6, -20.0 + 26.0 * u (rng), (unsigned) trial);
            in.l[100] = std::numeric_limits<float>::quiet_NaN();
            in.r[200] = std::numeric_limits<float>::infinity();
            in.l[300] = 1e30f; in.r[301] = -1e30f; in.l[400] = 1e-40f;
            const auto o = run (c, in, 1 + trial * 37 % 700);
            for (size_t i = 0; i < o.l.size(); ++i) if (! std::isfinite (o.l[i]) || ! std::isfinite (o.r[i])) finite = false;
            if (! p.match)
            {
                float pk = 0; for (size_t i = 0; i < o.l.size(); ++i) pk = std::max (pk, std::max (std::abs (o.l[i]), std::abs (o.r[i])));
                worst = std::max (worst, db (pk) - p.ceilingDb);
            }
        }
        check (finite, "ランダムなパラメータ・NaN/Inf/1e30/極小値の入力で NaN/Inf なし");
        check (worst <= 0.0001, "ランダムなパラメータでもサンプルピークは天井以下", fmt ("最悪 %+.4f dB", worst));
    }
    {
        Stereo in = music (fs, 10.0, -6.0);
        auto c = make (fs, ap (0.8f));
        const auto t0 = std::chrono::steady_clock::now();
        run (c, in, 512);
        const double sec = std::chrono::duration<double> (std::chrono::steady_clock::now() - t0).count();
        check (10.0 / sec > 20.0, "48kHz ステレオで実時間の 20 倍速以上", fmt ("%.0f 倍速", 10.0 / sec));
    }

    std::printf ("\n%d passed, %d failed\n", passes, failures);
    return failures == 0 ? 0 : 1;
}
