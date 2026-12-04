// PocketWave: ウェーブテーブル生成(JUCE非依存)
// 4バンク × 8フレーム × 10段のミップマップ(倍音数 512→1)を起動時に1回だけ加算合成で作る。
// ミップマップ化で高音でもエイリアスが出ない(= オーバーサンプリング不要で低負荷)。
#pragma once

#include <algorithm>
#include <array>
#include <cmath>
#include <vector>

namespace pocketwave
{
static constexpr double kPi = 3.14159265358979323846;

class Wavetables
{
public:
    static constexpr int tableSize = 2048;           // 1周期のサンプル数
    static constexpr int numFrames = 8;              // 1バンク内のフレーム数(Position でモーフ)
    static constexpr int numLevels = 10;             // ミップマップ段数
    static constexpr int maxHarmonics = 512;         // 最上段の倍音数(512 × 40Hz ≒ 20kHz)
    static constexpr int numBanks = 4;
    static constexpr int stride = tableSize + 1;     // 補間用ガードサンプル込み

    enum Bank { Classic = 0, Vocal = 1, Digital = 2, Organ = 3 };

    static const char* bankName (int b)
    {
        static const char* names[] = { "Classic", "Vocal", "Digital", "Organ" };
        return names[std::clamp (b, 0, numBanks - 1)];
    }

    static int harmonicsForLevel (int level) { return maxHarmonics >> level; }

    // 周波数 hz で鳴らすとき、ナイキストを超えない最も倍音の多い段を選ぶ
    static int levelFor (double hz, double sampleRate)
    {
        const double limit = sampleRate * 0.5;
        for (int l = 0; l < numLevels; ++l)
            if (harmonicsForLevel (l) * hz <= limit)
                return l;
        return numLevels - 1;
    }

    // プロセス内で1回だけ生成して共有(複数インスタンスでもメモリ・起動時間は1回分)
    static const Wavetables& get()
    {
        static const Wavetables instance;
        return instance;
    }

    const float* table (int bank, int frame, int level) const
    {
        return data.data() + ((size_t) ((bank * numFrames + frame) * numLevels + level)) * stride;
    }

private:
    struct Spectrum
    {
        std::array<float, maxHarmonics + 1> sinAmp {}, cosAmp {};
    };

    Wavetables()
    {
        data.assign ((size_t) numBanks * numFrames * numLevels * stride, 0.0f);
        sinTab.resize (tableSize);
        for (int i = 0; i < tableSize; ++i)
            sinTab[(size_t) i] = (float) std::sin (2.0 * kPi * i / tableSize);

        for (int b = 0; b < numBanks; ++b)
            for (int f = 0; f < numFrames; ++f)
                build (b, f, spectrumFor (b, (float) f / (numFrames - 1)));
    }

    // ---- 各バンクのスペクトル定義 ----
    static Spectrum lerp (const Spectrum& a, const Spectrum& b, float t)
    {
        Spectrum s;
        for (int h = 1; h <= maxHarmonics; ++h)
        {
            s.sinAmp[(size_t) h] = a.sinAmp[(size_t) h] + (b.sinAmp[(size_t) h] - a.sinAmp[(size_t) h]) * t;
            s.cosAmp[(size_t) h] = a.cosAmp[(size_t) h] + (b.cosAmp[(size_t) h] - a.cosAmp[(size_t) h]) * t;
        }
        return s;
    }

    // キー波形のリストを t(0..1) で順にモーフ
    static Spectrum morph (const std::vector<Spectrum>& keys, float t)
    {
        const float x = t * (float) (keys.size() - 1);
        const int i = std::min ((int) x, (int) keys.size() - 2);
        return lerp (keys[(size_t) i], keys[(size_t) i + 1], x - (float) i);
    }

    static Spectrum classicKey (int which)
    {
        Spectrum s;
        for (int h = 1; h <= maxHarmonics; ++h)
        {
            const float fh = (float) h;
            switch (which)
            {
                case 0: if (h == 1) s.sinAmp[1] = 1.0f; break;                                    // サイン
                case 1: if (h % 2) s.sinAmp[(size_t) h] = ((h / 2) % 2 ? -1.0f : 1.0f) / (fh * fh); break; // 三角
                case 2: s.sinAmp[(size_t) h] = (h % 2 ? 1.0f : -1.0f) / fh; break;                // ノコギリ
                case 3: if (h % 2) s.sinAmp[(size_t) h] = 1.0f / fh; break;                       // 矩形
                default: s.cosAmp[(size_t) h] = (float) std::sin (kPi * h * 0.2) / fh; break;      // パルス20%
            }
        }
        return s;
    }

    static Spectrum vocalKey (int vowel)
    {
        // 基音130Hz想定のフォルマント(A, E, I, O, U)
        static const float formants[5][3] = {
            { 800, 1150, 2900 }, { 400, 1700, 2600 }, { 280, 2250, 3000 }, { 450, 800, 2830 }, { 325, 700, 2530 } };
        static const float gains[3] = { 1.0f, 0.6f, 0.3f };
        Spectrum s;
        for (int h = 1; h <= maxHarmonics; ++h)
        {
            const float hz = 130.0f * (float) h;
            float g = 0.02f;
            for (int k = 0; k < 3; ++k)
            {
                const float bw = 80.0f + formants[vowel][k] * 0.08f;
                const float d = (hz - formants[vowel][k]) / bw;
                g += gains[k] * std::exp (-d * d);
            }
            s.sinAmp[(size_t) h] = g / std::sqrt ((float) h);
        }
        return s;
    }

    static Spectrum digitalFrame (float t)
    {
        // ハードシンク・ノコギリ(スレーブ比 1→6)。時間領域で作ってDFT
        const double ratio = 1.0 + 5.0 * t;
        std::vector<double> x (tableSize);
        for (int i = 0; i < tableSize; ++i)
        {
            const double ph = ratio * i / tableSize;
            x[(size_t) i] = 2.0 * (ph - std::floor (ph)) - 1.0;
        }
        std::vector<double> sn (tableSize);
        for (int i = 0; i < tableSize; ++i) sn[(size_t) i] = std::sin (2.0 * kPi * i / tableSize);
        Spectrum s;
        for (int h = 1; h <= maxHarmonics; ++h)
        {
            double re = 0, im = 0;
            int idx = 0;
            for (int i = 0; i < tableSize; ++i)
            {
                re += x[(size_t) i] * sn[(size_t) ((idx + tableSize / 4) & (tableSize - 1))];
                im += x[(size_t) i] * sn[(size_t) idx];
                idx = (idx + h) & (tableSize - 1);
            }
            s.cosAmp[(size_t) h] = (float) (2.0 * re / tableSize);
            s.sinAmp[(size_t) h] = (float) (2.0 * im / tableSize);
        }
        return s;
    }

    static Spectrum organFrame (int frame)
    {
        // ドローバー(倍音 1,2,3,4,6,8,10,12 の量)
        static const float bars[numFrames][8] = {
            { 1, 0, 0, 0, 0, 0, 0, 0 },          { 1, 1, 0, 0, 0, 0, 0, 0 },
            { 1, 0.8f, 0.6f, 0, 0, 0, 0, 0 },    { 1, 0.8f, 0.8f, 0.6f, 0, 0, 0, 0 },
            { 1, 0.6f, 0.8f, 0.4f, 0.6f, 0, 0, 0 }, { 1, 0.8f, 0.8f, 0.6f, 0.5f, 0.5f, 0, 0 },
            { 1, 1, 1, 0.8f, 0.6f, 0.6f, 0.5f, 0 }, { 1, 1, 1, 1, 0.8f, 0.8f, 0.7f, 0.7f } };
        static const int harm[8] = { 1, 2, 3, 4, 6, 8, 10, 12 };
        Spectrum s;
        for (int k = 0; k < 8; ++k)
            s.sinAmp[(size_t) harm[k]] = bars[frame][k];
        return s;
    }

    static Spectrum spectrumFor (int bank, float t)
    {
        switch (bank)
        {
            case Classic: return morph ({ classicKey (0), classicKey (1), classicKey (2), classicKey (3), classicKey (4) }, t);
            case Vocal:   return morph ({ vocalKey (0), vocalKey (1), vocalKey (2), vocalKey (3), vocalKey (4) }, t);
            case Digital: return digitalFrame (t);
            default:      return organFrame ((int) std::lround (t * (numFrames - 1)));
        }
    }

    // 1フレーム分の全ミップ段を加算合成し、最上段のピークで正規化
    void build (int bank, int frame, const Spectrum& s)
    {
        float norm = 1.0f;
        for (int l = 0; l < numLevels; ++l)
        {
            float* t = const_cast<float*> (table (bank, frame, l));
            const int nh = harmonicsForLevel (l);
            for (int h = 1; h <= nh; ++h)
            {
                const float a = s.sinAmp[(size_t) h], c = s.cosAmp[(size_t) h];
                if (std::abs (a) < 1.0e-7f && std::abs (c) < 1.0e-7f)
                    continue;
                int idx = 0;
                const int cosOff = tableSize / 4;
                for (int i = 0; i < tableSize; ++i)
                {
                    t[i] += a * sinTab[(size_t) idx] + c * sinTab[(size_t) ((idx + cosOff) & (tableSize - 1))];
                    idx = (idx + h) & (tableSize - 1);
                }
            }
            // DC除去
            double mean = 0;
            for (int i = 0; i < tableSize; ++i) mean += t[i];
            mean /= tableSize;
            for (int i = 0; i < tableSize; ++i) t[i] -= (float) mean;

            if (l == 0)
            {
                float peak = 1.0e-6f;
                for (int i = 0; i < tableSize; ++i) peak = std::max (peak, std::abs (t[i]));
                norm = 0.9f / peak;
            }
            for (int i = 0; i < tableSize; ++i) t[i] *= norm;
            t[tableSize] = t[0];
        }
    }

    std::vector<float> data;
    std::vector<float> sinTab;
};
} // namespace pocketwave
