// Atsu の DSP 本体(JUCE 非依存)
//   幅(M/S) → ドライブ(ATSU) → ソフトクリップ(スタイル) → トゥルーピーク先読みリミッター → 出力
//   BEFORE: 遅延をそろえた原音 / MATCH: かけた音を原音と同じラウドネスまで下げて聴き比べ
//   出力のラウドネス(ショートターム・インテグレーテッド)とトゥルーピークを常に計測
#pragma once

#include "Loudness.h"
#include <algorithm>
#include <cmath>
#include <vector>

namespace atsu
{
    enum Style { styleClean = 0, styleSmooth = 1, styleLoud = 2 };

    struct AtsuParams
    {
        float amount = 0.0f;       // ATSU 0..1(ドライブ 0..+18dB)
        float ceilingDb = -1.0f;   // 天井(dBTP)-3..0
        float releaseMs = 80.0f;   // リリース 10..500ms
        int style = styleSmooth;   // 0 CLEAN / 1 SMOOTH / 2 LOUD
        float width = 1.0f;        // ステレオ幅 0..2(1 = そのまま)
        bool bypass = false;       // BEFORE(原音)
        bool match = false;        // MATCH(同じ音量で聴き比べ)
    };

    constexpr float maxDriveDb = 18.0f;
    inline float driveDbFor (float amount) { return maxDriveDb * std::clamp (amount, 0.0f, 1.0f); }
    inline float dbToGain (float db) { return std::pow (10.0f, db / 20.0f); }

    // |x| <= knee は素通し、その上は tanh でなめらかに t へ近づける(knee で傾き 1 のまま接続)
    inline float softClip (float x, float knee, float t)
    {
        const float a = std::abs (x);
        if (a <= knee) return x;
        const float r = t - knee;
        const float y = knee + r * std::tanh ((a - knee) / r);
        return x < 0.0f ? -y : y;
    }

    // スタイルごとのクリップ(天井に対する倍率): CLEAN はクリップなし
    struct ClipShape { float kneeRatio, topRatio; };
    inline ClipShape clipShapeFor (int style)
    {
        switch (style)
        {
            case styleSmooth: return { 1.00f, 1.58f }; // 天井から上の +4dB 分をやわらかく丸め、残りはリミッター
            case styleLoud:   return { 0.71f, 1.12f }; // 天井 −3dB から丸め始め、+1dB で頭打ち(密度重視)
            default:          return { 0.0f, 0.0f };
        }
    }

    // 窓の最小値(単調キュー)
    class MinWindow
    {
    public:
        void prepare (int length)
        {
            len = std::max (1, length);
            vals.assign ((size_t) len + 1, 1.0f);
            idx.assign ((size_t) len + 1, 0);
            reset();
        }
        void reset() { head = tail = 0; t = 0; }
        float push (float v)
        {
            const int cap = (int) vals.size();
            while (tail != head && vals[(size_t) ((tail - 1 + cap) % cap)] >= v)
                tail = (tail - 1 + cap) % cap;
            vals[(size_t) tail] = v; idx[(size_t) tail] = t; tail = (tail + 1) % cap;
            while (idx[(size_t) head] <= t - len) head = (head + 1) % cap;
            ++t;
            return vals[(size_t) head];
        }
    private:
        std::vector<float> vals;
        std::vector<long long> idx;
        int len = 1, head = 0, tail = 0;
        long long t = 0;
    };

    // リミッター用の精密なトゥルーピーク検出(8倍・128 タップの Kaiser 窓 sinc)。
    // 規格どおりの 4倍・短いフィルタは高域の多い素材でサンプル間ピークを 1dB 前後低く見積もることがあるため、
    // 天井を守る側と出力のピーク表示はこちらを使う。push(x[n]) の値は x[n-half] と x[n-half+1] の間の最大。
    // 係数は [タップ][位相(8)] の並びにして、8 位相を同時に計算する(SIMD 化しやすい)。
    class PreciseTruePeak
    {
    public:
        static constexpr int half = 64;
        static constexpr int taps = 2 * half;
        static constexpr int lanes = 8;

        void prepare (double fs)
        {
            (void) fs; // 8 位相をまとめて計算するので、どのサンプルレートでも 8倍で見る(計算量は同じ)
            factor = lanes;
            coeffs.assign ((size_t) (taps * lanes), 0.0f);
            auto i0 = [] (double v) { double s = 1, t = 1; for (int k = 1; k < 40; ++k) { t *= (v / 2) / k; s += t * t; } return s; };
            const double beta = 9.0;
            for (int p = 1; p < factor; ++p)
            {
                double sum = 0.0;
                std::array<double, taps> c {};
                for (int j = 0; j < taps; ++j)
                {
                    // 出力時刻 = n - half + p/factor、入力 x[n-j] との距離
                    const double t = (double) j - half + (double) p / factor;
                    const double sinc = std::sin (kPi * t) / (kPi * t);
                    const double u = t / (half + 1.0);
                    const double w = std::abs (u) >= 1.0 ? 0.0 : i0 (beta * std::sqrt (1.0 - u * u)) / i0 (beta);
                    c[(size_t) j] = sinc * w;
                    sum += sinc * w;
                }
                for (int j = 0; j < taps; ++j) // 各位相の DC ゲインを 1 に
                    coeffs[(size_t) (j * lanes + p * (lanes / factor))] = (float) (c[(size_t) j] / sum);
            }
            reset();
        }
        void reset() { hist.fill (0.0f); pos = 0; }

        inline float push (float x)
        {
            pos = (pos + 1) % histSize;
            hist[(size_t) pos] = x;
            hist[(size_t) (pos + histSize)] = x; // 折り返しなしで読めるよう2周分持つ
            const float* h = &hist[(size_t) (pos + histSize)];
            float acc[lanes] = {};
            const float* c = coeffs.data();
            for (int j = 0; j < taps; ++j, c += lanes)
            {
                const float v = h[-j];
                for (int p = 0; p < lanes; ++p) acc[p] += c[p] * v;
            }
            float peak = std::abs (h[-half]);
            for (int p = 0; p < lanes; ++p) peak = std::max (peak, std::abs (acc[p]));
            return peak;
        }

    private:
        static constexpr int histSize = taps + 8;
        std::array<float, histSize * 2> hist {};
        int pos = 0, factor = 8;
        std::vector<float> coeffs;
    };

    class AtsuCore
    {
    public:
        static constexpr double lookaheadMs = 2.0;
        static constexpr int tpMargin = PreciseTruePeak::half; // トゥルーピーク検出の遅れ(補間の半分の長さ)

        void setParams (const AtsuParams& p) { params = p; }
        // 自動合わせの解析用: 表示だけに使う計測(入力のラウドネス・出力のトゥルーピーク)を省いて速くする
        void setAnalysisOnly (bool b) { analysisOnly = b; }
        const AtsuParams& getParams() const { return params; }

        void prepare (double sampleRate)
        {
            fs = sampleRate;
            W = std::max (1, (int) std::lround (fs * lookaheadMs / 1000.0));
            latency = W + tpMargin;
            minWin.prepare (W + tpMargin + 1);
            avgBuf.assign ((size_t) W, 1.0f);
            for (int c = 0; c < 2; ++c)
            {
                tp[c].prepare (fs);
                otp[c].prepare (fs);
                wet[c].assign ((size_t) latency + 1, 0.0f);
                dry[c].assign ((size_t) latency + 1, 0.0f);
            }
            inMeter.prepare (fs);
            outMeter.prepare (fs);
            reset();
        }

        void reset()
        {
            minWin.reset();
            std::fill (avgBuf.begin(), avgBuf.end(), 1.0f);
            avgSum = (double) W; avgPos = 0;
            relGain = 1.0f;
            for (int c = 0; c < 2; ++c)
            {
                tp[c].reset();
                otp[c].reset();
                std::fill (wet[c].begin(), wet[c].end(), 0.0f);
                std::fill (dry[c].begin(), dry[c].end(), 0.0f);
            }
            pos = 0;
            driveGain = dbToGain (driveDbFor (params.amount));
            bypassMix = params.bypass ? 1.0f : 0.0f;
            matchGain = 1.0f; matchTargetDb = 0.0f;
            inMeter.reset(); outMeter.reset(); outTp = 0.0f;
            resetMeters();
        }

        int getLatency() const { return latency; }

        // left/right は同じ長さ。right が nullptr ならモノ
        void process (float* left, float* right, int n)
        {
            const bool stereo = right != nullptr;
            const float ceil = dbToGain (params.ceilingDb);
            const float target = ceil;
            const auto shape = clipShapeFor (params.style);
            const float knee = shape.kneeRatio * ceil, top = shape.topRatio * ceil;
            const float driveTarget = dbToGain (driveDbFor (params.amount));
            const float driveCoef = 1.0f - std::exp (-1.0f / (float) (0.02 * fs));
            const float relCoef = 1.0f - std::exp (-1.0f / (float) (std::clamp (params.releaseMs, 1.0f, 2000.0f) * 0.001 * fs));
            const float xfCoef = 1.0f / (float) (0.01 * fs);
            const float width = std::clamp (params.width, 0.0f, 2.0f);
            const int L = latency + 1;

            for (int i = 0; i < n; ++i)
            {
                float xl = sanitize (left[i]);
                float xr = stereo ? sanitize (right[i]) : xl;
                const float dl = xl, dr = xr;

                if (stereo && std::abs (width - 1.0f) > 1e-6f)
                {
                    const float m = 0.5f * (xl + xr), s = 0.5f * (xl - xr) * width;
                    xl = m + s; xr = m - s;
                }

                driveGain += (driveTarget - driveGain) * driveCoef;
                xl *= driveGain; xr *= driveGain;

                if (params.style != styleClean)
                {
                    const float pl = std::abs (xl), pr = std::abs (xr);
                    xl = softClip (xl, knee, top); xr = softClip (xr, knee, top);
                    mClip = std::max (mClip, std::max (pl - std::abs (xl), pr - std::abs (xr)));
                }

                // 必要なゲイン(サンプル値とトゥルーピークの両方を天井以下に)
                float peak = std::max (std::abs (xl), std::abs (xr));
                peak = std::max (peak, tp[0].push (xl));
                if (stereo) peak = std::max (peak, tp[1].push (xr));
                const float need = peak > target ? target / peak : 1.0f;

                // 窓の最小値 → リリース → 移動平均(どの時点でも必要なゲインを超えない)
                const float m = minWin.push (need);
                relGain = std::min (m, relGain + (1.0f - relGain) * relCoef);
                avgSum += (double) relGain - (double) avgBuf[(size_t) avgPos];
                avgBuf[(size_t) avgPos] = relGain;
                avgPos = (avgPos + 1) % W;
                const float g = std::min (1.0f, (float) (avgSum / (double) W));

                // 遅延線
                wet[0][(size_t) pos] = xl; wet[1][(size_t) pos] = xr;
                dry[0][(size_t) pos] = dl; dry[1][(size_t) pos] = dr;
                const int rd = (pos + 1) % L; // latency サンプル前
                pos = (pos + 1) % L;

                float ol = wet[0][(size_t) rd] * g, or_ = wet[1][(size_t) rd] * g;
                const float bl = dry[0][(size_t) rd], br = dry[1][(size_t) rd];
                mGr = std::min (mGr, g);

                // 計測(出力 = MATCH 前のかけた音 / 入力 = 原音)
                const float* outCh[2] = { &ol, &or_ };
                outMeter.process (outCh, stereo ? 2 : 1, 1);
                if (! analysisOnly)
                {
                    const float* inCh[2] = { &bl, &br };
                    inMeter.process (inCh, stereo ? 2 : 1, 1);
                }
                mOutPeak = std::max (mOutPeak, std::max (std::abs (ol), std::abs (or_)));
                if (! analysisOnly)
                    outTp = std::max (outTp, std::max (otp[0].push (ol), stereo ? otp[1].push (or_) : 0.0f));
                mInPeak = std::max (mInPeak, std::max (std::abs (bl), std::abs (br)));

                // MATCH: かけた音を原音のショートタームに合わせて下げる(下げるだけ・ゆっくり)
                if (++matchCounter >= 64)
                {
                    matchCounter = 0;
                    const float li = inMeter.getShortTerm(), lo = outMeter.getShortTerm();
                    if (std::isfinite (li) && std::isfinite (lo) && li > -60.0f && lo > -60.0f)
                        matchTargetDb = std::clamp (li - lo, -30.0f, 0.0f);
                }
                const float mg = params.match ? dbToGain (matchTargetDb) : 1.0f;
                matchGain += (mg - matchGain) * (1.0f / (float) (0.05 * fs));
                ol *= matchGain; or_ *= matchGain;

                // BEFORE/AFTER(10ms クロスフェード)
                const float bt = params.bypass ? 1.0f : 0.0f;
                if (bypassMix < bt) bypassMix = std::min (bt, bypassMix + xfCoef);
                else if (bypassMix > bt) bypassMix = std::max (bt, bypassMix - xfCoef);
                if (bypassMix >= 1.0f) { ol = bl; or_ = br; }
                else if (bypassMix > 0.0f)
                {
                    ol += (bl - ol) * bypassMix;
                    or_ += (br - or_) * bypassMix;
                }

                left[i] = ol;
                if (stereo) right[i] = or_;
            }
        }

        // --- 表示用(resetMeters() からの最大・最小) ---
        void resetMeters() { mGr = 1.0f; mClip = 0.0f; mOutPeak = 0.0f; mInPeak = 0.0f; }
        float getLimiterGain() const { return mGr; }
        float getClipAmount() const { return mClip; }
        float getOutPeak() const { return mOutPeak; }
        float getInPeak() const { return mInPeak; }

        // --- ラウドネス ---
        float getOutShortTerm() const { return outMeter.getShortTerm(); }
        float getOutMomentary() const { return outMeter.getMomentary(); }
        float getOutIntegrated() const { return outMeter.getIntegrated(); }
        // 出力(MATCH 前)のトゥルーピークの最大(リミッターと同じ精密な検出)
        float getOutTruePeakDb() const { return gainToDb (outTp); }
        float getInShortTerm() const { return inMeter.getShortTerm(); }
        float getInIntegrated() const { return inMeter.getIntegrated(); }
        float getMatchDb() const { return matchTargetDb; }
        void resetLoudness() { inMeter.reset(); outMeter.reset(); outTp = 0.0f; for (auto& d : otp) d.reset(); }

    private:
        static float sanitize (float x) { return std::isfinite (x) ? std::clamp (x, -64.0f, 64.0f) : 0.0f; }

        AtsuParams params;
        double fs = 48000.0;
        int W = 96, latency = 160;
        MinWindow minWin;
        std::vector<float> avgBuf;
        double avgSum = 96.0;
        int avgPos = 0;
        float relGain = 1.0f;
        PreciseTruePeak tp[2], otp[2];
        float outTp = 0.0f;
        std::vector<float> wet[2], dry[2];
        int pos = 0;
        float driveGain = 1.0f, bypassMix = 0.0f, matchGain = 1.0f, matchTargetDb = 0.0f;
        int matchCounter = 0;
        bool analysisOnly = false;
        LoudnessCore inMeter, outMeter;
        float mGr = 1.0f, mClip = 0.0f, mOutPeak = 0.0f, mInPeak = 0.0f;
    };

    // ---------------------------------------------------------------------
    // LUFS 自動合わせ(Pro): 録っておいた入力を最初から処理し直して、出力のインテグレーテッドが
    // target になる ATSU を二分探索する。出力のラウドネスは ATSU に対して単調に増える。
    struct AutoResult { float amount; float lufs; bool reached; };

    inline float renderIntegrated (const std::vector<float>& l, const std::vector<float>& r, double fs, AtsuParams p)
    {
        p.bypass = false; p.match = false;
        AtsuCore c; c.setParams (p); c.setAnalysisOnly (true); c.prepare (fs);
        std::vector<float> bl (4096), br (4096);
        const bool stereo = ! r.empty();
        for (size_t i = 0; i < l.size(); i += bl.size())
        {
            const int n = (int) std::min (bl.size(), l.size() - i);
            std::copy (l.begin() + (long) i, l.begin() + (long) i + n, bl.begin());
            if (stereo) std::copy (r.begin() + (long) i, r.begin() + (long) i + n, br.begin());
            c.process (bl.data(), stereo ? br.data() : nullptr, n);
        }
        return c.getOutIntegrated();
    }

    inline AutoResult findAmountForTarget (const std::vector<float>& l, const std::vector<float>& r, double fs,
                                           AtsuParams base, float targetLufs, int iterations = 10)
    {
        base.amount = 1.0f;
        const float hiL = renderIntegrated (l, r, fs, base);
        if (! std::isfinite (hiL)) return { 0.0f, hiL, false };
        if (hiL <= targetLufs) return { 1.0f, hiL, false }; // 最大でも届かない
        base.amount = 0.0f;
        const float loL = renderIntegrated (l, r, fs, base);
        if (loL >= targetLufs) return { 0.0f, loL, loL - targetLufs < 0.5f }; // もともと大きい
        float lo = 0.0f, hi = 1.0f, best = 0.0f, bestL = loL;
        for (int it = 0; it < iterations; ++it)
        {
            const float mid = 0.5f * (lo + hi);
            base.amount = mid;
            const float m = renderIntegrated (l, r, fs, base);
            if (m < targetLufs) lo = mid; else hi = mid;
            if (std::abs (m - targetLufs) < std::abs (bestL - targetLufs)) { best = mid; bestL = m; }
        }
        return { best, bestL, std::abs (bestL - targetLufs) < 0.5f };
    }
}
