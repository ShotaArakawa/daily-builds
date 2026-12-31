// Atsu のラウドネス計測部(LoudNavi の LoudnessCore と同じもの・JUCE 非依存)
// ITU-R BS.1770-4 / EBU R128 / EBU Tech 3341・3342 に沿ったラウドネス計測:
//   - K 特性フィルタ(ハイシェルフ + RLB ハイパス、任意のサンプルレートで係数を計算)
//   - モーメンタリ(400ms)/ ショートターム(3s)/ インテグレーテッド(絶対ゲート -70 LUFS + 相対ゲート -10 LU)
//   - ラウドネスレンジ LRA(ショートターム値、相対ゲート -20 LU、10〜95 パーセンタイル)
//   - トゥルーピーク(4倍オーバーサンプリング、窓付き sinc のポリフェーズ補間)
// 音声そのものは一切変更しない(メーターなので素通し)。
#pragma once

#include <algorithm>
#include <array>
#include <cmath>
#include <cstdint>
#include <limits>
#include <vector>

namespace atsu
{
    constexpr double kPi = 3.14159265358979323846;
    constexpr float kNegInf = -std::numeric_limits<float>::infinity();

    inline double energyToLufs (double e) { return e > 0.0 ? -0.691 + 10.0 * std::log10 (e) : -std::numeric_limits<double>::infinity(); }
    inline double lufsToEnergy (double l) { return std::pow (10.0, (l + 0.691) / 10.0); }
    inline float gainToDb (double g)      { return g > 0.0 ? (float) (20.0 * std::log10 (g)) : kNegInf; }

    // ---------------------------------------------------------------------
    struct Biquad
    {
        double b0 = 1, b1 = 0, b2 = 0, a1 = 0, a2 = 0;
        double z1 = 0, z2 = 0;
        inline double process (double x)
        {
            const double y = b0 * x + z1;
            z1 = b1 * x - a1 * y + z2;
            z2 = b2 * x - a2 * y;
            return y;
        }
        void reset() { z1 = z2 = 0; }
    };

    // BS.1770 の K 特性。48kHz の規格値を任意のサンプルレートへ双一次変換し直したもの
    inline void kWeighting (double fs, Biquad& shelf, Biquad& hpf)
    {
        {
            const double f0 = 1681.974450955533, G = 3.999843853973347, Q = 0.7071752369554196;
            const double K = std::tan (kPi * f0 / fs);
            const double Vh = std::pow (10.0, G / 20.0);
            const double Vb = std::pow (Vh, 0.4996667741545416);
            const double a0 = 1.0 + K / Q + K * K;
            shelf.b0 = (Vh + Vb * K / Q + K * K) / a0;
            shelf.b1 = 2.0 * (K * K - Vh) / a0;
            shelf.b2 = (Vh - Vb * K / Q + K * K) / a0;
            shelf.a1 = 2.0 * (K * K - 1.0) / a0;
            shelf.a2 = (1.0 - K / Q + K * K) / a0;
        }
        {
            const double f0 = 38.13547087602444, Q = 0.5003270373238773;
            const double K = std::tan (kPi * f0 / fs);
            const double a0 = 1.0 + K / Q + K * K;
            hpf.b0 = 1.0; hpf.b1 = -2.0; hpf.b2 = 1.0;
            hpf.a1 = 2.0 * (K * K - 1.0) / a0;
            hpf.a2 = (1.0 - K / Q + K * K) / a0;
        }
        shelf.reset(); hpf.reset();
    }

    // ---------------------------------------------------------------------
    // ブロックのラウドネスを 0.1 LU 刻みで数えるヒストグラム(-70〜+30 LUFS)。
    // 各ビンにエネルギーの合計も持つので、平均はビンの丸めなしで求まる。
    // メモリは固定なので、何時間計測しても増えない。
    class LoudnessHistogram
    {
    public:
        static constexpr double lo = -70.0, step = 0.1;
        static constexpr int numBins = 1000;

        void reset() { count.fill (0); energy.fill (0.0); total = 0; totalEnergy = 0.0; }

        void add (double e)
        {
            const double l = energyToLufs (e);
            if (! (l > lo)) return; // 絶対ゲート -70 LUFS
            const int i = std::clamp ((int) ((l - lo) / step), 0, numBins - 1);
            ++count[(size_t) i]; energy[(size_t) i] += e;
            ++total; totalEnergy += e;
        }

        uint64_t size() const { return total; }

        // 相対ゲート(平均 + relGate LU)を超えるビンの範囲 [first, numBins)
        int firstBinAboveRelativeGate (double relGate) const
        {
            if (total == 0) return numBins;
            const double gate = energyToLufs (totalEnergy / (double) total) + relGate;
            for (int i = 0; i < numBins; ++i)
                if (lo + (i + 0.5) * step > gate) return i;
            return numBins;
        }

        // インテグレーテッド(BS.1770: 相対ゲート -10 LU)
        double integrated() const
        {
            const int first = firstBinAboveRelativeGate (-10.0);
            double e = 0.0; uint64_t n = 0;
            for (int i = first; i < numBins; ++i) { e += energy[(size_t) i]; n += count[(size_t) i]; }
            return n > 0 ? energyToLufs (e / (double) n) : -std::numeric_limits<double>::infinity();
        }

        // LRA(EBU Tech 3342: 相対ゲート -20 LU、10〜95 パーセンタイル)
        double loudnessRange() const
        {
            const int first = firstBinAboveRelativeGate (-20.0);
            uint64_t n = 0;
            for (int i = first; i < numBins; ++i) n += count[(size_t) i];
            if (n < 2) return 0.0;
            auto percentile = [&] (double p)
            {
                const double target = p * (double) (n - 1);
                uint64_t c = 0;
                for (int i = first; i < numBins; ++i)
                {
                    c += count[(size_t) i];
                    if ((double) c > target) return lo + (i + 0.5) * step;
                }
                return lo + (numBins - 0.5) * step;
            };
            return std::max (0.0, percentile (0.95) - percentile (0.10));
        }

    private:
        std::array<uint32_t, numBins> count {};
        std::array<double, numBins> energy {};
        uint64_t total = 0;
        double totalEnergy = 0.0;
    };

    // ---------------------------------------------------------------------
    // トゥルーピーク用のオーバーサンプラ(1チャンネル分)
    class TruePeakDetector
    {
    public:
        static constexpr int tapsPerPhase = 16;

        void prepare (double fs)
        {
            factor = fs < 88200.0 ? 4 : (fs < 176400.0 ? 2 : 1);
            coeffs.assign ((size_t) (factor * tapsPerPhase), 0.0f);
            const double half = tapsPerPhase / 2.0;
            for (int p = 0; p < factor; ++p)
            {
                double sum = 0.0;
                for (int j = 0; j < tapsPerPhase; ++j)
                {
                    // 出力時刻 = n - half + p/factor、入力 x[n-j] との距離
                    const double t = (double) j - half + (double) p / factor;
                    const double sinc = std::abs (t) < 1e-12 ? 1.0 : std::sin (kPi * t) / (kPi * t);
                    const double u = t / (half + 1.0); // -1..1 の窓(Blackman)
                    const double w = std::abs (u) >= 1.0 ? 0.0
                                   : 0.42 + 0.5 * std::cos (kPi * u) + 0.08 * std::cos (2.0 * kPi * u);
                    coeffs[(size_t) (p * tapsPerPhase + j)] = (float) (sinc * w);
                    sum += sinc * w;
                }
                for (int j = 0; j < tapsPerPhase; ++j) // 各位相の DC ゲインを 1 に
                    coeffs[(size_t) (p * tapsPerPhase + j)] = (float) (coeffs[(size_t) (p * tapsPerPhase + j)] / sum);
            }
            reset();
        }

        void reset() { hist.fill (0.0f); pos = 0; }

        // 1サンプル入れて、その区間の補間値の絶対値の最大を返す
        inline float push (float x)
        {
            pos = (pos + 1) & (histSize - 1);
            hist[(size_t) pos] = x;
            float peak = 0.0f;
            for (int p = 0; p < factor; ++p)
            {
                const float* c = coeffs.data() + p * tapsPerPhase;
                float acc = 0.0f;
                for (int j = 0; j < tapsPerPhase; ++j)
                    acc += c[j] * hist[(size_t) ((pos - j) & (histSize - 1))];
                peak = std::max (peak, std::abs (acc));
            }
            return peak;
        }

        int getFactor() const { return factor; }

    private:
        static constexpr int histSize = 32; // 2 のべき乗 >= tapsPerPhase
        std::array<float, histSize> hist {};
        int pos = 0;
        int factor = 4;
        std::vector<float> coeffs;
    };

    // ---------------------------------------------------------------------
    // 配信先ごとの目標値(公開されている推奨値・ノーマライズ基準の目安)
    struct TargetPreset { const char* name; float lufs; float truePeak; };
    constexpr TargetPreset targetPresets[] = {
        { "YouTube",           -14.0f, -1.0f },
        { "Spotify",           -14.0f, -1.0f },
        { "Apple Music",       -16.0f, -1.0f },
        { "Amazon Music",      -14.0f, -2.0f },
        { "Podcast",           -16.0f, -1.0f },
        { "Broadcast (R128)",  -23.0f, -1.0f },
        { "Club / Loud Master", -9.0f, -1.0f },
    };
    constexpr int numTargetPresets = (int) (sizeof (targetPresets) / sizeof (targetPresets[0]));

    // 目標との差(LU)。+ なら目標より大きい(配信先で下げられる目安)
    inline float differenceToTarget (float integratedLufs, float targetLufs)
    {
        return std::isfinite (integratedLufs) ? integratedLufs - targetLufs : 0.0f;
    }

    // ---------------------------------------------------------------------
    class LoudnessCore
    {
    public:
        static constexpr int maxChannels = 2;
        static constexpr int momentarySlots = 4;   // 400ms = 100ms x 4
        static constexpr int shortTermSlots = 30;  // 3s   = 100ms x 30
        static constexpr int maxNewSlotsPerCall = 256;

        void prepare (double sampleRate)
        {
            fs = sampleRate;
            hop = std::max (1, (int) std::lround (fs * 0.1));
            for (int c = 0; c < maxChannels; ++c)
            {
                kWeighting (fs, shelf[(size_t) c], hpf[(size_t) c]);
                tp[(size_t) c].prepare (fs);
            }
            reset();
        }

        // 計測値を全部ゼロから(フィルタの状態もクリア)
        void reset()
        {
            for (int c = 0; c < maxChannels; ++c) { shelf[(size_t) c].reset(); hpf[(size_t) c].reset(); tp[(size_t) c].reset(); }
            slots.fill (0.0);
            slotCount = 0; slotWrite = 0; acc = 0.0; accN = 0;
            intHist.reset(); lraHist.reset();
            momentary = shortTerm = kNegInf;
            momentaryMax = shortTermMax = kNegInf;
            truePeakMax = samplePeakMax = 0.0f;
            newSlots = 0;
        }

        // ch[0] = L, ch[1] = R(モノラルなら numCh = 1)。音声は変更しない
        void process (const float* const* ch, int numCh, int n)
        {
            numCh = std::clamp (numCh, 1, maxChannels);
            newSlots = 0;
            for (int i = 0; i < n; ++i)
            {
                double sum = 0.0;
                for (int c = 0; c < numCh; ++c)
                {
                    const float x = ch[c][i];
                    const double y = hpf[(size_t) c].process (shelf[(size_t) c].process ((double) x));
                    sum += y * y; // L/R の重みは 1.0(BS.1770)
                    samplePeakMax = std::max (samplePeakMax, std::abs (x));
                    truePeakMax = std::max (truePeakMax, tp[(size_t) c].push (x));
                }
                acc += sum;
                if (++accN >= hop)
                    finishSlot();
            }
            // トゥルーピークはサンプルピークを下回らない(補間の丸め対策)
            truePeakMax = std::max (truePeakMax, samplePeakMax);
        }

        // --- 結果 ---
        float getMomentary() const     { return momentary; }
        float getShortTerm() const     { return shortTerm; }
        float getIntegrated() const    { return (float) intHist.integrated(); }
        float getLoudnessRange() const { return (float) lraHist.loudnessRange(); }
        float getMomentaryMax() const  { return momentaryMax; }
        float getShortTermMax() const  { return shortTermMax; }
        float getTruePeakDb() const    { return gainToDb (truePeakMax); }
        float getSamplePeakDb() const  { return gainToDb (samplePeakMax); }
        double getMeasuredSeconds() const { return (double) slotCount * 0.1; }
        int getOversampling() const    { return tp[0].getFactor(); }

        // 直前の process() で確定した 100ms ごとのショートターム値(履歴グラフ用)
        int getNumNewSlots() const           { return newSlots; }
        float getNewSlotShortTerm (int i) const { return newSlotShort[(size_t) i]; }
        float getNewSlotMomentary (int i) const { return newSlotMom[(size_t) i]; }

    private:
        double meanOfLastSlots (int k) const
        {
            k = (int) std::min<uint64_t> ((uint64_t) k, slotCount);
            double e = 0.0;
            for (int j = 1; j <= k; ++j)
                e += slots[(size_t) ((slotWrite - j + shortTermSlots) % shortTermSlots)];
            return k > 0 ? e / k : 0.0;
        }

        void finishSlot()
        {
            slots[(size_t) slotWrite] = acc / (double) hop;
            slotWrite = (slotWrite + 1) % shortTermSlots;
            ++slotCount;
            acc = 0.0; accN = 0;

            if (slotCount >= (uint64_t) momentarySlots)
            {
                const double eM = meanOfLastSlots (momentarySlots);
                momentary = (float) energyToLufs (eM);
                momentaryMax = std::max (momentaryMax, momentary);
                intHist.add (eM); // 400ms ブロック、75% オーバーラップ
            }
            // ショートタームは 3s 分そろうまでは、そろっている分の平均を表示に使う
            const double eS = meanOfLastSlots (shortTermSlots);
            shortTerm = (float) energyToLufs (eS);
            if (slotCount >= (uint64_t) shortTermSlots)
            {
                shortTermMax = std::max (shortTermMax, shortTerm);
                lraHist.add (eS);
            }

            if (newSlots < maxNewSlotsPerCall)
            {
                newSlotShort[(size_t) newSlots] = shortTerm;
                newSlotMom[(size_t) newSlots] = momentary;
                ++newSlots;
            }
        }

        double fs = 48000.0;
        int hop = 4800;
        std::array<Biquad, maxChannels> shelf, hpf;
        std::array<TruePeakDetector, maxChannels> tp;

        std::array<double, shortTermSlots> slots {};
        uint64_t slotCount = 0;
        int slotWrite = 0;
        double acc = 0.0;
        int accN = 0;

        LoudnessHistogram intHist, lraHist;
        float momentary = kNegInf, shortTerm = kNegInf, momentaryMax = kNegInf, shortTermMax = kNegInf;
        float truePeakMax = 0.0f, samplePeakMax = 0.0f;

        int newSlots = 0;
        std::array<float, maxNewSlotsPerCall> newSlotShort {}, newSlotMom {};
    };
}
