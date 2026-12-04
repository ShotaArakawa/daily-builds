// JUCE不要のDSPユニットテスト。 cmake -DPW_BUILD_PLUGIN=OFF でも動く。
#include "../Source/dsp/SynthCore.h"

#include <chrono>
#include <cmath>
#include <cstdio>
#include <vector>

using namespace pocketwave;

static int failures = 0;
#define CHECK(cond, msg) do { if (!(cond)) { std::printf ("FAIL: %s\n", msg); ++failures; } else { std::printf ("ok  : %s\n", msg); } } while (0)

static constexpr double sr = 48000.0;

struct Render { std::vector<float> L, R; };

static Render render (SynthCore& s, int n)
{
    Render r { std::vector<float> ((size_t) n), std::vector<float> ((size_t) n) };
    for (int i = 0; i < n; i += 512)
    {
        const int m = std::min (512, n - i);
        s.process (r.L.data() + i, r.R.data() + i, m);
    }
    return r;
}

// Goertzel で特定周波数の振幅(正規化)
static double magAt (const std::vector<float>& x, int from, double hz)
{
    const int n = (int) x.size() - from;
    const double w = 2.0 * kPi * hz / sr, c = 2.0 * std::cos (w);
    double s1 = 0, s2 = 0;
    for (int i = 0; i < n; ++i)
    {
        // Hann 窓
        const double win = 0.5 - 0.5 * std::cos (2.0 * kPi * i / (n - 1));
        const double s0 = x[(size_t) (from + i)] * win + c * s1 - s2;
        s2 = s1; s1 = s0;
    }
    return std::sqrt (s1 * s1 + s2 * s2 - c * s1 * s2) / (n * 0.25);
}

static double db (double r) { return 20.0 * std::log10 (std::max (r, 1.0e-12)); }

static float peakAbs (const std::vector<float>& x, int from = 0, int to = -1)
{
    float p = 0; if (to < 0) to = (int) x.size();
    for (int i = from; i < to; ++i) p = std::max (p, std::abs (x[(size_t) i]));
    return p;
}

static SynthParams plain()
{
    SynthParams p;
    p.cutoff = 20000.0f; p.resonance = 0.0f; p.keyTrack = 0.0f; p.filterEnv = 0.0f;
    p.ampEnv = { 0.001f, 0.1f, 1.0f, 0.1f };
    p.velocity = 0.0f; p.gainDb = 0.0f;
    return p;
}

int main()
{
    // 0) テーブル生成時間
    {
        const auto t0 = std::chrono::steady_clock::now();
        const auto& wt = Wavetables::get();
        const double ms = std::chrono::duration<double, std::milli> (std::chrono::steady_clock::now() - t0).count();
        std::printf ("      wavetable generation = %.0f ms\n", ms);
        CHECK (ms < 2000.0, "ウェーブテーブル生成が2秒未満");
        bool finite = true; float peak = 0;
        for (int b = 0; b < Wavetables::numBanks; ++b)
            for (int f = 0; f < Wavetables::numFrames; ++f)
                for (int l = 0; l < Wavetables::numLevels; ++l)
                    for (int i = 0; i <= Wavetables::tableSize; ++i)
                    {
                        const float v = wt.table (b, f, l)[i];
                        finite = finite && std::isfinite (v);
                        peak = std::max (peak, std::abs (v));
                    }
        std::printf ("      max table peak = %.3f\n", peak);
        CHECK (finite && peak < 1.5f, "全テーブルが有限値でピークが妥当");
    }

    // 1) ピッチ: A4 = 440Hz(ゼロクロスで計測)
    {
        SynthCore s; s.prepare (sr);
        auto p = plain(); p.position = 0.0f; s.setParams (p);   // Classic 先頭 = サイン
        s.noteOn (69, 1.0f);
        auto r = render (s, 48000);
        int first = -1, last = -1, count = 0;
        for (int i = 4800; i < 48000; ++i)
            if (r.L[(size_t) i - 1] < 0.0f && r.L[(size_t) i] >= 0.0f)
            { if (first < 0) first = i; last = i; ++count; }
        const double hz = (count - 1) * sr / (last - first);
        std::printf ("      A4 measured = %.3f Hz\n", hz);
        CHECK (std::abs (hz - 440.0) < 0.2, "ノート69が440Hzで鳴る");

        // サインフレームは2倍音がほぼ無い
        const double h1 = magAt (r.L, 4800, 440.0), h2 = magAt (r.L, 4800, 880.0);
        std::printf ("      sine frame: H2 = %.1f dB rel H1\n", db (h2 / h1));
        CHECK (db (h2 / h1) < -60.0, "Position=0 (Classic) は純粋なサイン");
    }

    // 2) ミップマップ: 高音ノコギリでもエイリアスが出ない
    {
        SynthCore s; s.prepare (sr);
        auto p = plain(); p.position = 0.5f; s.setParams (p);   // Classic 中央 = ノコギリ
        s.noteOn (111, 1.0f);                                   // 約 4978 Hz
        auto r = render (s, 48000);
        const double f0 = 440.0 * std::pow (2.0, (111 - 69) / 12.0);
        const double fund = magAt (r.L, 4800, f0);
        // ナイキストを超える倍音が素朴な実装なら折り返す周波数を計算して、そこが無音か調べる
        double worst = -200.0;
        for (int h = 2; h <= 20; ++h)
        {
            const double raw = f0 * h;
            double alias = std::fmod (raw, sr);
            if (alias > sr * 0.5) alias = sr - alias;
            if (raw <= sr * 0.5) continue;                   // 正規の倍音は除外
            if (std::abs (std::fmod (alias, f0)) < 30.0 || std::abs (std::fmod (alias, f0) - f0) < 30.0) continue;
            worst = std::max (worst, db (magAt (r.L, 4800, alias) / fund));
        }
        std::printf ("      f0=%.0f Hz saw: worst alias = %.1f dB\n", f0, worst);
        CHECK (worst < -70.0, "高音ノコギリでエイリアスが -70dB 未満");
        CHECK (Wavetables::harmonicsForLevel (Wavetables::levelFor (f0, sr)) * f0 <= sr * 0.5, "選ばれたミップ段の最高倍音がナイキスト以下");
    }

    // 3) 無音時は完全に0
    {
        SynthCore s; s.prepare (sr); s.setParams (plain());
        auto r = render (s, 4800);
        CHECK (peakAbs (r.L) == 0.0f && peakAbs (r.R) == 0.0f, "ノートなしで出力は完全に0");
    }

    // 4) リリース後にボイスが解放され無音に戻る
    {
        SynthCore s; s.prepare (sr);
        auto p = plain(); p.ampEnv.release = 0.2f; s.setParams (p);
        s.noteOn (60, 1.0f);
        render (s, 4800);
        s.noteOff (60);
        auto r = render (s, 24000);                         // 0.5秒(release 0.2秒の2.5倍)
        CHECK (s.activeVoices() == 0, "リリース後にボイスが解放される");
        CHECK (peakAbs (r.L, 20000) == 0.0f, "リリース後は無音");
        CHECK (peakAbs (r.L, 0, 480) > 0.05f, "ノートオフ直後はまだ鳴っている(リリース)");
    }

    // 5) ポリフォニー8・ボイススティール
    {
        SynthCore s; s.prepare (sr); s.setParams (plain());
        for (int n = 0; n < 10; ++n) s.noteOn (48 + n, 0.8f);
        render (s, 480);
        CHECK (s.activeVoices() == 8, "同時発音は最大8");
        s.noteOn (50, 0.8f);                                 // 鳴っている音の再トリガーで増えない
        CHECK (s.activeVoices() == 8, "同じノートは再トリガー(ボイスを増やさない)");
    }

    // 6) フィルタ: カットオフ 500Hz で 4kHz 付近の倍音が大きく減る
    {
        auto measure = [] (float cutoff)
        {
            SynthCore s; s.prepare (sr);
            auto p = plain(); p.position = 0.5f; p.cutoff = cutoff; s.setParams (p);
            s.noteOn (45, 1.0f);                             // 110Hz
            auto r = render (s, 24000);
            return std::make_pair (magAt (r.L, 4800, 110.0), magAt (r.L, 4800, 110.0 * 36));
        };
        const auto open = measure (20000.0f), closed = measure (500.0f);
        const double cut = db (closed.second / open.second), fundChange = db (closed.first / open.first);
        std::printf ("      cutoff 500Hz: 3960Hz %.1f dB, fundamental %.1f dB\n", cut, fundChange);
        CHECK (cut < -30.0, "ローパスで高い倍音が -30dB 以上減る");
        CHECK (std::abs (fundChange) < 1.5, "基音はほぼそのまま");
    }

    // 7) ユニゾン: ステレオに広がる・音量が暴れない
    {
        SynthCore s; s.prepare (sr);
        auto p = plain(); p.position = 0.5f; p.unison = 4; p.detune = 0.3f; p.spread = 1.0f; s.setParams (p);
        s.noteOn (57, 1.0f);
        auto r = render (s, 48000);
        double diff = 0, sum = 0;
        for (int i = 4800; i < 48000; ++i) { diff += std::abs (r.L[(size_t) i] - r.R[(size_t) i]); sum += std::abs (r.L[(size_t) i]); }
        std::printf ("      unison4: L/R diff ratio = %.2f, peak = %.2f\n", diff / sum, peakAbs (r.L));
        CHECK (diff / sum > 0.2, "ユニゾン+スプレッドで L/R が異なる");
        CHECK (peakAbs (r.L) < 1.0f, "ユニゾン4でもクリップしない");
    }

    // 8) LFO で Position が動く(フレームが変わる)
    {
        SynthCore s; s.prepare (sr);
        auto p = plain(); p.position = 0.5f; p.lfoDepth = 1.0f; p.lfoRate = 5.0f; s.setParams (p);
        s.noteOn (60, 1.0f);
        float mn = 1.0f, mx = 0.0f;
        std::vector<float> L (480), R (480);
        for (int i = 0; i < 100; ++i) { s.process (L.data(), R.data(), 480); mn = std::min (mn, s.getCurrentPosition()); mx = std::max (mx, s.getCurrentPosition()); }
        std::printf ("      LFO position range = %.2f .. %.2f\n", mn, mx);
        CHECK (mx - mn > 0.8f, "LFO Depth=1 で Position がほぼ全域を動く");
    }

    // 9) 全バンク・極端な設定で NaN/発散なし
    {
        bool ok = true; float worst = 0;
        for (int b = 0; b < Wavetables::numBanks; ++b)
        {
            SynthCore s; s.prepare (sr);
            auto p = plain(); p.bank = b; p.resonance = 1.0f; p.cutoff = 15000.0f; p.filterEnv = 1.0f;
            p.unison = 4; p.detune = 1.0f; p.sub = 1.0f; p.lfoDepth = 1.0f; p.lfoRate = 20.0f; p.gainDb = 0.0f;
            s.setParams (p);
            for (int n = 0; n < 8; ++n) s.noteOn (24 + n * 12, 1.0f);
            s.setPitchBend (2.0f);
            auto r = render (s, 48000);
            for (float v : r.L) ok = ok && std::isfinite (v);
            worst = std::max (worst, peakAbs (r.L));
        }
        std::printf ("      extreme settings peak = %.2f\n", worst);
        CHECK (ok && worst < 20.0f, "全バンク・最大設定でも NaN/発散なし");
    }

    // 10) グライド: ノートが徐々に移る
    {
        SynthCore s; s.prepare (sr);
        auto p = plain(); p.glide = 0.2f; s.setParams (p);
        s.noteOn (57, 1.0f); render (s, 4800);
        s.noteOff (57); s.noteOn (69, 1.0f);
        auto r = render (s, 4800);                            // 最初の100ms のゼロクロス
        int cnt = 0;
        for (int i = 1; i < 4800; ++i) if (r.L[(size_t) i - 1] < 0 && r.L[(size_t) i] >= 0) ++cnt;
        const double hz = cnt / 0.1;
        std::printf ("      glide: first 100ms avg = %.0f Hz (220→440)\n", hz);
        CHECK (hz > 240.0 && hz < 420.0, "グライドON で途中の音程を通る");
    }

    // 11) 負荷: 8ボイス×ユニゾン4 のリアルタイム比
    {
        SynthCore s; s.prepare (sr);
        auto p = plain(); p.unison = 4; p.lfoDepth = 0.5f; p.cutoff = 3000.0f; p.filterEnv = 0.5f; p.sub = 0.5f;
        p.ampEnv.sustain = 1.0f; s.setParams (p);
        for (int n = 0; n < 8; ++n) s.noteOn (48 + n * 3, 0.8f);
        const int seconds = 10;
        const auto t0 = std::chrono::steady_clock::now();
        render (s, (int) sr * seconds);
        const double el = std::chrono::duration<double> (std::chrono::steady_clock::now() - t0).count();
        std::printf ("      8 voices x unison4: %.1f%% of one core (%.3fs for %ds audio)\n", el / seconds * 100.0, el, seconds);
        CHECK (el / seconds < 0.25, "8ボイス×ユニゾン4 で1コアの25%未満");
    }

    std::printf ("\n%s (%d failure%s)\n", failures == 0 ? "ALL PASSED" : "FAILED", failures, failures == 1 ? "" : "s");
    return failures == 0 ? 0 : 1;
}
