// MaeVox の DSP 本体(JUCE 非依存・ヘッダのみ)。
// 処理順: [サイドチェーン HPF → レベル検出 → ソフトニー・コンプ] → 自動メイクアップ → 明るさ(ハイシェルフ)
//         → Mix(パラレル)→ Output → リミッター(Pro)
// レイテンシは 0 サンプル(先読みなし)。
#pragma once

#include <algorithm>
#include <cmath>

namespace maevox
{

struct VocalCompParams
{
    float amount   = 0.5f;   // 0..1  これ1つでスレッショルド・レシオ・明るさが連動
    float mix      = 1.0f;   // 0..1  パラレル(原音とのブレンド)
    float outputDb = 0.0f;   // -12..+12 dB
    // ここから下は Pro 版で変更可(無料版は既定値のまま)
    float attackMs  = 8.0f;    // 0.5..50 ms
    float releaseMs = 120.0f;  // 20..800 ms
    bool  limiter   = false;
    float ceilingDb = -1.0f;   // -12..0 dBFS
};

// Amount から決まるコンプの設定。テストや UI 表示でも使う
struct Curve
{
    float thresholdDb, ratio, kneeDb, brightDb;
};

inline Curve curveFor (float amount)
{
    amount = std::clamp (amount, 0.0f, 1.0f);
    Curve c;
    c.thresholdDb = -10.0f - 20.0f * amount;  // -10 .. -30 dBFS
    c.ratio       = 1.0f + 5.0f * amount;     // 1:1 .. 6:1
    c.kneeDb      = 8.0f;
    c.brightDb    = 4.0f * amount;            // 4.5kHz ハイシェルフ 0 .. +4 dB
    return c;
}

// 静的カーブ: 入力レベル(dB)に対するゲインリダクション量(dB, 0 以上)
inline float staticReductionDb (float levelDb, const Curve& c)
{
    if (c.ratio <= 1.0001f) return 0.0f;
    const float over = levelDb - c.thresholdDb;
    const float slope = 1.0f - 1.0f / c.ratio;
    const float halfKnee = c.kneeDb * 0.5f;
    if (over <= -halfKnee) return 0.0f;
    if (over >= halfKnee)  return slope * over;
    const float x = over + halfKnee;
    return slope * x * x / (2.0f * c.kneeDb);
}

inline float dbToGain (float db) { return std::pow (10.0f, db * 0.05f); }
inline float gainToDb (float g)  { return 20.0f * std::log10 (std::max (g, 1.0e-9f)); }

// RBJ biquad(Direct Form I)
struct Biquad
{
    float b0 = 1, b1 = 0, b2 = 0, a1 = 0, a2 = 0;
    float x1 = 0, x2 = 0, y1 = 0, y2 = 0;

    void reset() { x1 = x2 = y1 = y2 = 0; }

    float process (float x)
    {
        const float y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
        x2 = x1; x1 = x; y2 = y1; y1 = (std::abs (y) < 1.0e-20f ? 0.0f : y);
        return y1;
    }

    void setHighPass (double sr, double hz, double q)
    {
        const double w = 2.0 * 3.14159265358979323846 * hz / sr;
        const double cw = std::cos (w), alpha = std::sin (w) / (2.0 * q);
        const double a0 = 1.0 + alpha;
        b0 = (float) (((1.0 + cw) * 0.5) / a0);
        b1 = (float) (-(1.0 + cw) / a0);
        b2 = b0;
        a1 = (float) ((-2.0 * cw) / a0);
        a2 = (float) ((1.0 - alpha) / a0);
    }

    void setHighShelf (double sr, double hz, double gainDb)
    {
        const double A = std::pow (10.0, gainDb / 40.0);
        const double w = 2.0 * 3.14159265358979323846 * hz / sr;
        const double cw = std::cos (w), sw = std::sin (w);
        const double alpha = sw / 2.0 * std::sqrt (2.0); // S = 1
        const double sq = 2.0 * std::sqrt (A) * alpha;
        const double a0 = (A + 1) - (A - 1) * cw + sq;
        b0 = (float) (A * ((A + 1) + (A - 1) * cw + sq) / a0);
        b1 = (float) (-2.0 * A * ((A - 1) + (A + 1) * cw) / a0);
        b2 = (float) (A * ((A + 1) + (A - 1) * cw - sq) / a0);
        a1 = (float) (2.0 * ((A - 1) - (A + 1) * cw) / a0);
        a2 = (float) (((A + 1) - (A - 1) * cw - sq) / a0);
    }
};

class VocalCompCore
{
public:
    void prepare (double sampleRate)
    {
        sr = sampleRate;
        for (auto& f : scHpf) { f.setHighPass (sr, 100.0, 0.707); f.reset(); }
        for (auto& f : shelf) f.reset();
        smoothCoef  = coefFor (20.0);    // パラメータ補間 約20ms
        makeupCoef  = coefFor (800.0);   // 自動メイクアップは GR の約0.8秒平均
        limRelCoef  = coefFor (60.0);
        grDb = 0.0f; makeupDb = 0.0f; limGain = 1.0f;
        lastShelfDb = -999.0f;
        first = true;
        setParams (target);
        first = true; // 次に届いたパラメータへ補間なしで合わせる
    }

    void reset() { prepare (sr); }

    void setParams (const VocalCompParams& p)
    {
        target = p;
        target.amount   = std::clamp (p.amount, 0.0f, 1.0f);
        target.mix      = std::clamp (p.mix, 0.0f, 1.0f);
        target.outputDb = std::clamp (p.outputDb, -24.0f, 24.0f);
        target.attackMs  = std::clamp (p.attackMs, 0.1f, 200.0f);
        target.releaseMs = std::clamp (p.releaseMs, 5.0f, 2000.0f);
        target.ceilingDb = std::clamp (p.ceilingDb, -24.0f, 0.0f);
        attCoef = coefFor (target.attackMs);
        relCoef = coefFor (target.releaseMs);
        if (first)
        {
            amount = target.amount; mix = target.mix; outGain = dbToGain (target.outputDb);
            first = false;
        }
    }

    int getLatencySamples() const { return 0; }

    // 直近のゲインリダクション(dB, 正の値)と自動メイクアップ量
    float getReductionDb() const { return grDb; }
    float getMakeupDb() const    { return makeupDb; }
    float getLimiterReductionDb() const { return -gainToDb (limGain); }

    // l / r はその場で書き換える。r が nullptr ならモノラル
    void process (float* l, float* r, int n)
    {
        const float outTarget = dbToGain (target.outputDb);
        const float ceiling = dbToGain (target.ceilingDb);

        for (int i = 0; i < n; ++i)
        {
            amount  += (target.amount - amount) * smoothCoef;
            mix     += (target.mix - mix) * smoothCoef;
            outGain += (outTarget - outGain) * smoothCoef;

            // 明るさはブロックごとではなく 0.05dB 以上変わったときだけ係数を更新
            const Curve c = curveFor (amount);
            if (std::abs (c.brightDb - lastShelfDb) > 0.05f)
            {
                for (auto& f : shelf) f.setHighShelf (sr, 4500.0, c.brightDb);
                lastShelfDb = c.brightDb;
            }

            const float dl = l[i];
            const float dr = r ? r[i] : dl;

            // 検出(ステレオリンク・ピーク)。低域の吹かれで潰れすぎないよう 100Hz HPF を通す
            const float sl = scHpf[0].process (dl);
            const float sR = r ? scHpf[1].process (dr) : sl;
            const float peak = std::max (std::abs (sl), std::abs (sR));
            const float want = staticReductionDb (gainToDb (peak), c);
            grDb += (want - grDb) * (want > grDb ? attCoef : relCoef);

            // 自動メイクアップ: GR のゆっくりした平均ぶん戻す(+18dB まで)
            makeupDb += (grDb - makeupDb) * makeupCoef;
            const float g = dbToGain (std::min (makeupDb, 18.0f) - grDb);

            float wl = shelf[0].process (dl * g);
            float wr = r ? shelf[1].process (dr * g) : wl;

            float ol = (wl * mix + dl * (1.0f - mix)) * outGain;
            float orr = (wr * mix + dr * (1.0f - mix)) * outGain;

            if (target.limiter)
            {
                // 先読みなしのピークリミッター。出力が ceiling を超えないことを保証する
                const float pk = std::max (std::abs (ol), std::abs (orr));
                limGain += (1.0f - limGain) * limRelCoef;
                if (pk * limGain > ceiling) limGain = ceiling / pk;
                ol *= limGain; orr *= limGain;
            }
            else
            {
                limGain = 1.0f;
            }

            l[i] = ol;
            if (r) r[i] = orr;
        }
    }

private:
    float coefFor (double ms) const { return (float) (1.0 - std::exp (-1.0 / (0.001 * ms * sr))); }

    double sr = 48000.0;
    VocalCompParams target;
    Biquad scHpf[2], shelf[2];
    float amount = 0.5f, mix = 1.0f, outGain = 1.0f;
    float smoothCoef = 0.001f, makeupCoef = 0.0001f, attCoef = 0.01f, relCoef = 0.001f, limRelCoef = 0.001f;
    float grDb = 0.0f, makeupDb = 0.0f, limGain = 1.0f, lastShelfDb = -999.0f;
    bool first = true;
};

} // namespace maevox
