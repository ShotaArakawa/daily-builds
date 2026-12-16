// WingVox DSP テスト(JUCE 不要)
#include "../Source/dsp/DoublerCore.h"
#include <algorithm>
#include <chrono>
#include <cstdio>
#include <functional>
#include <string>
#include <vector>

using namespace wingvox;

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

struct Stereo { std::vector<float> l, r; };

// 入力信号 gen(i) をモノ(L=R)で流す
static Stereo run (DoublerCore& core, int n, const std::function<float(int)>& gen, int block = 256)
{
    Stereo s; s.l.resize ((size_t) n); s.r.resize ((size_t) n);
    for (int i = 0; i < n; ++i) s.l[(size_t) i] = s.r[(size_t) i] = gen (i);
    for (int i = 0; i < n; i += block)
        core.process (s.l.data() + i, s.r.data() + i, std::min (block, n - i));
    return s;
}

static double rms (const std::vector<float>& x, size_t from = 0)
{
    double a = 0; for (size_t i = from; i < x.size(); ++i) a += (double) x[i] * x[i];
    return std::sqrt (a / (double) std::max<size_t> (1, x.size() - from));
}
static double db (double v) { return 20.0 * std::log10 (std::max (v, 1e-12)); }

// 正のゼロクロスの時刻(線形補間)
static std::vector<double> zeroCrossings (const std::vector<float>& x, size_t from)
{
    std::vector<double> z;
    for (size_t i = from + 1; i < x.size(); ++i)
        if (x[i - 1] < 0.0f && x[i] >= 0.0f)
            z.push_back ((double) (i - 1) + (double) (-x[i - 1]) / (double) (x[i] - x[i - 1]));
    return z;
}

static double correlation (const Stereo& s, size_t from)
{
    double ll = 0, rr = 0, lr = 0;
    for (size_t i = from; i < s.l.size(); ++i) { ll += s.l[i] * s.l[i]; rr += s.r[i] * s.r[i]; lr += s.l[i] * s.r[i]; }
    return lr / std::sqrt (ll * rr + 1e-30);
}

// 声っぽい信号: 基本 f0 の倍音列+ゆっくりした音量変化
static float voiceLike (int i, double sr, double f0 = 220.0)
{
    const double t = i / sr;
    double v = 0;
    for (int h = 1; h <= 8; ++h) v += std::sin (2 * kPi * f0 * h * t + h * 0.7) / h;
    return (float) (0.25 * v * (0.7 + 0.3 * std::sin (2 * kPi * 1.3 * t)));
}

// 声の帯域くらいのノイズ(決定的)。相関の測定は周期信号だとディレイと周期が干渉するのでこちらで
static std::vector<float> noiseSig;
static float noiseLike (int i)
{
    if (noiseSig.empty())
    {
        uint32_t st = 7; float lp = 0, hp = 0, prev = 0;
        noiseSig.resize (48000 * 8);
        for (auto& v : noiseSig)
        {
            st = st * 1664525u + 1013904223u;
            const float w = (float) ((st >> 8) / 16777216.0 * 2.0 - 1.0);
            lp += 0.25f * (w - lp);            // 〜2kHz の低域通過
            hp = 0.98f * (hp + lp - prev); prev = lp; // 〜150Hz の高域通過
            v = 0.5f * hp;
        }
    }
    return noiseSig[(size_t) i % noiseSig.size()];
}

int main()
{
    const double sr = 48000.0;

    // 1) amount=0 → 原音そのまま
    {
        DoublerCore c; c.prepare (sr);
        DoublerParams p; p.amount = 0.0f; c.setParams (p); c.reset();
        auto s = run (c, (int) sr, [&] (int i) { return voiceLike (i, sr); });
        double err = 0;
        for (int i = 0; i < (int) sr; ++i)
            err = std::max (err, (double) std::abs (s.l[(size_t) i] - voiceLike (i, sr)) + std::abs (s.r[(size_t) i] - voiceLike (i, sr)));
        check (err < 1e-6, "AMOUNT=0 で原音と一致", fmt ("最大誤差 %.2e", err));
    }

    // 2) モノ入力が左右に広がる(相関が下がる)/ 逆相にはならない
    for (float a : { 0.3f, 0.6f, 1.0f })
    {
        DoublerCore c; c.prepare (sr);
        DoublerParams p; p.amount = a; c.setParams (p); c.reset();
        auto s = run (c, (int) (sr * 4), [&] (int i) { return noiseLike (i); });
        const double corr = correlation (s, (size_t) sr);
        check (corr < 0.97 && corr > 0.2, fmt ("モノ入力が広がる AMOUNT=%.0f%%", a * 100), fmt ("L/R 相関 %.3f", corr));
    }
    // 広がりは AMOUNT に対して単調
    {
        double prev = 1.1; bool mono = true; std::string d;
        for (float a : { 0.1f, 0.3f, 0.5f, 0.7f, 0.9f })
        {
            DoublerCore c; c.prepare (sr);
            DoublerParams p; p.amount = a; c.setParams (p); c.reset();
            auto s = run (c, (int) (sr * 4), [&] (int i) { return noiseLike (i); });
            const double corr = correlation (s, (size_t) sr);
            mono = mono && corr < prev; prev = corr; d += fmt ("%.2f ", corr);
        }
        check (mono, "AMOUNT を上げるほど広がる(相関が単調に下がる)", d);
    }

    // 3) モノ互換: モノにまとめても特定の周波数が大きく消えない
    {
        DoublerCore c; c.prepare (sr);
        DoublerParams p; p.amount = 0.8f; c.setParams (p);
        double worst = 100, worstF = 0;
        for (double f = 150; f < 6000; f *= 1.17)
        {
            c.reset();
            auto s = run (c, (int) (sr * 3), [&] (int i) { return (float) (0.3 * std::sin (2 * kPi * f * i / sr)); });
            std::vector<float> m (s.l.size());
            for (size_t i = 0; i < m.size(); ++i) m[i] = 0.5f * (s.l[i] + s.r[i]);
            const double rel = db (rms (m, (size_t) sr) / (0.3 / std::sqrt (2.0)));
            if (rel < worst) { worst = rel; worstF = f; }
        }
        check (worst > -3.0, "モノにまとめても 150Hz〜6kHz で大きな打ち消しがない", fmt ("最も下がる帯域 %.0fHz で %.2fdB", worstF, worst));
    }
    // モノ互換チェックボタン: L=R
    {
        DoublerCore c; c.prepare (sr);
        DoublerParams p; p.amount = 0.8f; p.monoCheck = true; c.setParams (p); c.reset();
        auto s = run (c, (int) sr, [&] (int i) { return voiceLike (i, sr); });
        double d = 0; for (size_t i = 0; i < s.l.size(); ++i) d = std::max (d, (double) std::abs (s.l[i] - s.r[i]));
        check (d == 0.0, "MONO チェックで L=R になる");
        // 相関メーターは MONO の前の値(広がっていることがわかる)
        check (c.getCorrelation() < 0.97, "MONO 中も相関メーターは広がりを表示", fmt ("%.3f", c.getCorrelation()));
    }

    // 4) ピッチ揺れの大きさ(ダブルだけを取り出して瞬時周波数を測る)
    {
        DoublerCore c; c.prepare (sr);
        DoublerParams p; p.amount = 1.0f; p.dry = 0.0f; p.spread = 1.0f; p.lowCutHz = 20.0f; c.setParams (p); c.reset();
        const double f = 440.0;
        auto s = run (c, (int) (sr * 20), [&] (int i) { return (float) (0.5 * std::sin (2 * kPi * f * i / sr)); });
        auto z = zeroCrossings (s.l, (size_t) sr);
        double maxC = 0, sum2 = 0, sumC = 0; int n = 0;
        // 10 周期ごとの平均周波数で見る
        for (size_t i = 10; i < z.size(); i += 10)
        {
            const double fi = 10.0 * sr / (z[i] - z[i - 10]);
            const double cents = 1200.0 * std::log2 (fi / f);
            maxC = std::max (maxC, std::abs (cents)); sum2 += cents * cents; sumC += cents; ++n;
        }
        const double rmsC = std::sqrt (sum2 / n), meanC = sumC / n;
        check (rmsC > 2.0 && maxC < 30.0, "AMOUNT=100% のピッチ揺れが自然な範囲(数〜十数セント)",
               fmt ("RMS %.1f cent / 最大 %.1f cent", rmsC, maxC));
        check (std::abs (meanC) < 1.0, "揺れの平均はほぼ 0(音程がずれない)", fmt ("平均 %.2f cent", meanC));
    }
    // 弱いときは揺れも小さい
    {
        auto rmsCents = [&] (float a)
        {
            DoublerCore c; c.prepare (sr);
            DoublerParams p; p.amount = a; p.dry = 0.0f; p.spread = 1.0f; p.lowCutHz = 20.0f; c.setParams (p); c.reset();
            auto s = run (c, (int) (sr * 20), [&] (int i) { return (float) (0.5 * std::sin (2 * kPi * 440.0 * i / sr)); });
            auto z = zeroCrossings (s.l, (size_t) sr);
            double s2 = 0; int n = 0;
            for (size_t i = 10; i < z.size(); i += 10)
            { const double c2 = 1200.0 * std::log2 (10.0 * sr / (z[i] - z[i - 10]) / 440.0); s2 += c2 * c2; ++n; }
            return std::sqrt (s2 / n);
        };
        const double lo = rmsCents (0.2f), hi = rmsCents (1.0f);
        check (lo < hi * 0.6, "AMOUNT が小さいと揺れも小さい", fmt ("20%%: %.1f cent / 100%%: %.1f cent", lo, hi));
    }

    // 5) ダブルの遅れ時間(インパルス)
    for (double rate : { 44100.0, 48000.0, 96000.0 })
    {
        DoublerCore c; c.prepare (rate);
        DoublerParams p; p.amount = 0.5f; p.dry = 0.0f; p.spread = 1.0f; p.lowCutHz = 20.0f; c.setParams (p); c.reset();
        auto s = run (c, (int) (rate * 0.1), [&] (int i) { return i == 0 ? 1.0f : 0.0f; });
        size_t pk = 0; for (size_t i = 0; i < s.l.size(); ++i) if (std::abs (s.l[i]) > std::abs (s.l[pk])) pk = i;
        const double ms = pk * 1000.0 / rate;
        const auto m = macroFor (0.5f);
        const double expect = kVoiceSpecs[0].baseMs * m.timeScale;
        check (std::abs (ms - expect) <= m.depthMs + 0.2, fmt ("ダブルの遅れ %.0fHz", rate),
               fmt ("%.2f ms(設計 %.1f ± %.1f ms)", ms, expect, m.depthMs));
    }
    // ドライは遅延なし(レイテンシ 0)
    {
        DoublerCore c; c.prepare (sr);
        DoublerParams p; p.amount = 1.0f; c.setParams (p); c.reset();
        auto s = run (c, 2000, [&] (int i) { return i == 0 ? 1.0f : 0.0f; });
        check (std::abs (s.l[0] - 1.0f) < 1e-6 && std::abs (s.r[0] - 1.0f) < 1e-6, "原音は遅れない(レイテンシ 0)");
    }

    // 6) ローカット
    {
        auto wetLevel = [&] (double f, float cut)
        {
            DoublerCore c; c.prepare (sr);
            DoublerParams p; p.amount = 0.7f; p.dry = 0.0f; p.lowCutHz = cut; c.setParams (p); c.reset();
            auto s = run (c, (int) (sr * 2), [&] (int i) { return (float) (0.5 * std::sin (2 * kPi * f * i / sr)); });
            return db (rms (s.l, (size_t) sr / 2) + rms (s.r, (size_t) sr / 2));
        };
        const double l50 = wetLevel (50, 150), l1k = wetLevel (1000, 150);
        check (l1k - l50 > 15.0, "ローカット 150Hz: ダブルの 50Hz が 1kHz より 15dB 以上小さい", fmt ("差 %.1f dB", l1k - l50));
        const double a300 = wetLevel (200, 400), b300 = wetLevel (200, 60);
        check (b300 - a300 > 6.0, "ローカットを上げると低域のダブルが減る", fmt ("200Hz: 60Hz設定 → 400Hz設定で %.1f dB", a300 - b300));
    }

    // 7) 声部数を変えても音量がほぼ同じ
    {
        double lv[3]; int idx = 0; std::string d;
        for (int nv : { 2, 4, 6 })
        {
            DoublerCore c; c.prepare (sr);
            DoublerParams p; p.amount = 0.7f; p.voices = nv; c.setParams (p); c.reset();
            auto s = run (c, (int) (sr * 4), [&] (int i) { return voiceLike (i, sr); });
            lv[idx++] = db (rms (s.l, (size_t) sr) + rms (s.r, (size_t) sr));
            d += fmt ("%g声部 %.2fdB  ", nv, lv[idx - 1]);
        }
        const double spread = std::max ({ lv[0], lv[1], lv[2] }) - std::min ({ lv[0], lv[1], lv[2] });
        check (spread < 1.5, "声部数 2/4/6 で音量差 1.5dB 以内", d);
    }

    // 8) ピッチシフト(ハモり・オクターブ)
    for (int semis : { 12, -12, 4, 7 })
    {
        DoublerCore c; c.prepare (sr);
        DoublerParams p; p.amount = 0.6f; p.dry = 0.0f; p.spread = 1.0f; p.shiftSemis = semis; p.lowCutHz = 20.0f;
        c.setParams (p); c.reset();
        const double f = 220.0;
        auto s = run (c, (int) (sr * 6), [&] (int i) { return (float) (0.5 * std::sin (2 * kPi * f * i / sr)); });
        const double expect = f * std::pow (2.0, semis / 12.0);
        // 1周期ごとの周波数を測り、その最頻値(5 cent 刻みのヒストグラム)を音程とみなす。
        // 2タップ式のピッチシフトは粒の切り替え(20ms ごと)で位相が飛ぶため、長い区間の平均や
        // スペクトルのピークでは 25Hz 間隔の線に寄ってしまう。聴こえる音程は粒の中の周波数。
        auto z = zeroCrossings (s.l, (size_t) sr);
        std::vector<int> hist (481, 0);
        for (size_t i = 1; i < z.size(); ++i)
        {
            const double c2 = 1200.0 * std::log2 (sr / (z[i] - z[i - 1]) / expect);
            const int bin = (int) std::lround (c2 / 5.0) + 240;
            if (bin >= 0 && bin < (int) hist.size()) hist[(size_t) bin]++;
        }
        const int modeBin = (int) (std::max_element (hist.begin(), hist.end()) - hist.begin());
        const double fm = expect * std::pow (2.0, (modeBin - 240) * 5.0 / 1200.0);
        const double cents = 1200.0 * std::log2 (fm / expect);
        check (std::abs (cents) <= 20.0, fmt ("SHIFT %+.0f 半音", semis), fmt ("最頻 %.1f Hz(期待 %.1f Hz, 誤差 %.0f cent)", fm, expect, cents));
    }

    // 9) 安全性
    {
        DoublerCore c; c.prepare (sr);
        DoublerParams p; p.amount = 0.5f; c.setParams (p); c.reset();
        auto s = run (c, (int) sr, [] (int) { return 0.0f; });
        check (rms (s.l) == 0.0 && rms (s.r) == 0.0, "無音 → 無音");
        DoublerParams q; q.amount = 1.0f; q.voices = 6; q.shiftSemis = -12; q.outputDb = 12.0f; c.setParams (q);
        auto t = run (c, (int) sr, [&] (int i) { return (i % 97 < 48 ? 50.0f : -50.0f); });
        bool finite = true; for (size_t i = 0; i < t.l.size(); ++i) finite = finite && std::isfinite (t.l[i]) && std::isfinite (t.r[i]);
        check (finite, "+34dB の矩形波・全パラメータ最大でも NaN/Inf なし");
    }
    // パラメータを急に変えても段差(クリック)が出ない
    {
        DoublerCore c; c.prepare (sr);
        DoublerParams p; p.amount = 0.0f; c.setParams (p); c.reset();
        const int n = (int) sr;
        std::vector<float> l ((size_t) n), r ((size_t) n);
        for (int i = 0; i < n; ++i) l[(size_t) i] = r[(size_t) i] = (float) (0.5 * std::sin (2 * kPi * 300.0 * i / sr));
        for (int i = 0; i < n; i += 256)
        {
            DoublerParams q = p;
            q.amount = ((i / 256) % 20) < 10 ? 0.0f : 1.0f;
            q.outputDb = ((i / 256) % 14) < 7 ? -6.0f : 6.0f;
            q.voices = ((i / 256) % 6) < 3 ? 2 : 6;
            c.setParams (q);
            c.process (l.data() + i, r.data() + i, std::min (256, n - i));
        }
        double maxStep = 0;
        for (int i = 1; i < n; ++i) maxStep = std::max (maxStep, (double) std::abs (l[(size_t) i] - l[(size_t) i - 1]));
        // 300Hz・振幅0.5 の正弦の 1 サンプルの最大変化は約 0.02。出力最大 +6dB+ダブルで 3 倍程度まで許容
        check (maxStep < 0.12, "パラメータ急変で段差なし", fmt ("最大変化 %.4f / サンプル", maxStep));
    }
    // 決定的(reset で同じ出力)
    {
        DoublerCore c; c.prepare (sr);
        DoublerParams p; p.amount = 0.8f; p.voices = 4; c.setParams (p); c.reset();
        auto a = run (c, 20000, [&] (int i) { return voiceLike (i, sr); });
        c.reset();
        auto b = run (c, 20000, [&] (int i) { return voiceLike (i, sr); });
        check (a.l == b.l && a.r == b.r, "reset 後は同じ出力(オフラインの書き出しが毎回同じ)");
    }
    // ブロックサイズに依存しない
    {
        DoublerCore c; c.prepare (sr);
        DoublerParams p; p.amount = 0.8f; c.setParams (p); c.reset();
        auto a = run (c, 20000, [&] (int i) { return voiceLike (i, sr); }, 64);
        c.reset();
        auto b = run (c, 20000, [&] (int i) { return voiceLike (i, sr); }, 1000);
        double d = 0; for (size_t i = 0; i < a.l.size(); ++i) d = std::max (d, (double) std::abs (a.l[i] - b.l[i]));
        check (d < 1e-6, "ブロックサイズ 64 / 1000 で同じ出力", fmt ("最大差 %.2e", d));
    }
    // ステレオ入力: 左だけの音は左に残る(ドライは素通し)
    {
        DoublerCore c; c.prepare (sr);
        DoublerParams p; p.amount = 0.5f; c.setParams (p); c.reset();
        const int n = (int) sr;
        std::vector<float> l ((size_t) n), r ((size_t) n, 0.0f);
        for (int i = 0; i < n; ++i) l[(size_t) i] = voiceLike (i, sr);
        c.process (l.data(), r.data(), n);
        check (rms (l, (size_t) sr / 2) > rms (r, (size_t) sr / 2) * 2.0, "ステレオ入力の定位を保つ(左だけの音は左に残る)",
               fmt ("L %.1f dB / R %.1f dB", db (rms (l, (size_t) sr / 2)), db (rms (r, (size_t) sr / 2))));
    }

    // 10) 負荷
    {
        DoublerCore c; c.prepare (sr);
        DoublerParams p; p.amount = 0.8f; p.voices = 6; p.shiftSemis = 4; c.setParams (p); c.reset();
        const int n = (int) (sr * 10);
        std::vector<float> l ((size_t) n), r ((size_t) n);
        for (int i = 0; i < n; ++i) l[(size_t) i] = r[(size_t) i] = voiceLike (i, sr);
        const auto t0 = std::chrono::steady_clock::now();
        for (int i = 0; i < n; i += 512) c.process (l.data() + i, r.data() + i, std::min (512, n - i));
        const double ms = std::chrono::duration<double, std::milli> (std::chrono::steady_clock::now() - t0).count();
        check (ms < 1000.0, "負荷(6声部+ピッチシフト, ステレオ 10秒)", fmt ("%.0f ms(CPU 約 %.2f%%)", ms, ms / 100.0));
    }

    std::printf ("\n%d passed, %d failed\n", passes, failures);
    return failures == 0 ? 0 : 1;
}
