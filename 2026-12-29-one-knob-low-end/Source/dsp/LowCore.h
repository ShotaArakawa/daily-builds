// Zuun DSP コア(JUCE 不要・ヘッダーのみ)
//
// しくみ(原音はそのまま、低音の「聞こえる成分」を足すだけ):
//   1. 中央(M = (L+R)/2)の低域を LR4 ローパス(FREQ)で取り出す
//   2. 倍音: 低域を包絡で割って ±1 にそろえ、チェビシェフ多項式 T2/T3/T4 で 2・3・4 倍音を作る
//      → 包絡を掛け直すので入力レベルに依存しない。FREQ 付近より下と高すぎる成分はフィルターで落とす
//   3. サブ: 低域のゼロクロスごとに符号を反転する「フリップフロップ」を掛けて 1オクターブ下を作り、ローパスで丸める
//   4. 足す量 = ZUUN × (CHARACTER × 倍音 + (1 − CHARACTER) × サブ)。−60dB 未満はゲートで足さない
//   5. 低域のモノ化: サイド(S = (L−R)/2)を MONO 周波数の LR4 ハイパスに通す(低域の左右のずれを消す)
//   6. 最後に先読み 1.5ms のピークリミッター(天井 −0.3dBFS)で割れない。ZUUN 0 なら原音(遅延のみ)とビット一致
//   PHONE: リミッターの後ろに付けるモニター用のハイパス(スマホのスピーカー相当)。書き出し前に OFF にする
#pragma once

#include <algorithm>
#include <cmath>
#include <vector>

namespace zuun
{
    struct LowParams
    {
        float amount    = 0.0f;   // 0..1(1ノブ ZUUN)
        float character = 0.6f;   // 0..1(0 = サブだけ、1 = 倍音だけ)
        float freqHz    = 100.0f; // 低域として扱う上限(40..250Hz)
        float monoHz    = 100.0f; // これより下をモノに(0 = OFF)
        float outputDb  = 0.0f;
        float ceilingDb = -0.3f;
        bool  phone     = false;  // スマホのスピーカー相当で聴く(モニター用)
        bool  bypass    = false;  // true = Before(原音・遅延補正済み)
    };

    constexpr float harmGain   = 1.0f;
    constexpr float subGain    = 1.1f;
    constexpr float gateDb     = -60.0f;
    constexpr float gateRangeDb = 12.0f;
    constexpr double lookaheadMs = 1.5;
    constexpr float phoneHz    = 220.0f;

    // TPT ステート変数フィルター(2次・Butterworth)。内部は double
    struct Svf
    {
        double g = 0, k = 1.4142135623730951, a1 = 0, a2 = 0, a3 = 0, ic1 = 0, ic2 = 0;
        void set (double fs, double hz, double q = 0.7071067811865476)
        {
            hz = std::clamp (hz, 5.0, fs * 0.45);
            g = std::tan (3.14159265358979323846 * hz / fs);
            k = 1.0 / q;
            a1 = 1.0 / (1.0 + g * (g + k));
            a2 = g * a1;
            a3 = g * a2;
        }
        void reset() { ic1 = ic2 = 0; }
        inline void tick (double v0, double& lp, double& hp)
        {
            const double v3 = v0 - ic2;
            const double v1 = a1 * ic1 + a2 * v3;
            const double v2 = ic2 + a2 * ic1 + a3 * v3;
            ic1 = 2 * v1 - ic1;
            ic2 = 2 * v2 - ic2;
            lp = v2;
            hp = v0 - k * v1 - v2;
        }
        inline double lp (double x) { double l, h; tick (x, l, h); return l; }
        inline double hp (double x) { double l, h; tick (x, l, h); return h; }
    };

    // Linkwitz-Riley 4次(Butterworth 2次 × 2)
    struct LR4
    {
        Svf a, b;
        void set (double fs, double hz) { a.set (fs, hz); b.set (fs, hz); }
        void reset() { a.reset(); b.reset(); }
        inline double lp (double x) { return b.lp (a.lp (x)); }
        inline double hp (double x) { return b.hp (a.hp (x)); }
    };

    // 0..1 を目標に向かって線形に動かす(切替の段差をなくす)
    struct Ramp
    {
        float v = 0, target = 0, step = 0.001f;
        inline float next() { if (v < target) v = std::min (target, v + step); else if (v > target) v = std::max (target, v - step); return v; }
    };

    inline float dbToGain (float db) { return std::pow (10.0f, db / 20.0f); }

    class LowCore
    {
    public:
        void setParams (const LowParams& p)
        {
            const bool coefChanged = std::abs (p.freqHz - params.freqHz) > 1e-4f || std::abs (p.monoHz - params.monoHz) > 1e-4f;
            params = p;
            if (prepared && coefChanged) updateFilters();
            bypassRamp.target = p.bypass ? 1.0f : 0.0f;
            phoneRamp.target = p.phone ? 1.0f : 0.0f;
            monoRamp.target = p.monoHz > 0.0f ? 1.0f : 0.0f;
            targetAmount = std::clamp (p.amount, 0.0f, 1.0f);
            targetChar = std::clamp (p.character, 0.0f, 1.0f);
            targetOut = dbToGain (p.outputDb);
            ceiling = dbToGain (p.ceilingDb);
        }

        void prepare (double sampleRate)
        {
            fs = sampleRate;
            prepared = true;
            window = std::max (1, (int) std::lround (lookaheadMs * 0.001 * fs));
            ringL.assign ((size_t) window, 0.0f); ringR.assign ((size_t) window, 0.0f);
            dryL.assign ((size_t) window, 0.0f);  dryR.assign ((size_t) window, 0.0f);
            greq.assign ((size_t) window, 1.0f);  box.assign ((size_t) window, 1.0f);
            pos = 0; boxSum = window; boxBelow = 0; rel = 1.0f;
            relCoef = (float) (1.0 - std::exp (-1.0 / (0.08 * fs)));   // リミッターの戻り 80ms
            envRel = (float) std::exp (-1.0 / (0.1 * fs));             // 低域の包絡の戻り 100ms
            smooth = (float) (1.0 - std::exp (-1.0 / (0.02 * fs)));    // パラメータの平滑 20ms
            const float rampStep = (float) (1.0 / (0.01 * fs));        // 10ms
            bypassRamp.step = phoneRamp.step = monoRamp.step = rampStep;
            bypassRamp.v = bypassRamp.target; phoneRamp.v = phoneRamp.target; monoRamp.v = monoRamp.target;
            amount = targetAmount; character = targetChar; outGain = targetOut;
            env = 0; ff = 1.0f; armed = false;
            updateFilters();
            for (auto* f : { &lowM, &sideHp, &harmHp, &phoneHpL, &phoneHpR }) f->reset();
            for (auto* f : { &harmLp, &subPre, &subLp1, &subLp2, &subHp }) f->reset();
            resetMeters();
        }

        // レイテンシ(サンプル数)。ホストに報告する
        int getLatency() const { return window - 1; }

        void process (float* left, float* right, int n)
        {
            for (int i = 0; i < n; ++i)
            {
                const double xl = left[i];
                const double xr = right != nullptr ? right[i] : left[i];
                const double m = 0.5 * (xl + xr);
                const double s = 0.5 * (xl - xr);

                amount += (targetAmount - amount) * smooth;
                character += (targetChar - character) * smooth;
                outGain += (targetOut - outGain) * smooth;
                const float monoMix = monoRamp.next();

                // 5. 低域のモノ化(サイドのハイパス)
                const double sHp = sideHp.hp (s);
                const double sOut = monoMix >= 1.0f ? sHp : (monoMix <= 0.0f ? s : s + monoMix * (sHp - s));

                // 1. 低域
                const double low = lowM.lp (m);
                const double a = std::abs (low);
                env = std::max (a, env * envRel);

                // 2. 倍音
                double h = 0;
                if (env > 1e-9)
                {
                    const double x = std::clamp (low / env, -1.0, 1.0);
                    const double x2 = x * x;
                    const double t2 = 2 * x2 - 1;
                    const double t3 = (4 * x2 - 3) * x;
                    const double t4 = 8 * x2 * x2 - 8 * x2 + 1;
                    h = (0.55 * t2 + 0.35 * t3 + 0.18 * t4) * env;
                }
                h = harmLp.lp (harmHp.hp (h));

                // 3. サブ(1オクターブ下)
                const double sl = subPre.lp (low);
                const double th = 0.05 * env + 1e-7;
                if (! armed && sl < -th) armed = true;
                if (armed && sl > th) { ff = -ff; armed = false; }
                double sub = sl * ff;
                sub = subHp.hp (subLp2.lp (subLp1.lp (sub)));

                // 4. ゲートして足す
                const float envDb = 20.0f * std::log10 ((float) env + 1e-12f);
                const float gate = std::clamp ((envDb - (gateDb - gateRangeDb)) / gateRangeDb, 0.0f, 1.0f);
                const double hAdd = amount * character * harmGain * gate * h;
                const double sAdd = amount * (1.0f - character) * subGain * gate * sub;
                const double added = hAdd + sAdd;

                float wl = (float) ((m + sOut + added) * outGain);
                float wr = (float) ((m - sOut + added) * outGain);

                // 6. リミッター(先読み window サンプル、遅延 window−1)
                const float peak = std::max (std::abs (wl), std::abs (wr));
                greq[(size_t) pos] = peak > ceiling ? ceiling / peak : 1.0f;
                float hold = 1.0f;
                for (float g : greq) hold = std::min (hold, g);
                float r = rel + (1.0f - rel) * relCoef;
                if (r > 0.99999f) r = 1.0f;
                rel = std::min (hold, r);
                if (box[(size_t) pos] < 1.0f) --boxBelow;
                boxSum -= box[(size_t) pos];
                box[(size_t) pos] = rel;
                boxSum += rel;
                if (rel < 1.0f) ++boxBelow;
                if (boxBelow == 0) boxSum = window;
                const float lim = boxBelow == 0 ? 1.0f : (float) (boxSum / window);

                ringL[(size_t) pos] = wl; ringR[(size_t) pos] = wr;
                dryL[(size_t) pos] = (float) xl; dryR[(size_t) pos] = (float) xr;
                const int rd = (pos + 1) % window;
                pos = rd;
                float ol = ringL[(size_t) rd] * lim;
                float orr = ringR[(size_t) rd] * lim;
                ol = std::clamp (ol, -ceiling, ceiling);   // 念のための最終クリップ(通常は届かない)
                orr = std::clamp (orr, -ceiling, ceiling);

                // BEFORE / AFTER(遅延をそろえた原音とクロスフェード)
                const float b = bypassRamp.next();
                if (b > 0.0f)
                {
                    ol = b >= 1.0f ? dryL[(size_t) rd] : ol + b * (dryL[(size_t) rd] - ol);
                    orr = b >= 1.0f ? dryR[(size_t) rd] : orr + b * (dryR[(size_t) rd] - orr);
                }

                // PHONE(モニター用ハイパス)
                const float ph = phoneRamp.next();
                const double pl = phoneHpL.hp (ol), pr = phoneHpR.hp (orr);
                if (ph > 0.0f)
                {
                    ol = (float) (ol + ph * (pl - ol));
                    orr = (float) (orr + ph * (pr - orr));
                }

                left[i] = ol;
                if (right != nullptr) right[i] = orr;

                // 表示用
                mLow = std::max (mLow, (float) a);
                mHarm = std::max (mHarm, (float) std::abs (hAdd));
                mSub = std::max (mSub, (float) std::abs (sAdd));
                mGr = std::min (mGr, lim);
            }
        }

        // 表示用(前回 resetMeters() からの最大値)
        void resetMeters() { mLow = mHarm = mSub = 0.0f; mGr = 1.0f; }
        float getLowPeak() const { return mLow; }
        float getHarmPeak() const { return mHarm; }
        float getSubPeak() const { return mSub; }
        float getLimiterGain() const { return mGr; }

    private:
        void updateFilters()
        {
            const double f = std::clamp ((double) params.freqHz, 40.0, 250.0);
            lowM.set (fs, f);
            sideHp.set (fs, params.monoHz > 0.0f ? std::clamp ((double) params.monoHz, 20.0, 300.0) : 20.0);
            harmHp.set (fs, std::max (45.0, f * 0.9));
            harmLp.set (fs, 3000.0);
            subPre.set (fs, std::min (f, 120.0));
            const double subCut = std::clamp (f * 0.55, 30.0, 80.0);
            subLp1.set (fs, subCut); subLp2.set (fs, subCut);
            subHp.set (fs, 22.0);
            phoneHpL.set (fs, phoneHz); phoneHpR.set (fs, phoneHz);
        }

        LowParams params;
        double fs = 48000.0;
        bool prepared = false;

        LR4 lowM, sideHp, harmHp, phoneHpL, phoneHpR;
        Svf harmLp, subPre, subLp1, subLp2, subHp;
        double env = 0;
        float envRel = 0.999f, smooth = 0.001f;
        float ff = 1.0f;
        bool armed = false;

        float amount = 0, targetAmount = 0, character = 0.6f, targetChar = 0.6f, outGain = 1, targetOut = 1;
        float ceiling = 0.966f;
        Ramp bypassRamp, phoneRamp, monoRamp;

        int window = 72, pos = 0, boxBelow = 0;
        double boxSum = 72;
        float rel = 1.0f, relCoef = 0.001f;
        std::vector<float> ringL, ringR, dryL, dryR, greq, box;

        float mLow = 0, mHarm = 0, mSub = 0, mGr = 1;
    };
}
