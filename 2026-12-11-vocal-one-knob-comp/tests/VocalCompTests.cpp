// JUCE 不要の DSP ユニットテスト。 cmake -DMAEVOX_BUILD_PLUGIN=OFF でも動く。
#include "../Source/dsp/VocalCompCore.h"

#include <chrono>
#include <cmath>
#include <cstdio>
#include <random>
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

static float peakOf (const std::vector<float>& v, int from = 0)
{
    float p = 0; for (size_t i = (size_t) from; i < v.size(); ++i) p = std::max (p, std::abs (v[i])); return p;
}

static float db (float x) { return 20.0f * std::log10 (std::max (x, 1.0e-12f)); }

// L=R のバッファを処理して L を返す(ブロック長 256 で分割)
static std::vector<float> run (const maevox::VocalCompParams& p, std::vector<float> in, maevox::VocalCompCore* out = nullptr)
{
    maevox::VocalCompCore core; core.prepare (sr); core.setParams (p);
    auto L = in, R = in;
    for (int i = 0; i < (int) L.size(); i += 256)
        core.process (L.data() + i, R.data() + i, std::min (256, (int) L.size() - i));
    if (out) *out = core;
    return L;
}

// 声っぽいテスト信号: 基音 + 倍音、音節ごとに音量が大きく変わる
static std::vector<float> fakeVocal (int n, unsigned seed = 7)
{
    std::mt19937 rng (seed);
    std::uniform_real_distribution<float> u (0.0f, 1.0f);
    std::vector<float> v ((size_t) n);
    double ph = 0; float env = 0, envTarget = 0.3f; int nextSyl = 0;
    for (int i = 0; i < n; ++i)
    {
        if (i >= nextSyl) { envTarget = 0.05f + 0.6f * u (rng); nextSyl = i + (int) (sr * (0.12 + 0.2 * u (rng))); }
        env += (envTarget - env) * 0.002f;
        ph += 2.0 * pi * 220.0 / sr;
        const float s = (float) (std::sin (ph) + 0.5 * std::sin (2 * ph) + 0.25 * std::sin (3 * ph) + 0.1 * std::sin (8 * ph));
        v[(size_t) i] = env * s * 0.6f;
    }
    return v;
}

int main()
{
    using maevox::VocalCompParams;
    const int N = (int) sr * 2;

    // 1. Amount=0 は原音のまま
    {
        VocalCompParams p; p.amount = 0.0f;
        auto in = fakeVocal (N);
        auto out = run (p, in);
        float err = 0; for (int i = 0; i < N; ++i) err = std::max (err, std::abs (out[(size_t) i] - in[(size_t) i]));
        std::printf ("      Amount=0 最大誤差 %.2e\n", err);
        CHECK (err < 1.0e-5f, "Amount=0 で原音と一致");
    }

    // 2. Mix=0 は原音のまま
    {
        VocalCompParams p; p.amount = 1.0f; p.mix = 0.0f;
        auto in = fakeVocal (N);
        auto out = run (p, in);
        float err = 0; for (int i = 0; i < N; ++i) err = std::max (err, std::abs (out[(size_t) i] - in[(size_t) i]));
        CHECK (err < 1.0e-6f, "Mix=0 で原音と一致");
    }

    // 3. 静的カーブ: スレッショルド下は 0、十分上はレシオどおり
    {
        auto c = maevox::curveFor (0.6f);
        CHECK (maevox::staticReductionDb (c.thresholdDb - 10.0f, c) == 0.0f, "スレッショルドより十分下では圧縮しない");
        const float over = 20.0f;
        const float gr = maevox::staticReductionDb (c.thresholdDb + over, c);
        const float expect = over * (1.0f - 1.0f / c.ratio);
        CHECK (std::abs (gr - expect) < 1.0e-3f, "ニーの外ではレシオどおりに圧縮");
        // ニーの中で連続
        float prev = 0; bool mono = true, cont = true;
        for (float l = c.thresholdDb - 10; l < c.thresholdDb + 10; l += 0.01f)
        {
            float g = maevox::staticReductionDb (l, c);
            if (g < prev - 1e-6f) mono = false;
            if (g - prev > 0.02f) cont = false;
            prev = g;
        }
        CHECK (mono && cont, "ソフトニーは単調・連続");
    }

    // 4. Amount を上げるほど圧縮が深くなる(-10dBFS 入力)
    {
        float prev = -1; bool ok = true;
        for (float a = 0.0f; a <= 1.0001f; a += 0.1f)
        {
            VocalCompParams p; p.amount = a;
            maevox::VocalCompCore core;
            run (p, sine (1000, 0.316f, N / 2), &core);
            const float gr = core.getReductionDb();
            if (gr < prev - 0.01f) ok = false;
            prev = gr;
        }
        std::printf ("      Amount=1 で -10dBFS の GR %.1f dB\n", prev);
        CHECK (ok && prev > 10.0f, "Amount に対して GR が単調に増える");
    }

    // 5. 音量差が縮まる(大小の音節)
    {
        const int seg = (int) sr / 2;
        std::vector<float> in;
        for (int k = 0; k < 8; ++k) { auto s = sine (440, (k % 2) ? 0.5f : 0.063f, seg); in.insert (in.end(), s.begin(), s.end()); }
        VocalCompParams p; p.amount = 0.7f;
        auto out = run (p, in);
        const float inDiff  = db (rms (in, 6 * seg + seg / 2, 7 * seg)) - db (rms (in, 7 * seg + seg / 2, 8 * seg));
        const float outDiff = db (rms (out, 6 * seg + seg / 2, 7 * seg)) - db (rms (out, 7 * seg + seg / 2, 8 * seg));
        std::printf ("      大小の差 %.1f dB → %.1f dB\n", std::abs (inDiff), std::abs (outDiff));
        CHECK (std::abs (outDiff) < std::abs (inDiff) - 6.0f, "大小の音量差が 6dB 以上縮まる");
    }

    // 6. 自動メイクアップ: 一定レベルの声なら音量はほぼ変わらない
    {
        VocalCompParams p; p.amount = 0.8f;
        auto in = sine (1000, 0.25f, N * 2);
        maevox::VocalCompCore core;
        auto out = run (p, in, &core);
        const float d = db (rms (out, N + N / 2)) - db (rms (in, N + N / 2));
        std::printf ("      GR %.1f dB / メイクアップ %.1f dB / 音量差 %+.2f dB\n", core.getReductionDb(), core.getMakeupDb(), d);
        CHECK (core.getReductionDb() > 6.0f, "-12dBFS で 6dB 以上圧縮している");
        CHECK (std::abs (d) < 1.5f, "自動メイクアップで音量差 ±1.5dB 以内");
    }

    // 7. 小さい声は持ち上がる(前に出る)
    {
        const int seg = (int) sr;
        std::vector<float> in;
        for (int k = 0; k < 6; ++k) { auto s = sine (500, (k % 2) ? 0.5f : 0.05f, seg); in.insert (in.end(), s.begin(), s.end()); }
        VocalCompParams p; p.amount = 0.8f;
        auto out = run (p, in);
        const float lift = db (rms (out, 4 * seg + seg / 4, 5 * seg - seg / 4)) - db (rms (in, 4 * seg + seg / 4, 5 * seg - seg / 4));
        std::printf ("      小さい区間の持ち上がり %+.1f dB\n", lift);
        CHECK (lift > 3.0f, "大きい声の直後の小さい声が 3dB 以上持ち上がる");
    }

    // 8. 明るさ: 小音量(圧縮なし)で 8kHz が 500Hz より持ち上がる
    {
        VocalCompParams p; p.amount = 1.0f;
        auto lo = run (p, sine (500, 0.01f, N));
        auto hi = run (p, sine (8000, 0.01f, N));
        const float gLo = db (rms (lo, N / 2)) - db (0.01f / std::sqrt (2.0f));
        const float gHi = db (rms (hi, N / 2)) - db (0.01f / std::sqrt (2.0f));
        std::printf ("      500Hz %+.2f dB / 8kHz %+.2f dB\n", gLo, gHi);
        CHECK (gHi - gLo > 3.0f && gHi - gLo < 5.0f, "Amount=1 で高域が約 +4dB");
        CHECK (std::abs (gLo) < 0.5f, "500Hz はほぼそのまま");
    }

    // 9. サイドチェーン HPF: 50Hz の吹かれでは 1kHz より潰れにくい
    {
        VocalCompParams p; p.amount = 0.8f;
        maevox::VocalCompCore a, b;
        run (p, sine (50, 0.5f, N / 2), &a);
        run (p, sine (1000, 0.5f, N / 2), &b);
        std::printf ("      GR 50Hz %.1f dB / 1kHz %.1f dB\n", a.getReductionDb(), b.getReductionDb());
        CHECK (a.getReductionDb() < b.getReductionDb() - 6.0f, "低域ではゲインリダクションが 6dB 以上少ない");
    }

    // 10. アタックが速いほど早く圧縮が効く
    {
        auto timeTo = [&] (float atk)
        {
            VocalCompParams p; p.amount = 0.8f; p.attackMs = atk;
            maevox::VocalCompCore core; core.prepare (sr); core.setParams (p);
            auto s = sine (1000, 0.5f, N / 4);
            float target = 0; { maevox::VocalCompCore c2; run (p, s, &c2); target = c2.getReductionDb(); }
            for (int i = 0; i < (int) s.size(); ++i)
            {
                float x = s[(size_t) i], y = x;
                core.process (&x, &y, 1);
                if (core.getReductionDb() > 0.9f * target) return i;
            }
            return (int) s.size();
        };
        const int fast = timeTo (1.0f), slow = timeTo (30.0f);
        std::printf ("      90%% 到達 1ms: %.1fms / 30ms: %.1fms\n", fast * 1000.0 / sr, slow * 1000.0 / sr);
        CHECK (fast < slow / 5, "アタック 1ms は 30ms より十分速い");
    }

    // 11. リリース: 音が止んだあと GR が戻る、長いほどゆっくり
    {
        auto after = [&] (float rel)
        {
            VocalCompParams p; p.amount = 0.8f; p.releaseMs = rel;
            std::vector<float> in = sine (1000, 0.5f, N / 2);
            in.resize ((size_t) (N / 2 + (int) (sr * 0.2)), 0.0f);
            maevox::VocalCompCore core; run (p, in, &core);
            return core.getReductionDb();
        };
        const float shortRel = after (50.0f), longRel = after (600.0f);
        std::printf ("      無音 200ms 後の GR: rel 50ms %.2f dB / 600ms %.2f dB\n", shortRel, longRel);
        CHECK (shortRel < 0.5f && longRel > shortRel + 3.0f, "リリースどおりに戻る");
    }

    // 12. リミッター: 出力が ceiling を超えない
    {
        VocalCompParams p; p.amount = 0.6f; p.outputDb = 12.0f; p.limiter = true; p.ceilingDb = -1.0f;
        auto in = fakeVocal (N);
        for (int i = 0; i < N; i += 4801) in[(size_t) i] = (i / 4801 % 2) ? 0.99f : -0.99f; // 突発ピーク
        auto out = run (p, in);
        const float pk = peakOf (out);
        std::printf ("      リミッター後のピーク %.3f dBFS\n", db (pk));
        CHECK (pk <= maevox::dbToGain (-1.0f) + 1.0e-5f, "リミッター ON でピークが -1dBFS 以下");
        p.limiter = false;
        CHECK (peakOf (run (p, in)) > 1.0f, "リミッター OFF では超える(テストの前提確認)");
    }

    // 13. 無音・巨大入力・NaN なし
    {
        VocalCompParams p; p.amount = 1.0f;
        std::vector<float> in ((size_t) N, 0.0f);
        for (int i = N / 2; i < N / 2 + 1000; ++i) in[(size_t) i] = 50.0f;
        auto out = run (p, in);
        bool finite = true; for (float x : out) if (! std::isfinite (x)) finite = false;
        CHECK (finite, "無音・+34dB 入力でも NaN/Inf なし");
        CHECK (peakOf (out, N / 2 + 1000 + (int) sr / 2) < 1.0e-6f, "入力が止まれば無音に戻る");
    }

    // 14. パラメータの急変でもプチッとしない
    {
        maevox::VocalCompCore core; core.prepare (sr);
        auto in = sine (200, 0.3f, N);
        float maxStep = 0, prevOut = 0;
        for (int i = 0; i < N; i += 256)
        {
            VocalCompParams p; p.amount = ((i / 256) % 20 < 10) ? 0.0f : 1.0f; p.mix = ((i / 256) % 30 < 15) ? 1.0f : 0.2f;
            p.outputDb = ((i / 256) % 14 < 7) ? -6.0f : 6.0f;
            core.setParams (p);
            std::vector<float> L (in.begin() + i, in.begin() + std::min (N, i + 256)), R = L;
            core.process (L.data(), R.data(), (int) L.size());
            for (float x : L) { maxStep = std::max (maxStep, std::abs (x - prevOut)); prevOut = x; }
        }
        // 200Hz・振幅0.3 のサイン自体の最大変化量は約 0.008。+6dB とメイクアップで数倍までは許容
        std::printf ("      最大サンプル間変化 %.4f\n", maxStep);
        CHECK (maxStep < 0.08f, "Amount/Mix/Output を急に動かしても段差なし");
    }

    // 15. モノラル(r = nullptr)とステレオ L が一致
    {
        VocalCompParams p; p.amount = 0.7f;
        auto in = fakeVocal (N / 2);
        auto stereo = run (p, in);
        maevox::VocalCompCore core; core.prepare (sr); core.setParams (p);
        auto mono = in;
        for (int i = 0; i < (int) mono.size(); i += 256) core.process (mono.data() + i, nullptr, std::min (256, (int) mono.size() - i));
        float err = 0; for (size_t i = 0; i < mono.size(); ++i) err = std::max (err, std::abs (mono[i] - stereo[i]));
        CHECK (err < 1.0e-6f, "モノラル処理がステレオの L と一致");
    }

    // 16. 44.1k / 96k でも同じように効く
    {
        bool ok = true;
        for (double rate : { 44100.0, 96000.0 })
        {
            maevox::VocalCompCore core; core.prepare (rate);
            VocalCompParams p; p.amount = 0.8f; core.setParams (p);
            const int n = (int) rate;
            std::vector<float> L ((size_t) n), R;
            for (int i = 0; i < n; ++i) L[(size_t) i] = 0.25f * (float) std::sin (2 * pi * 1000 * i / rate);
            R = L; core.process (L.data(), R.data(), n);
            const float gr = core.getReductionDb();
            std::printf ("      %.0fHz: GR %.1f dB\n", rate, gr);
            if (gr < 6.0f || gr > 20.0f) ok = false;
        }
        CHECK (ok, "サンプルレートが違っても同程度の GR");
    }

    // 17. CPU 負荷
    {
        VocalCompParams p; p.amount = 0.7f; p.limiter = true;
        maevox::VocalCompCore core; core.prepare (sr); core.setParams (p);
        auto L = fakeVocal ((int) sr * 10), R = L;
        const auto t0 = std::chrono::steady_clock::now();
        for (int i = 0; i < (int) L.size(); i += 256) core.process (L.data() + i, R.data() + i, 256);
        const double sec = std::chrono::duration<double> (std::chrono::steady_clock::now() - t0).count();
        std::printf ("      ステレオ 10秒の処理に %.1f ms(CPU 約 %.2f%%)\n", sec * 1000, sec / 10.0 * 100);
        CHECK (sec < 0.5, "10秒ぶんを 0.5 秒未満で処理(CPU 5% 未満)");
    }

    std::printf ("\n%s (%d 件失敗)\n", failures == 0 ? "ALL PASSED" : "FAILED", failures);
    return failures == 0 ? 0 : 1;
}
