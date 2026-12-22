// NoriPump の DSP 本体(JUCE 非依存)
// BPM に同期した音量ダッキング(サイドチェイン風の「ポンプ感」)。
//   PUMP(1ノブ) → 深さと戻りの長さ
//   CURVE        → Smooth / Punch / Hard(+ Pro 版の Custom)
//   RATE         → 拍の長さ(無料版は 1/4 固定)
//   LOW ONLY     → クロスオーバー(LR4)より下の帯域だけダッキング(Pro)
#pragma once

#include <algorithm>
#include <cmath>

namespace noripump
{
    enum Curve { Smooth = 0, Punch = 1, Hard = 2, Custom = 3 };

    struct RateSpec { const char* name; double beats; }; // beats: 四分音符 = 1
    inline constexpr RateSpec rates[] = {
        { "1/1",  4.0 },       { "1/2",  2.0 },  { "1/4", 1.0 }, { "1/8", 0.5 },
        { "1/16", 0.25 },      { "1/4T", 2.0 / 3.0 }, { "1/8T", 1.0 / 3.0 }, { "1/4.", 1.5 },
    };
    inline constexpr int numRates = (int) (sizeof (rates) / sizeof (rates[0]));
    inline constexpr int defaultRate = 2; // 1/4

    struct PumpParams
    {
        float amount   = 0.5f;   // PUMP 0..1
        int   curve    = Smooth;
        int   rate     = defaultRate;
        float hold     = 0.05f;  // Custom のみ: 下がりきった状態を保つ長さ(周期に対する割合)
        float release  = 0.6f;   // Custom のみ: 戻りにかける長さ(周期に対する割合)
        float tension  = 0.0f;   // Custom のみ: −1(すぐ戻る)〜 +1(粘ってから戻る)
        bool  lowOnly  = false;
        float xoverHz  = 150.0f;
        float outputDb = 0.0f;
    };

    // 1周期の形
    struct Shape
    {
        float attackMs; // 下がりきるまで(クリック防止)
        float hold;     // 周期に対する割合
        float release;  // 周期に対する割合
        float tension;
        bool  cosine;   // true なら戻りを半コサイン(なめらか)
    };

    // PUMP → 深さ(0 = かからない、1 = 最大 −26dB)
    inline float depthFor (float amount)
    {
        const float a = std::clamp (amount, 0.0f, 1.0f);
        return 0.95f * std::pow (a, 0.85f);
    }
    inline float depthDb (float amount) { return 20.0f * std::log10 (std::max (1.0f - depthFor (amount), 1.0e-4f)); }

    inline Shape shapeFor (const PumpParams& p)
    {
        // PUMP を上げるほど深く・長くなる(戻りの長さは 0.7〜1.2 倍)
        const float scale = 0.7f + 0.5f * std::clamp (p.amount, 0.0f, 1.0f);
        Shape s {};
        switch (p.curve)
        {
            case Punch:  s = { 2.0f, 0.02f, 0.55f * scale, -0.6f, false }; break;
            case Hard:   s = { 1.5f, 0.22f, 0.18f * scale,  0.5f, false }; break;
            case Custom: s = { 3.0f, std::clamp (p.hold, 0.0f, 0.8f), std::clamp (p.release, 0.02f, 0.98f),
                               std::clamp (p.tension, -1.0f, 1.0f), false }; break;
            default:     s = { 4.0f, 0.0f, 0.72f * scale, 0.0f, true }; break; // Smooth
        }
        if (s.hold + s.release > 0.98f)
            s.release = std::max (0.02f, 0.98f - s.hold);
        return s;
    }

    // 周期内の位置 phase(0..1)でのダッキング量 e(0 = 素通り、1 = いちばん下がった状態)
    inline float envelopeAt (const Shape& s, double phase, double periodSec)
    {
        const double a = std::min (0.1, (double) s.attackMs * 0.001 / std::max (periodSec, 1.0e-3));
        if (phase < a)
        {
            const double x = phase / a;
            return (float) (x * x * (3.0 - 2.0 * x)); // smoothstep
        }
        const double afterHold = a + s.hold;
        if (phase < afterHold)
            return 1.0f;
        // 周期の終わりまでに必ず戻りきる(次の拍の頭で段差が出ないように)
        const double rel = std::max (0.01, std::min ((double) s.release, 0.995 - afterHold));
        const double x = (phase - afterHold) / rel;
        if (x >= 1.0)
            return 0.0f;
        const double r = s.cosine ? 0.5 - 0.5 * std::cos (3.14159265358979323846 * x)
                                  : std::pow (x, std::exp (1.6 * (double) s.tension));
        return (float) (1.0 - r);
    }

    // 2次バイクアッド(RBJ)。LR4 = バターワース2次を2段
    struct Biquad
    {
        double b0 = 1, b1 = 0, b2 = 0, a1 = 0, a2 = 0;
        double z1[2] {}, z2[2] {};
        void setLowpass (double fs, double f)  { set (fs, f, false); }
        void setHighpass (double fs, double f) { set (fs, f, true); }
        void set (double fs, double f, bool hp)
        {
            const double w = 2.0 * 3.14159265358979323846 * std::clamp (f, 10.0, fs * 0.45) / fs;
            const double cw = std::cos (w), alpha = std::sin (w) / (2.0 * 0.70710678118654752);
            const double a0 = 1.0 + alpha;
            if (hp) { b0 = (1.0 + cw) * 0.5; b1 = -(1.0 + cw); }
            else    { b0 = (1.0 - cw) * 0.5; b1 = 1.0 - cw; }
            b2 = b0;
            b0 /= a0; b1 /= a0; b2 /= a0;
            a1 = -2.0 * cw / a0; a2 = (1.0 - alpha) / a0;
        }
        float process (float x, int ch)
        {
            const double y = b0 * x + z1[ch];
            z1[ch] = b1 * x - a1 * y + z2[ch];
            z2[ch] = b2 * x - a2 * y;
            return (float) y;
        }
        void reset() { z1[0] = z1[1] = z2[0] = z2[1] = 0.0; }
    };

    class PumpCore
    {
    public:
        void prepare (double sampleRate)
        {
            fs = sampleRate;
            smoothCoef = 1.0 - std::exp (-1.0 / (0.0005 * fs)); // ゲインの段差を 0.5ms でならす
            paramCoef  = 1.0 - std::exp (-1.0 / (0.02 * fs));   // 深さ・出力・LOW ONLY の切替は 20ms
            updateFilters();
            reset();
        }

        void reset()
        {
            for (auto* f : { &lp1, &lp2, &hp1, &hp2 }) f->reset();
            gainSmoothed = 1.0;
            depthSmoothed = depthFor (params.amount);
            outSmoothed = std::pow (10.0, params.outputDb / 20.0);
            lowMix = params.lowOnly ? 1.0 : 0.0;
            beats = 0.0;
        }

        void setParams (const PumpParams& p)
        {
            const bool xoverChanged = std::abs (p.xoverHz - params.xoverHz) > 0.01f;
            params = p;
            params.rate = std::clamp (p.rate, 0, numRates - 1);
            if (xoverChanged) updateFilters();
        }
        const PumpParams& getParams() const { return params; }

        // ブロックの頭で呼ぶ。再生中は DAW の拍位置(ppq)に合わせ、止まっているときは BPM で自走する
        void setTransport (bool playing, double ppq, double bpm)
        {
            tempo = (bpm > 1.0 && bpm < 1000.0) ? bpm : 120.0;
            if (playing) beats = ppq;
        }

        double periodBeats() const { return rates[params.rate].beats; }
        double periodSeconds() const { return periodBeats() * 60.0 / tempo; }

        void process (float* l, float* r, int n)
        {
            const Shape shape = shapeFor (params);
            const double period = periodBeats();
            const double periodSec = periodSeconds();
            const double beatsPerSample = tempo / 60.0 / fs;
            const double depthTarget = depthFor (params.amount);
            const double outTarget = std::pow (10.0, params.outputDb / 20.0);
            const double mixTarget = params.lowOnly ? 1.0 : 0.0;

            for (int i = 0; i < n; ++i)
            {
                double ph = std::fmod (beats, period) / period;
                if (ph < 0.0) ph += 1.0;
                beats += beatsPerSample;

                depthSmoothed += paramCoef * (depthTarget - depthSmoothed);
                outSmoothed   += paramCoef * (outTarget - outSmoothed);
                lowMix        += paramCoef * (mixTarget - lowMix);
                if (std::abs (depthSmoothed - depthTarget) < 1.0e-7) depthSmoothed = depthTarget;
                if (std::abs (outSmoothed - outTarget) < 1.0e-7) outSmoothed = outTarget;
                if (std::abs (lowMix - mixTarget) < 1.0e-7) lowMix = mixTarget;

                const double target = 1.0 - depthSmoothed * envelopeAt (shape, ph, periodSec);
                gainSmoothed += smoothCoef * (target - gainSmoothed);
                if (std::abs (gainSmoothed - target) < 1.0e-9) gainSmoothed = target;
                const double g = gainSmoothed;

                for (int ch = 0; ch < (r != nullptr ? 2 : 1); ++ch)
                {
                    float* buf = ch == 0 ? l : r;
                    const float x = buf[i];
                    const float lo = lp2.process (lp1.process (x, ch), ch);
                    const float hi = hp2.process (hp1.process (x, ch), ch);
                    double y = x * g;
                    if (lowMix > 0.0)
                        y = y * (1.0 - lowMix) + (lo * g + hi) * lowMix;
                    buf[i] = (float) (y * outSmoothed);
                }
                phaseNow = ph;
            }
            gainNow = (float) gainSmoothed;
        }

        float getGain() const { return gainNow; }       // 表示用(1 = 素通り)
        double getPhase() const { return phaseNow; }    // 表示用(周期内の位置 0..1)
        double getTempo() const { return tempo; }

    private:
        void updateFilters()
        {
            if (fs <= 0.0) return;
            lp1.setLowpass (fs, params.xoverHz);  lp2.setLowpass (fs, params.xoverHz);
            hp1.setHighpass (fs, params.xoverHz); hp2.setHighpass (fs, params.xoverHz);
        }

        PumpParams params;
        double fs = 48000.0, tempo = 120.0, beats = 0.0;
        double smoothCoef = 0.04, paramCoef = 0.001;
        double gainSmoothed = 1.0, depthSmoothed = 0.0, outSmoothed = 1.0, lowMix = 0.0;
        Biquad lp1, lp2, hp1, hp2;
        float gainNow = 1.0f;
        double phaseNow = 0.0;
    };
}
