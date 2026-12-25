// Hajiki DSP コア(JUCE 不要・ヘッダーのみ)
//
// しくみ(レベルに依存しない検出):
//   1. 左右の大きい方の絶対値から「ベース包絡」env(すぐ上がり、ゆっくり下がる)を作る
//   2. アタック量  = dB(env) − dB(slow)   … slow は env をゆっくり追いかける(上がるのが遅い)。鳴り始めだけ正になる
//   3. サステイン量 = dB(hold) − dB(env)   … hold は env よりさらにゆっくり下がる。余韻(減衰中)だけ正になる
//   4. ゲイン[dB] = ATTACK × アタック量 + SUSTAIN × サステイン量(上限あり)
//   どちらも dB の「差」なので、入力が −30dB でも −6dB でも同じかかり方になる。
#pragma once

#include <algorithm>
#include <cmath>

namespace hajiki
{
    enum Focus { Full = 0, Low = 1, High = 2 };

    struct ShaperParams
    {
        float attack   = 0.0f;   // −1..+1(+ でアタックを立てる、− で丸める)
        float sustain  = 0.0f;   // −1..+1(+ で余韻を伸ばす、− で締める)
        float speed    = 0.5f;   // 0..1(0 = 速い検出・短いアタック窓、1 = 遅い・長い窓)
        float outputDb = 0.0f;
        int   focus    = Full;   // Low / High は FOCUS 周波数で分けた片側だけにかける
        float focusHz  = 150.0f;
        float mix      = 1.0f;   // 0..1
        bool  bypass   = false;  // true = Before(原音)。切替は 10ms でクロスフェード
    };

    constexpr float maxAttackDb  = 15.0f;  // アタックの増減の上限
    constexpr float maxSustainDb = 12.0f;  // サステインの増減の上限
    constexpr float attackScale  = 1.0f;   // ATTACK 100% で、アタック量 1dB あたり 1dB 動かす
    constexpr float sustainScale = 0.8f;
    constexpr float attackDeadDb  = 2.0f;
    constexpr float sustainDeadDb = 1.5f;
    constexpr float gateDb       = -60.0f; // これより小さい音(無音・ノイズ)は触らない
    constexpr float gateRangeDb  = 12.0f;  // ゲートは 12dB かけてなめらかに効かせる

    // 無料版の PUNCH 1ノブ → アタック / サステイン(立てるほど余韻は少し締まる)
    inline void punchToShape (float punch, float& attack, float& sustain)
    {
        const float p = std::clamp (punch, -1.0f, 1.0f);
        attack = p;
        sustain = -0.4f * p;
    }

    // SPEED → 時間係数(0.35倍〜2.8倍、0.5 で 1倍)
    inline float speedFactor (float speed) { return std::pow (2.0f, (std::clamp (speed, 0.0f, 1.0f) - 0.5f) * 3.0f); }

    inline float dbOf (float x) { return 20.0f * std::log10 (std::max (x, 1.0e-9f)); }

    class ShaperCore
    {
    public:
        void prepare (double sampleRate)
        {
            fs = (float) sampleRate;
            reset();
            updateCoefs();
        }

        void reset()
        {
            env = slow = hold = 0.0f;
            gainDb = 0.0f;
            lpS1[0] = lpS1[1] = lpS2[0] = lpS2[1] = 0.0f;
            fade = target = p.bypass ? 0.0f : 1.0f;
            outGain = curOut = std::pow (10.0f, p.outputDb / 20.0f);
            curMix = p.mix;
        }

        void setParams (const ShaperParams& np)
        {
            const bool coefChange = std::fabs (np.speed - p.speed) > 1.0e-6f || std::fabs (np.focusHz - p.focusHz) > 1.0e-3f;
            p = np;
            p.attack = std::clamp (p.attack, -1.0f, 1.0f);
            p.sustain = std::clamp (p.sustain, -1.0f, 1.0f);
            p.mix = std::clamp (p.mix, 0.0f, 1.0f);
            target = p.bypass ? 0.0f : 1.0f;
            outGain = std::pow (10.0f, p.outputDb / 20.0f);
            if (coefChange && fs > 0.0f) updateCoefs();
        }

        const ShaperParams& getParams() const { return p; }

        // l / r はその場で書き換える(r は nullptr ならモノラル)
        void process (float* l, float* r, int n)
        {
            blockMinDb = 0.0f; blockMaxDb = 0.0f; blockPeak = 0.0f;
            for (int i = 0; i < n; ++i)
            {
                const float xl = l[i];
                const float xr = r != nullptr ? r[i] : xl;
                const float x = std::max (std::fabs (xl), std::fabs (xr));
                blockPeak = std::max (blockPeak, x);

                // 1. ベース包絡(瞬時に上がり、relEnv で下がる)
                env = x > env ? x : env * relEnv;
                // 2. slow: 上がるのは遅く、下がるのは env と一緒
                slow = env > slow ? slow + atkSlow * (env - slow) : env;
                // 3. hold: 上がるのは env と一緒、下がるのはさらに遅く
                hold = env > hold ? env : hold * relHold;

                float target_dB = 0.0f;
                const float envDb = dbOf (env);
                if (envDb > gateDb - gateRangeDb)
                {
                    // 低音の1周期ごとの細かい揺れ(最大 約1.5dB)は無視する不感帯
                    const float a = std::clamp (envDb - dbOf (slow) - attackDeadDb, 0.0f, 60.0f);
                    const float s = std::clamp (dbOf (hold) - envDb - sustainDeadDb, 0.0f, 60.0f);
                    const float ga = std::clamp (p.attack * attackScale * a, -maxAttackDb, maxAttackDb);
                    const float gs = std::clamp (p.sustain * sustainScale * s, -maxSustainDb, maxSustainDb);
                    const float gate = std::clamp ((envDb - (gateDb - gateRangeDb)) / gateRangeDb, 0.0f, 1.0f);
                    target_dB = (ga + gs) * gate;
                }
                // ゲインはなめらかに(上がるときも下がるときも約 1ms)
                gainDb += smooth * (target_dB - gainDb);
                blockMinDb = std::min (blockMinDb, gainDb);
                blockMaxDb = std::max (blockMaxDb, gainDb);

                curMix += paramSmooth * (p.mix - curMix);
                curOut += paramSmooth * (outGain - curOut);
                const float g = 1.0f + curMix * (std::pow (10.0f, gainDb * 0.05f) - 1.0f);

                // Before / After のクロスフェード
                if (fade < target)      fade = std::min (target, fade + fadeStep);
                else if (fade > target) fade = std::max (target, fade - fadeStep);

                l[i] = applyOne (0, xl, g);
                if (r != nullptr) r[i] = applyOne (1, xr, g);
            }
        }

        float getGainDb() const { return gainDb; }
        float getBlockMinDb() const { return blockMinDb; }
        float getBlockMaxDb() const { return blockMaxDb; }
        float getBlockPeak() const { return blockPeak; }

    private:
        float applyOne (int ch, float x, float g)
        {
            // 2次のローパス(TPT SVF, Q=0.707)。High = 原音 − Low なので、ゲイン 1 なら原音に完全に戻る
            float wet;
            if (p.focus == Full)
                wet = x * g;
            else
            {
                const float v1 = (lpS1[ch] + lpG * (x - lpS2[ch])) / (1.0f + lpG * (lpG + lpK));
                const float v2 = lpS2[ch] + lpG * v1;
                lpS1[ch] = 2.0f * v1 - lpS1[ch];
                lpS2[ch] = 2.0f * v2 - lpS2[ch];
                const float low = v2;
                const float band = p.focus == Low ? low : x - low;
                wet = x + (g - 1.0f) * band;
            }
            wet *= curOut;
            return fade >= 1.0f ? wet : (fade <= 0.0f ? x : x + fade * (wet - x));
        }

        static float onePole (float seconds, float fs_) { return 1.0f - std::exp (-1.0f / (seconds * fs_)); }

        void updateCoefs()
        {
            const float f = speedFactor (p.speed);
            relEnv  = std::exp (-1.0f / (0.060f * fs));          // ベース包絡の戻り 60ms(低音のリップルを抑える)
            atkSlow = onePole (0.015f * f, fs);                  // アタック窓 約 5〜42ms
            relHold = std::exp (-1.0f / (0.250f * std::sqrt (f) * fs)); // 余韻の基準 約 150〜420ms
            smooth  = onePole (0.001f, fs);
            paramSmooth = onePole (0.02f, fs);
            fadeStep = 1.0f / (0.010f * fs);
            const float hz = std::clamp (p.focusHz, 20.0f, 0.45f * fs);
            lpG = std::tan (3.14159265f * hz / fs);
            lpK = 1.41421356f;
        }

        ShaperParams p;
        float fs = 48000.0f;
        float env = 0, slow = 0, hold = 0, gainDb = 0;
        float relEnv = 0, atkSlow = 0, relHold = 0, smooth = 0, paramSmooth = 0, fadeStep = 0;
        float lpG = 0, lpK = 1.414f, lpS1[2] {}, lpS2[2] {};
        float fade = 1, target = 1, outGain = 1, curOut = 1, curMix = 1;
        float blockMinDb = 0, blockMaxDb = 0, blockPeak = 0;
    };
}
