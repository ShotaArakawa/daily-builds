// JUCE不要のDSPユニットテスト。 cmake -DDRIFT_BUILD_PLUGIN=OFF でも動く。
#include "../Source/dsp/TapeDelayCore.h"

#include <cmath>
#include <cstdio>
#include <vector>

static int failures = 0;
#define CHECK(cond, msg) do { if (!(cond)) { std::printf ("FAIL: %s\n", msg); ++failures; } else { std::printf ("ok  : %s\n", msg); } } while (0)

static drift::TapeDelayParams cleanParams()
{
    drift::TapeDelayParams p;
    p.timeMs = 100.0f; p.feedback = 0.0f; p.mix = 1.0f;
    p.wow = 0.0f; p.flutter = 0.0f; p.drive = 0.0f;
    p.toneHz = 18000.0f; p.lowCutHz = 20.0f; p.pingPong = false; p.width = 1.0f;
    return p;
}

static int argmaxAbs (const std::vector<float>& v, int from)
{
    int best = from; float bv = 0.0f;
    for (int i = from; i < (int) v.size(); ++i)
        if (std::fabs (v[(size_t) i]) > bv) { bv = std::fabs (v[(size_t) i]); best = i; }
    return best;
}

int main()
{
    const double sr = 48000.0;

    // 1) インパルスがディレイタイムどおりの位置に出る
    {
        drift::TapeDelayCore d; d.prepare (sr); d.setParams (cleanParams());
        std::vector<float> L (9600, 0.0f), R (9600, 0.0f);
        L[0] = R[0] = 1.0f;
        d.process (L.data(), R.data(), (int) L.size());
        const int peak = argmaxAbs (L, 10);
        CHECK (std::abs (peak - 4800) <= 2, "100ms のエコーが 4800 サンプル付近に出る");
    }

    // 2) ピンポン: 1回目は左、2回目は右
    {
        auto p = cleanParams(); p.pingPong = true; p.feedback = 0.8f;
        drift::TapeDelayCore d; d.prepare (sr); d.setParams (p);
        std::vector<float> L (12000, 0.0f), R (12000, 0.0f);
        L[0] = R[0] = 1.0f;
        d.process (L.data(), R.data(), (int) L.size());
        const float firstL = std::fabs (L[4800]), firstR = std::fabs (R[4800]);
        const float secL = std::fabs (L[9600]), secR = std::fabs (R[9600]);
        CHECK (firstL > 0.3f && firstR < 0.05f, "ピンポン1回目は左に出る");
        CHECK (secR > 0.1f && secL < 0.05f, "ピンポン2回目は右に出る");
    }

    // 3) 最大フィードバック+最大ドライブでも発散・NaNにならない
    {
        drift::TapeDelayParams p; p.timeMs = 20.0f; p.feedback = 0.95f; p.drive = 1.0f;
        p.wow = 1.0f; p.flutter = 1.0f; p.mix = 1.0f;
        drift::TapeDelayCore d; d.prepare (sr); d.setParams (p);
        std::vector<float> L ((size_t) sr * 5), R ((size_t) sr * 5);
        for (size_t i = 0; i < L.size(); ++i) L[i] = R[i] = (float) std::sin (i * 0.05) * 0.9f;
        d.process (L.data(), R.data(), (int) L.size());
        bool finite = true; float peak = 0.0f;
        for (size_t i = 0; i < L.size(); ++i)
        {
            if (! std::isfinite (L[i]) || ! std::isfinite (R[i])) finite = false;
            peak = std::max (peak, std::max (std::fabs (L[i]), std::fabs (R[i])));
        }
        CHECK (finite, "NaN/Inf が出ない");
        CHECK (peak < 3.0f, "出力ピークが 3.0 未満に収まる");
    }

    // 4) フィードバックで減衰していく
    {
        auto p = cleanParams(); p.feedback = 0.5f;
        drift::TapeDelayCore d; d.prepare (sr); d.setParams (p);
        std::vector<float> L (4800 * 4 + 10, 0.0f), R (L.size(), 0.0f);
        L[0] = R[0] = 1.0f;
        d.process (L.data(), R.data(), (int) L.size());
        const float e1 = std::fabs (L[4800]), e2 = std::fabs (L[9600]), e3 = std::fabs (L[14400]);
        CHECK (e1 > e2 && e2 > e3 && e3 > 0.0f, "エコーが回数ごとに減衰する");
    }

    // 5) mix=0 なら原音のみ
    {
        auto p = cleanParams(); p.mix = 0.0f;
        drift::TapeDelayCore d; d.prepare (sr); d.setParams (p);
        std::vector<float> L (100, 0.25f), R (100, 0.25f);
        d.process (L.data(), R.data(), (int) L.size());
        CHECK (std::fabs (L[50] - 0.25f) < 1e-6f, "mix=0 で原音がそのまま出る");
    }

    // 6) テンポ同期の計算
    CHECK (std::fabs (drift::TapeDelayCore::syncedTimeMs (120.0, 1.0) - 500.0f) < 0.01f, "120BPM 四分音符 = 500ms");
    CHECK (std::fabs (drift::TapeDelayCore::syncedTimeMs (120.0, 0.75) - 375.0f) < 0.01f, "120BPM 付点八分 = 375ms");

    std::printf (failures == 0 ? "\nALL PASSED\n" : "\n%d FAILED\n", failures);
    return failures == 0 ? 0 : 1;
}
