# MaeVox — ボーカル用ワンノブ・コンプ(VST3)

![MaeVox](docs/screenshot.png)

## 概要
ノブ1つ(PUSH)を回すだけで、**コンプ(圧縮)+自動メイクアップ(音量補正)+軽い明るさ補正** が連動してかかり、ボーカルがオケの「前に出る」プラグイン。
スレッショルド・レシオ・メイクアップの意味がまだ分からない MIX 初心者でも、PUSH を上げて耳で決めるだけで使える。

| | 無料版(MaeVox Free) | Pro 版(MaeVox) |
|---|---|---|
| PUSH(1ノブ)/ MIX / OUTPUT | ○ | ○ |
| 入出力カーブ表示 | ○ | ○ |
| プリセット6種 | ○(Push・Mix のみ反映) | ○ |
| ATTACK / RELEASE の個別調整 | 8ms / 120ms 固定 | ○ |
| リミッター(CEILING) | – | ○ |
| ゲインリダクション(GR)メーター | – | ○ |

- PUSH 0→100% で: スレッショルド −10→−30dBFS、レシオ 1:1→6:1(ソフトニー 8dB)、4.5kHz ハイシェルフ 0→+4dB
- 自動メイクアップ: ゲインリダクションの約0.8秒平均を戻す(最大 +18dB)。PUSH を上げても音量がほぼ変わらないので、大きさに騙されずに効果を判断できる
- 検出側に 100Hz ハイパス(吹かれ・低域のノイズで潰れすぎない)、ステレオリンク
- レイテンシ 0(先読みなし)。PUSH=0 / MIX=0 で原音と一致。パラメータ変更は約20msで補間
- 負荷: ステレオ処理で CPU 1コアの約0.2%

## 想定ユーザー
- 歌ってみた・宅録ボーカル・弾き語り配信者(MIX を自分でやり始めた人)
- ボカロPのデモ用仮歌、ポッドキャスト・ナレーション収録
- 「コンプの設定が分からない」「かけると音が小さくなって良し悪しが分からない」DTM 初心者

## 集客方法
- **Before/After の 15秒動画**(PUSH を 0→70% に回すだけ。オケの上で声が前に出る)を X / TikTok / Shorts に。「#歌ってみた #MIX #宅録」
- 歌ってみた MIX 界隈向けに「MIX 初心者がまず挿すコンプ」記事・ツイート(SilkEss ディエッサーとセットで紹介)
- KVR Audio の無料プラグイン登録、BOOTH の「VST 無料」、itch.io の Audio tools
- 「ボーカル コンプ 無料」「歌ってみた MIX 無料プラグイン」「vocal compressor free vst」での検索流入
- 既存の SilkEss(ディエッサー)と相互リンク・バンドル

## 売り方と価格案
- 無料版(1ノブ・アタック/リリース固定)で間口を広げる
- Pro 版 買い切り ¥1,200(ローンチ ¥800)/ 海外 $9
- バンドル案: SilkEss + MaeVox「Vocal Starter Bundle」¥2,000
- 運用コストは 0 円(配布は GitHub Releases・BOOTH・itch.io)

## ビルド
### Windows(Visual Studio 2022)
```bat
cmake -S . -B build -G "Visual Studio 17 2022" -A x64
cmake --build build --config Release
ctest --test-dir build -C Release
```
- 無料版: `-DMAEVOX_PRO=OFF` を付けて configure(製品名が「MaeVox Free」になる)
- 成果物: `build/MaeVox_artefacts/Release/VST3/MaeVox.vst3` → `C:\Program Files\Common Files\VST3\` にコピー
- JUCE を手元に持っている場合は `-DFETCHCONTENT_SOURCE_DIR_JUCE=C:/path/to/JUCE`(JUCE 8.0.4 で確認)

### WSL / Linux
```bash
sudo apt install cmake ninja-build g++ libasound2-dev libx11-dev libxrandr-dev libxinerama-dev \
  libxcursor-dev libxext-dev libfreetype-dev libfontconfig1-dev
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build build && ctest --test-dir build
```
※ WSL で作るのは Linux 版 VST3。Windows 用 .vst3 は上の Visual Studio 手順で作る。

### DSPテストだけ(JUCE不要・数秒)
```bash
cmake -S . -B build-test -DMAEVOX_BUILD_PLUGIN=OFF && cmake --build build-test && ctest --test-dir build-test -V
```

## ファイル構成
- `Source/dsp/VocalCompCore.h` — JUCE 非依存の DSP(検出 → ソフトニー → 自動メイクアップ → ハイシェルフ → Mix → リミッター)
- `Source/PluginProcessor.*` — パラメータ7個・プリセット6種・Free/Pro 切替(`-DMAEVOX_PRO`)
- `Source/PluginEditor.*` — ローズ系 UI、大きな PUSH ノブ、入出力カーブ表示、GR メーター(Pro)
- `tests/VocalCompTests.cpp` — DSP テスト
- `deploy.json` — 自動ビルド(無料版)とポートフォリオ掲載
- `store/` — 出品用素材(`listing.md`・`screenshot.png`)

## デプロイ・公開手順
- `deploy.json`(`type: vst`)により、main に push すると GitHub Actions が **無料版(MaeVox Free)** を Windows でビルドし、下書きリリースに zip を置く
- DAW で動作確認 → Releases 画面で Publish → ポートフォリオサイトに自動掲載
- Pro 版は手元で `-DMAEVOX_PRO=ON` でビルドして BOOTH / itch.io で販売(公開リポジトリには置かない)
- 出品文・タグは [`store/listing.md`](store/listing.md)、画面は `store/screenshot.png`

## 動作確認(2026-12-11 クラウド環境 / Linux)
- DSP ユニットテスト 23 項目すべて成功(`tests/VocalCompTests.cpp`)
  - PUSH=0 で原音との最大誤差 2.4e-7、MIX=0 で一致
  - ソフトニーが単調・連続、ニーの外はレシオどおり、PUSH に対して GR が単調増加(PUSH=1・−10dBFS で約15.6dB)
  - 大小の音節の音量差 18.0dB → 7.4dB、大きい声の直後の小さい声が +7.2dB 持ち上がる
  - 一定レベル(−12dBFS)で GR 約10dB でも自動メイクアップで音量差 −0.14dB
  - 明るさ: PUSH=1 で 8kHz +3.7dB / 500Hz ±0dB
  - 50Hz の吹かれは 1kHz より GR が 9dB 少ない(サイドチェーン HPF)
  - アタック 1ms で 4.7ms、30ms で 94.7ms に 90% 到達。リリースも設定どおり
  - リミッター ON(−1dBFS)で突発ピーク+12dB ブーストでもピーク −1.000dBFS
  - 無音・+34dB 入力で NaN なし、パラメータ急変で段差なし、モノラル=ステレオ L、44.1k/96k でも同じ GR
  - 負荷: ステレオ 10秒を約23msで処理(CPU 約0.2%)
- JUCE 8.0.4 で Pro 版・Free 版とも VST3 + Standalone のビルド成功(自分のコードからの警告なし)
- 仮想ディスプレイで Standalone を起動し UI 表示を確認(上のスクショ / 無料版は `docs/screenshot-free.png`)
- 未確認: Windows でのビルド、DAW 上での聴感(実際の歌声での効き方)、macOS(AU)

## 公開までのTODO
- [ ] Windows(VS2022)でビルドし、Reaper / FL Studio / Cubase / Studio One で動作確認(オートメーション・プリセット切替・モノラルトラック)
- [ ] 実際の歌声(男性・女性・ラップ・ささやき)で聴いて、PUSH のカーブ(`curveFor`)・無料版の固定アタック/リリース・プリセットを耳で調整
- [ ] 名前「MaeVox」の商標・同名プラグインチェック
- [ ] Before/After の 15秒動画を作って X / TikTok / Shorts に投稿
- [ ] Actions の下書きリリースを確認して Publish、KVR 登録、BOOTH / itch.io に出品(`store/listing.md`)
