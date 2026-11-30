#pragma once
// JUCEに依存しないテープ/ピンポン・ディレイのDSPコア。
// プラグイン本体(PluginProcessor)とユニットテストの両方から使う。

#include <algorithm>
#include <cmath>
#include <vector>

namespace drift
{

struct TapeDelayParams
{
    float timeMs      = 375.0f; // ディレイタイム(ms)
    float feedback    = 0.45f;  // 0..0.95
    float mix         = 0.35f;  // 0=dry, 1=wet
    float wow         = 0.25f;  // 0..1 ゆっくりした揺れ
    float flutter     = 0.15f;  // 0..1 速い揺れ
    float drive       = 0.30f;  // 0..1 テープサチュレーション
    float toneHz      = 6000.0f;// フィードバック経路のローパス
    float lowCutHz    = 120.0f; // フィードバック経路のハイパス
    bool  pingPong    = true;
    float width       = 1.0f;   // 0..1 ウェット音のステレオ幅
};

class TapeDelayCore
{
public:
    static constexpr float maxDelayMs = 2000.0f;
    static constexpr float maxModMs   = 12.0f; // 揺れ用の余裕

    void prepare (double sampleRate)
    {
        sr = sampleRate > 0.0 ? sampleRate : 44100.0;
        const int size = (int) std::ceil ((maxDelayMs + maxModMs * 2.0f) * 0.001 * sr) + 8;
        for (auto& b : buf) b.assign ((size_t) size, 0.0f);
        bufSize = size;
        reset();
    }

    void reset()
    {
        for (auto& b : buf) std::fill (b.begin(), b.end(), 0.0f);
        writePos = 0;
        lpState[0] = lpState[1] = 0.0f;
        hpState[0] = hpState[1] = 0.0f;
        wowPhase = 0.0;
        flutterPhase = 0.25;
        smoothedDelay = -1.0;
    }

    void setParams (const TapeDelayParams& p) { params = p; }

    // left/right をその場で処理する(モノラル入力なら right に同じポインタを渡してよい)
    void process (float* left, float* right, int numSamples)
    {
        const TapeDelayParams p = clampParams (params);
        const double targetDelay = p.timeMs * 0.001 * sr;
        if (smoothedDelay < 0.0) smoothedDelay = targetDelay;

        // テープらしく「ディレイタイム変更でピッチが滑る」ためのスムージング係数(約80ms)
        const double smoothCoef = 1.0 - std::exp (-1.0 / (0.08 * sr));
        const double wowInc     = 0.6  / sr; // 0.6 Hz
        const double flutterInc = 7.3  / sr; // 7.3 Hz
        const double wowDepth     = p.wow     * 3.0e-3 * sr;  // 最大 ±3ms
        const double flutterDepth = p.flutter * 0.25e-3 * sr; // 最大 ±0.25ms

        const float lpCoef = onePoleCoef (p.toneHz);
        const float hpCoef = onePoleCoef (p.lowCutHz);
        const float driveAmt = 1.0f + p.drive * 6.0f;
        const float driveNorm = 1.0f / std::tanh (driveAmt);

        const float wetGain = p.mix;
        const float dryGain = 1.0f - p.mix * 0.5f; // ミックスを上げても音量が落ちすぎないように

        for (int i = 0; i < numSamples; ++i)
        {
            const float inL = left[i];
            const float inR = (right != nullptr) ? right[i] : inL;

            smoothedDelay += (targetDelay - smoothedDelay) * smoothCoef;
            const double mod = std::sin (wowPhase * twoPi) * wowDepth
                             + std::sin (flutterPhase * twoPi) * flutterDepth;
            wowPhase += wowInc;         if (wowPhase >= 1.0) wowPhase -= 1.0;
            flutterPhase += flutterInc; if (flutterPhase >= 1.0) flutterPhase -= 1.0;

            // 左右でわずかに揺れをずらすと自然な広がりになる
            const double dL = std::clamp (smoothedDelay + mod,        1.0, (double) bufSize - 4.0);
            const double dR = std::clamp (smoothedDelay + mod * 0.85, 1.0, (double) bufSize - 4.0);

            float tapL = readInterp (0, dL);
            float tapR = readInterp (1, dR);

            // フィードバック経路: サチュレーション → ローパス → ハイパス
            float fbL = shape (tapL, driveAmt, driveNorm);
            float fbR = shape (tapR, driveAmt, driveNorm);
            fbL = filter (0, fbL, lpCoef, hpCoef);
            fbR = filter (1, fbR, lpCoef, hpCoef);

            float writeL, writeR;
            if (p.pingPong)
            {
                // 入力はモノラルにまとめて左から入れ、左右を交互に行き来させる
                const float monoIn = 0.5f * (inL + inR);
                writeL = monoIn + fbR * p.feedback;
                writeR =          fbL * p.feedback;
            }
            else
            {
                writeL = inL + fbL * p.feedback;
                writeR = inR + fbR * p.feedback;
            }

            // 発散防止の最終ソフトリミット
            buf[0][(size_t) writePos] = softLimit (writeL);
            buf[1][(size_t) writePos] = softLimit (writeR);
            writePos = (writePos + 1) % bufSize;

            // ウェット音の幅
            const float mid  = 0.5f * (tapL + tapR);
            const float side = 0.5f * (tapL - tapR) * p.width;
            const float wetL = mid + side;
            const float wetR = mid - side;

            left[i] = inL * dryGain + wetL * wetGain;
            if (right != nullptr) right[i] = inR * dryGain + wetR * wetGain;
        }
    }

    double getSampleRate() const { return sr; }

    static TapeDelayParams clampParams (TapeDelayParams p)
    {
        p.timeMs   = std::clamp (p.timeMs, 1.0f, maxDelayMs);
        p.feedback = std::clamp (p.feedback, 0.0f, 0.95f);
        p.mix      = std::clamp (p.mix, 0.0f, 1.0f);
        p.wow      = std::clamp (p.wow, 0.0f, 1.0f);
        p.flutter  = std::clamp (p.flutter, 0.0f, 1.0f);
        p.drive    = std::clamp (p.drive, 0.0f, 1.0f);
        p.toneHz   = std::clamp (p.toneHz, 500.0f, 18000.0f);
        p.lowCutHz = std::clamp (p.lowCutHz, 20.0f, 1000.0f);
        p.width    = std::clamp (p.width, 0.0f, 1.0f);
        return p;
    }

    // テンポ同期用: BPM と拍の分数(1/4拍=0.25 ではなく、四分音符=1.0)からmsを求める
    static float syncedTimeMs (double bpm, double beats)
    {
        if (bpm <= 0.0) bpm = 120.0;
        return (float) std::min ((double) maxDelayMs, 60000.0 / bpm * beats);
    }

private:
    static constexpr double twoPi = 6.283185307179586;

    float onePoleCoef (float hz) const
    {
        return 1.0f - (float) std::exp (-twoPi * hz / sr);
    }

    float readInterp (int ch, double delaySamples) const
    {
        // 3次エルミート補間(テープの揺れでもザラつきにくい)
        double readPos = (double) writePos - delaySamples;
        while (readPos < 0.0) readPos += bufSize;
        const int i1 = (int) readPos;
        const float frac = (float) (readPos - i1);
        const int i0 = (i1 - 1 + bufSize) % bufSize;
        const int i2 = (i1 + 1) % bufSize;
        const int i3 = (i1 + 2) % bufSize;
        const auto& b = buf[ch];
        const float y0 = b[(size_t) i0], y1 = b[(size_t) i1], y2 = b[(size_t) i2], y3 = b[(size_t) i3];
        const float c0 = y1;
        const float c1 = 0.5f * (y2 - y0);
        const float c2 = y0 - 2.5f * y1 + 2.0f * y2 - 0.5f * y3;
        const float c3 = 0.5f * (y3 - y0) + 1.5f * (y1 - y2);
        return ((c3 * frac + c2) * frac + c1) * frac + c0;
    }

    static float shape (float x, float driveAmt, float norm)
    {
        return std::tanh (x * driveAmt) * norm;
    }

    float filter (int ch, float x, float lpCoef, float hpCoef)
    {
        lpState[ch] += (x - lpState[ch]) * lpCoef;
        const float lp = lpState[ch];
        // 1次ハイパス = 入力 - ローパス
        hpState[ch] += (lp - hpState[ch]) * hpCoef;
        return lp - hpState[ch];
    }

    static float softLimit (float x)
    {
        // ±1.5付近から緩やかに頭打ち
        return 1.5f * std::tanh (x / 1.5f);
    }

    double sr = 44100.0;
    std::vector<float> buf[2];
    int bufSize = 1;
    int writePos = 0;
    float lpState[2] {}, hpState[2] {};
    double wowPhase = 0.0, flutterPhase = 0.25;
    double smoothedDelay = -1.0;
    TapeDelayParams params;
};

} // namespace drift
