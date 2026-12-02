# SilkEss(ボーカル向けディエッサー VST3)

![SilkEss](docs/screenshot.png)

## 概要
歌ってみた・宅録ボーカルの「サ行・シャ行が痛い」を、ノブ4つ+プリセットで直すディエッサー。
「Listen」で削っている帯域だけを聴きながら FREQ を合わせ、右のGRメーターで効き具合を目で確認できる。

- パラメータ: Freq(2–12kHz) / Threshold(-60–0dB) / Range(最大リダクション 0–24dB) / Output(±12dB) / Mode(Wide・Split) / Detect(Manual・Auto) / Listen
- プリセット: Default / Female Vocal / Male Vocal / Gentle (Podcast/VTuber) / Harsh Sibilance Fix(DAWのプログラム切替にも対応)
- DSP は `Source/dsp/DeEsserCore.h` に JUCE 非依存で実装
  - 検出: バンドパス(Q1.2)→ ピークエンベロープ(Attack 0.5ms / Release 60ms)、ステレオリンク
  - ゲイン計算: 4:1・ソフトニー6dB、Range で頭打ち
  - Wide: 全体ゲインを下げる / Split: 検出周波数×0.7 から上だけを下げるダイナミック・ハイシェルフ(低中域が痩せない)
  - Auto 検出: 「帯域レベル − 全体レベル」で判定 → 歌の音量が変わっても効き方が一定(しきい値を詰め直さなくていい)
  - リダクション0のときは入力と一致(テストで確認)
- フォーマット: VST3 + Standalone(JUCE 8.0.4 / CMake)。モノラル/ステレオ対応、レイテンシ0
- 既存の Saturator-1 / EQ-1、先日の DriftDelay とは別カテゴリ(ダイナミクス系)

## 想定ユーザー
- 歌ってみた投稿者・宅録ボーカル・ボカロP(MIX を自分でやる人)
- VTuber・配信者・ポッドキャスト(マイクの歯擦音対策。OBS の VST3 フィルタでも使える)
- 「付属ディエッサーは分かりにくい/有料の定番は高い」層

## 集客方法
- **Before/After 動画**: X・YouTube Shorts・TikTok で「サ行が痛い声 → 1ノブで直す」15秒デモ(#歌ってみたMIX #MIX講座)
- 無料版を KVR Audio / Plugins4Free / Bedroom Producers Blog / DTMステーション系の無料プラグイン紹介に登録
- 検索流入: 「ディエッサー 無料」「歯擦音 消す」「de-esser free vst」を狙った配布ページ+MIX解説記事(GitHub Pages)
- OBS で使える手順を書いて VTuber/配信者コミュニティにも刺す
- 無料版の Mode/Detect に「Pro版で使えます」表示 → 購入ページへ誘導。DriftDelay とのバンドル販売も

## 売り方と価格案
| 版 | 内容 | 価格 |
|---|---|---|
| SilkEss Free | Wide モード・Manual 検出・Listen・GRメーター・プリセット | 無料 |
| SilkEss(Pro) | + Split モード(こもりにくい)+ Auto 検出(音量に追従) | 買い切り ¥1,200 / $9(ローンチ ¥800) |
| バンドル | SilkEss Pro + DriftDelay Pro | ¥2,200 |

- 販売: Gumroad / BOOTH(手数料のみ、固定費0円)。ライセンス認証なしで開始
- `-DSILK_PRO=OFF` で無料版、`ON`(既定)で有料版をビルドし分け(PLUGIN_CODE も別なので両方同時に入れられる)
- 運用コスト: 0円(配布ページは GitHub Pages)

## デプロイ・公開手順(Windows)
1. Visual Studio 2022(C++デスクトップ開発)と CMake 3.22+ を入れる
2. ビルド(JUCE は自動取得。手元にある場合は `-DFETCHCONTENT_SOURCE_DIR_JUCE=C:/path/JUCE`)
   ```powershell
   cmake -S . -B build -G "Visual Studio 17 2022" -A x64
   cmake --build build --config Release
   # 無料版
   cmake -S . -B build-free -G "Visual Studio 17 2022" -A x64 -DSILK_PRO=OFF
   cmake --build build-free --config Release
   ```
3. 生成物: `build/SilkEss_artefacts/Release/VST3/SilkEss.vst3` → `C:\Program Files\Common Files\VST3\` にコピーして DAW / OBS で確認
4. テスト: `ctest --test-dir build -C Release`
5. zip 化して Gumroad/BOOTH(Pro)、KVR・GitHub Releases(Free)にアップ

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
cmake -S . -B build-test -DSILK_BUILD_PLUGIN=OFF && cmake --build build-test && ctest --test-dir build-test
```

## 動作確認(2026-12-03 クラウド環境 / Linux)
- DSP ユニットテスト 18 項目すべて成功
  - 7kHz の大音量 → -8.0dB(Range 8dB で頭打ち)、300Hz → 0.00dB、しきい値未満 → 変化なし
  - Split: 300Hz 成分 0.00dB のまま、8kHz 成分のみ -7.3dB
  - Range=0 で Wide/Split とも入力と一致、Listen で帯域外が -20dB 以下
  - Auto 検出: 入力 20dB 差でも削り量が同じ(-7.28dB / -7.28dB)
  - 最大設定+フルスケールノイズ+モノラルで NaN/発散なし
- JUCE 8.0.4 で Pro 版・Free 版とも VST3 + Standalone のビルド成功(Linux)
- 仮想ディスプレイで Standalone を起動し UI 表示を確認(上のスクショ)
- 未確認: Windows でのビルド、DAW 上で実際の歌声を通した聴感、macOS(AU)

## 公開までのTODO
- [ ] Windows(VS2022)でビルドし、Reaper/Cubase/Studio One・OBS で動作確認
- [ ] 実際の歌ってみた素材で各プリセットを耳で調整(特に Female/Male の Freq と Threshold)
- [ ] プラグイン名「SilkEss」の商標・同名プラグインチェック、`PLUGIN_MANUFACTURER_CODE` を確定
- [ ] Before/After 音源と15秒デモ動画を作る
- [ ] 配布ページ(GitHub Pages)、KVR 登録、Gumroad/BOOTH 出品(DriftDelay とのバンドルも)
- [ ] (任意)ルックアヘッド、M/S 処理、macOS 版(AU 追加・署名・公証)
