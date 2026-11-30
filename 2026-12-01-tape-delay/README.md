# DriftDelay(テープ/ピンポン・ディレイ VST3)

## 概要
テープの揺れ(Wow/Flutter)とサチュレーションが乗る、ステレオ/ピンポン・ディレイ。
ノブ9個+トグル2つだけの「迷わない」UIで、ボーカル・ギター・シンセにすぐ使える。

- パラメータ: Time(10–2000ms) / Feedback(〜95%) / Mix / Wow / Flutter / Drive / Tone(フィードバックのLPF) / Low Cut(HPF) / Width / Ping-Pong / Sync+Division(1/16〜1/2、付点・3連)
- フォーマット: VST3 + Standalone(JUCE 8.0.4 / CMake)
- DSP は `Source/dsp/TapeDelayCore.h` に JUCE 非依存で実装(3次エルミート補間、ディレイタイム変更時はテープらしくピッチが滑る、フィードバック経路に tanh サチュ+1次LPF/HPF+ソフトリミッターで発散しない)
- 既存の Saturator-1 / EQ-1 とは別カテゴリ(空間系)

## 想定ユーザー
- 初中級DTMer、歌ってみた・宅録勢、ローファイ/シティポップ系のトラックメイカー
- 「テープエコーっぽさが欲しいが高価なプラグインは買えない」層

## 集客方法
- KVR Audio / Plugins4Free / Bedroom Producers Blog(無料プラグイン紹介記事が多い)に無料版を登録
- X・YouTube Shorts で Before/After デモ(ボーカルにピンポン、ローファイ・ビートにWow多め)
- 「無料 テープディレイ VST」「free tape delay vst」で検索流入を狙う配布ページ(GitHub Pages)
- 無料版のUIに「Pro版で使えます」表示 → 購入ページへ誘導

## 売り方と価格案
| 版 | 内容 | 価格 |
|---|---|---|
| DriftDelay Free | 全DSP(テープ揺れ・サチュ・ピンポン) | 無料 |
| DriftDelay(Pro) | + テンポ同期(9種) + ステレオ幅 + 今後のプリセット | 買い切り ¥1,500 / $12(ローンチ時 ¥980) |

- 販売: Gumroad / BOOTH(手数料のみ、固定費0円)。ライセンス認証なしの「信頼ベース」で開始し、売れたら検討
- `-DDRIFT_PRO=OFF` で無料版、`ON`(既定)で有料版をビルドし分け
- 運用コスト: 0円(配布ページは GitHub Pages)

## デプロイ・公開手順(Windows)
1. Visual Studio 2022(C++デスクトップ開発)と CMake 3.22+ を入れる
2. ビルド(JUCEは自動取得。手元にある場合は `-DFETCHCONTENT_SOURCE_DIR_JUCE=C:/path/JUCE`)
   ```powershell
   cmake -S . -B build -G "Visual Studio 17 2022" -A x64
   cmake --build build --config Release
   # 無料版
   cmake -S . -B build-free -G "Visual Studio 17 2022" -A x64 -DDRIFT_PRO=OFF
   cmake --build build-free --config Release
   ```
3. 生成物: `build/DriftDelay_artefacts/Release/VST3/DriftDelay.vst3` → `C:\Program Files\Common Files\VST3\` にコピーしてDAWで確認
4. テスト: `ctest --test-dir build -C Release`
5. zip化して Gumroad/BOOTH(有料版)、KVR・GitHub Releases(無料版)にアップ

### WSL / Linux
```bash
sudo apt install cmake ninja-build g++ libasound2-dev libx11-dev libxrandr-dev libxinerama-dev \
  libxcursor-dev libxext-dev libfreetype-dev libfontconfig1-dev libgl1-mesa-dev
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build build && ctest --test-dir build
```
※ WSL で作るのは Linux 版 VST3。Windows 用 .vst3 は上の Visual Studio 手順で作る。

### DSPテストだけ(JUCE不要)
```bash
cmake -S . -B build-test -DDRIFT_BUILD_PLUGIN=OFF && cmake --build build-test && ctest --test-dir build-test
```

## 動作確認(2026-12-01 クラウド環境 / Linux)
- DSPユニットテスト 9項目すべて成功(エコー位置・ピンポン左右交互・最大設定で発散/NaNなし・減衰・mix=0・テンポ同期計算)
- JUCE 8.0.4 で Pro版・Free版とも VST3 + Standalone のビルド成功(Linux)
- 未確認: Windows でのビルド、DAW上での実際の音・UI表示、macOS(AU)

## 公開までのTODO
- [ ] Windows(VS2022)でビルドし、Reaper/Cubase/Studio One 等で音とUIを確認
- [ ] Wow/Flutter/Drive の効き具合を耳で調整(デフォルト値も)
- [ ] プリセット数個(Lo-fi Tape / Vocal Ping-Pong / Dub Echo など)を追加
- [ ] プラグイン名の商標チェック、`PLUGIN_MANUFACTURER_CODE` を自分専用の4文字に確定
- [ ] Windows インストーラー or zip+導入手順書、スクショ・30秒デモ動画
- [ ] GitHub Pages に配布ページ、KVR 登録、Gumroad/BOOTH 出品
- [ ] (任意)macOS 版: AU を FORMATS に追加し、署名・公証
