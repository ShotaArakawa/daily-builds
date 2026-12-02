// SilkEss のDSP本体(JUCE非依存・ヘッダオンリー)。
// 検出: バンドパスで歯擦音帯域を抜き出し、ピーク寄りエンベロープ(dB)を作る。
//   - Absolute: 帯域レベルがしきい値を超えた分だけ削る
//   - Relative(Pro): 「帯域レベル − 全帯域レベル」で判定 → 入力音量が変わっても効き方が安定
// 処理:
//   - Wide : 信号全体のゲインを下げる(自然・軽い)
//   - Split(Pro): 検出周波数より上だけを下げるダイナミック・ハイシェルフ → 低中域が痩せず、こもりにくい
// どちらもリダクション0のときは入力と一致する。
#pragma once

#include <algorithm>
#include <cmath>

namespace silkess
{

inline constexpr double kPi = 3.14159265358979323846; // MSVCでM_PIが無い対策

struct Biquad
{
    double b0 = 1, b1 = 0, b2 = 0, a1 = 0, a2 = 0;
    double z1 = 0, z2 = 0;

    void reset() { z1 = z2 = 0; }

    float process (float xin)
    {
        const double x = xin;
        const double y = b0 * x + z1;
        z1 = b1 * x - a1 * y + z2;
        z2 = b2 * x - a2 * y;
        return (float) y;
    }

    // RBJ Audio EQ Cookbook
    void setBandPass (double sr, double f, double q)
    {
        const double w = 2.0 * kPi * f / sr, c = std::cos (w), al = std::sin (w) / (2.0 * q);
        const double a0 = 1.0 + al;
        b0 = al / a0; b1 = 0.0; b2 = -al / a0;
        a1 = -2.0 * c / a0; a2 = (1.0 - al) / a0;
    }

    // ハイシェルフ(S=1)。cosW/sinW は周波数が変わったときだけ計算し、ゲインだけ毎回変える
    void setHighShelf (double cosW, double sinW, double gainDb)
    {
        const double A = std::pow (10.0, gainDb / 40.0);
        const double al = sinW / 2.0 * std::sqrt (2.0);
        const double sA = 2.0 * std::sqrt (A) * al;
        const double a0 = (A + 1) - (A - 1) * cosW + sA;
        b0 =  A * ((A + 1) + (A - 1) * cosW + sA) / a0;
        b1 = -2 * A * ((A - 1) + (A + 1) * cosW) / a0;
        b2 =  A * ((A + 1) + (A - 1) * cosW - sA) / a0;
        a1 =  2 * ((A - 1) - (A + 1) * cosW) / a0;
        a2 = ((A + 1) - (A - 1) * cosW - sA) / a0;
    }
};

enum class Mode { Wide = 0, Split = 1 };
enum class Detect { Absolute = 0, Relative = 1 };

struct DeEsserParams
{
    float freqHz      = 6500.0f;  // 検出・分割周波数 2k〜12k
    float thresholdDb = -30.0f;   // Absolute: -60〜0 dBFS / Relative: 帯域−全体の差(-30〜+10 dB)にマップ
    float rangeDb     = 8.0f;     // 最大リダクション 0〜24 dB
    float outputDb    = 0.0f;     // 出力ゲイン -12〜+12
    Mode mode         = Mode::Wide;
    Detect detect     = Detect::Absolute;
    bool listen       = false;    // 検出帯域だけを聴く
};

class DeEsserCore
{
public:
    static constexpr int maxChannels = 2;
    static constexpr float ratio = 4.0f;   // しきい値超過分を 1/ratio に
    static constexpr float kneeDb = 6.0f;

    void prepare (double sampleRate)
    {
        sr = sampleRate;
        attackCoef  = std::exp (-1.0 / (0.0005 * sr)); // 0.5ms
        releaseCoef = std::exp (-1.0 / (0.060  * sr)); // 60ms
        fullRelCoef = std::exp (-1.0 / (0.150  * sr)); // 全帯域は遅め
        gainSmooth  = std::exp (-1.0 / (0.002  * sr));
        outSmooth   = std::exp (-1.0 / (0.020  * sr));
        reset();
        updateFilters();
    }

    void reset()
    {
        for (int c = 0; c < maxChannels; ++c) { bp[c].reset(); shelf[c].reset(); }
        shelfDb = 1.0e9; // 次の process で係数を作り直す
        bandEnv = fullEnv = 0.0;
        gain = 1.0;
        currentGrDb = 0.0f;
        outGain = std::pow (10.0, params.outputDb / 20.0);
    }

    void setParams (const DeEsserParams& p)
    {
        const bool freqChanged = std::fabs (p.freqHz - params.freqHz) > 0.01f;
        params = p;
        params.freqHz = std::clamp (params.freqHz, 1000.0f, (float) (sr * 0.45));
        params.rangeDb = std::clamp (params.rangeDb, 0.0f, 24.0f);
        if (freqChanged) updateFilters();
    }

    // 現在のゲインリダクション(dB, 0以上)。メーター用。
    float getGainReductionDb() const { return currentGrDb; }

    // ゲインコンピュータ(ソフトニー)。テストからも使う。
    static float computeReductionDb (float overDb, float rangeDb)
    {
        const float slope = 1.0f - 1.0f / ratio;
        float gr;
        if (overDb <= -kneeDb * 0.5f)      gr = 0.0f;
        else if (overDb >= kneeDb * 0.5f)  gr = overDb * slope;
        else { const float t = overDb + kneeDb * 0.5f; gr = slope * t * t / (2.0f * kneeDb); }
        return std::min (gr, rangeDb);
    }

    // l, r はインプレース処理。r が nullptr ならモノラル。
    void process (float* l, float* r, int numSamples)
    {
        const int nch = r ? 2 : 1;
        float* ch[2] = { l, r };
        const double targetOut = std::pow (10.0, params.outputDb / 20.0);

        for (int i = 0; i < numSamples; ++i)
        {
            float band[2] = { 0, 0 };
            double bandPeak = 0.0, fullPeak = 0.0;

            for (int c = 0; c < nch; ++c)
            {
                const float x = ch[c][i];
                band[c] = bp[c].process (x);
                bandPeak = std::max (bandPeak, (double) std::fabs (band[c]));   // ステレオリンク
                fullPeak = std::max (fullPeak, (double) std::fabs (x));
            }

            bandEnv = follow (bandEnv, bandPeak, releaseCoef);
            fullEnv = follow (fullEnv, fullPeak, fullRelCoef);

            const double bandDb = toDb (bandEnv);
            double overDb;
            if (params.detect == Detect::Relative)
            {
                // 帯域が全体に比べてどれだけ目立つか。無音付近(-60dB未満)では反応させない
                const double rel = bandDb - toDb (fullEnv);
                const double relThr = mapRelativeThreshold (params.thresholdDb);
                overDb = bandDb < -60.0 ? -100.0 : rel - relThr;
            }
            else
            {
                overDb = bandDb - params.thresholdDb;
            }

            const double grDb = computeReductionDb ((float) overDb, params.rangeDb);
            const double target = std::pow (10.0, -grDb / 20.0);
            gain = target + (gain - target) * gainSmooth;
            outGain = targetOut + (outGain - targetOut) * outSmooth;
            const double appliedDb = -toDb (gain);

            // Split: 0.05dB 以上動いたときだけシェルフ係数を更新(CPU節約)
            if (params.mode == Mode::Split && std::fabs (appliedDb - shelfDb) > 0.05)
            {
                shelfDb = appliedDb < 0.01 ? 0.0 : appliedDb;
                for (int c = 0; c < nch; ++c) shelf[c].setHighShelf (shelfCos, shelfSin, -shelfDb);
            }

            for (int c = 0; c < nch; ++c)
            {
                const float x = ch[c][i];
                float y;
                if (params.listen)
                    y = band[c];
                else if (params.mode == Mode::Split)
                    y = shelfDb < 0.001 ? x : shelf[c].process (x);
                else
                    y = (float) gain * x;
                ch[c][i] = (float) (y * outGain);
            }
            currentGrDb = (float) appliedDb;
        }
    }

    // Relative モードでは threshold(-60〜0)を「帯域−全体」の -30〜+10 dB に写す
    static double mapRelativeThreshold (double thresholdDb)
    {
        const double t = std::clamp ((thresholdDb + 60.0) / 60.0, 0.0, 1.0);
        return -30.0 + 40.0 * t;
    }

private:
    double follow (double env, double in, double rel) const
    {
        const double coef = in > env ? attackCoef : rel;
        return in + (env - in) * coef;
    }

    static double toDb (double v) { return 20.0 * std::log10 (std::max (v, 1.0e-6)); }

    void updateFilters()
    {
        for (int c = 0; c < maxChannels; ++c)
        {
            bp[c].setBandPass (sr, params.freqHz, 1.2);
        }
        // シェルフは検出周波数の 0.7 倍から(歯擦音の帯域をしっかり含める)
        const double w = 2.0 * kPi * params.freqHz * 0.7 / sr;
        shelfCos = std::cos (w); shelfSin = std::sin (w);
        shelfDb = 1.0e9;
    }

    double sr = 48000.0;
    DeEsserParams params;
    Biquad bp[maxChannels], shelf[maxChannels];
    double shelfCos = 1, shelfSin = 0, shelfDb = 1.0e9;
    double attackCoef = 0, releaseCoef = 0, fullRelCoef = 0, gainSmooth = 0, outSmooth = 0;
    double bandEnv = 0, fullEnv = 0, gain = 1.0, outGain = 1.0;
    float currentGrDb = 0.0f;
};

} // namespace silkess
