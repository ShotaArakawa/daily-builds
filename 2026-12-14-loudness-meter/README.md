# LoudNavi — 配信向けラウドネスメーター(VST3)

![LoudNavi](docs/screenshot.png)

## 概要
曲の **LUFS(インテグレーテッド / ショートターム / モーメンタリ)とトゥルーピーク** を大きな数字で表示し、
YouTube・Spotify などの目標値と比べて「あと何 dB 大きい/小さいか」「配信先で何 dB 下げられそうか」をひと目で分かるようにしたメーター。
マスターバスに挿して曲を最後まで流すだけで使える。音は一切変えない(素通し)。

| | 無料版(LoudNavi Free) | Pro 版(LoudNavi) |
|---|---|---|
| インテグレーテッド / ショートターム / モーメンタリ LUFS(最大値つき) | ○ | ○ |
| トゥルーピーク(dBTP、目標超えで赤表示) | ○ | ○ |
| 目標との差・色分け(±1 LU 緑 / ±3 LU 黄 / それ以上 赤)、目標バー | ○(-14 LUFS / -1 dBTP 固定) | ○ |
| 配信先プリセット(YouTube / Spotify / Apple Music / Amazon Music / Podcast / Broadcast R128 / Club) | – | ○ |
| ラウドネスレンジ(LRA) | – | ○ |
| ショートタームの履歴グラフ(直近2分) | – | ○ |
| リファレンス比較(お手本の曲を SET REF → 自分の曲との差を表示、プロジェクトに保存) | – | ○ |
| 再生開始で自動リセット / RESET ボタン | ○ | ○ |

- 計測は ITU-R BS.1770-4 / EBU R128 に準拠(K 特性、400ms / 3s 窓、絶対ゲート -70 LUFS・相対ゲート -10 LU)
- LRA は EBU Tech 3342(ショートターム値・相対ゲート -20 LU・10〜95 パーセンタイル)
- トゥルーピークは 4 倍オーバーサンプリング(88.2kHz 以上は 2 倍、176.4kHz 以上は等倍)
- ヒストグラム方式なので何時間計測してもメモリが増えない。CPU 負荷はステレオで約 0.5%
- 目標値は各サービスが公開している推奨値・ノーマライズ基準の目安。仕様は変わることがあるので最新情報も確認する

## 想定ユーザー
- 歌ってみた MIX・宅録・ボカロP(YouTube / サブスク配信に上げる人)
- ゲーム実況・ポッドキャスト・配信者(Podcast プリセット)
- 「LUFS って何?」「配信すると音が小さくなる/大きすぎて下げられる」と悩む DTM 初心者

## 集客方法
- 「LUFS メーター 無料」「ラウドネス 測り方」「YouTube 音量 -14」での検索流入(BOOTH・itch.io・KVR の商品ページ+解説ツイート)
- KVR Audio の無料プラグイン登録、BOOTH の「VST 無料」、itch.io の Audio tools
- 「YouTube に上げる前にこれだけ見て」系の 15 秒動画(曲を流す → -9.8 LUFS 赤 → 「約 4 dB 下げられる」表示)を X / TikTok / Shorts に
- MaeVox(ボーカルコンプ)・SilkEss(ディエッサー)・KeyTempo(Web)から相互リンク。「歌ってみた MIX セット」として紹介

## 売り方と価格案
- 無料版(-14 LUFS 固定、主要な数値は全部見られる)で間口を広げる
- Pro 版 買い切り ¥1,000(ローンチ ¥700)/ 海外 $7
- バンドル案: MaeVox + SilkEss + LoudNavi「Vocal Mix Starter Bundle」¥2,500
- 運用コストは 0 円(配布は GitHub Releases・BOOTH・itch.io)

## ビルド
### Windows(Visual Studio 2022)
```bat
cmake -S . -B build -G "Visual Studio 17 2022" -A x64
cmake --build build --config Release
ctest --test-dir build -C Release
```
- 無料版: `-DLOUDNAVI_PRO=OFF` を付けて configure(製品名が「LoudNavi Free」になる)
- 成果物: `build/LoudNavi_artefacts/Release/VST3/LoudNavi.vst3` → `C:\Program Files\Common Files\VST3\` にコピー
- JUCE を手元に持っている場合は `-DFETCHCONTENT_SOURCE_DIR_JUCE=C:/path/to/JUCE`(JUCE 8.0.4 で確認)

### WSL / Linux
```bash
sudo apt install cmake ninja-build g++ libasound2-dev libx11-dev libxrandr-dev libxinerama-dev \
  libxcursor-dev libxext-dev libfreetype-dev libfontconfig1-dev
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build build && ctest --test-dir build
```
※ WSL で作るのは Linux 版 VST3。Windows 用 .vst3 は上の Visual Studio 手順で作る。

### 計測テストだけ(JUCE不要・十数秒)
```bash
cmake -S . -B build-test -DLOUDNAVI_BUILD_PLUGIN=OFF && cmake --build build-test && ctest --test-dir build-test -V
```

### 出品用スクリーンショットの書き出し(Linux)
```bash
cmake -S . -B build-snap -G Ninja -DCMAKE_BUILD_TYPE=Release -DLOUDNAVI_BUILD_SNAPSHOT=ON -DLOUDNAVI_BUILD_TESTS=OFF
cmake --build build-snap --target LoudNaviSnapshot
xvfb-run -a ./build-snap/LoudNaviSnapshot_artefacts/Release/LoudNaviSnapshot store/screenshot.png
```
合成した音を約 95 秒ぶん流し込んだ状態の画面を 2 倍解像度で PNG にする(`-DLOUDNAVI_PRO=OFF` で無料版の画面)。

## ファイル構成
- `Source/dsp/LoudnessCore.h` — JUCE 非依存の計測部(K 特性・ゲーティング・LRA・トゥルーピーク・配信先プリセット)
- `Source/PluginProcessor.*` — パラメータ2個(Target / Auto Reset)、履歴リング、リファレンス保存、Free/Pro 切替(`-DLOUDNAVI_PRO`)
- `Source/PluginEditor.*` — シアン系 UI、大きなインテグレーテッド表示、目標バー、履歴グラフ(Pro)
- `tests/LoudnessTests.cpp` — 計測テスト(EBU Tech 3341 / 3342 のテストケースを再現)
- `tools/Snapshot.cpp` — 出品用スクリーンショット書き出し
- `deploy.json` — 自動ビルド(無料版)とポートフォリオ掲載
- `store/` — 出品用素材(`listing.md`・`screenshot.png`)

## デプロイ・公開手順
- `deploy.json`(`type: vst`)により、main に push すると GitHub Actions が **無料版(LoudNavi Free)** を Windows でビルドし、下書きリリースに zip を置く
- DAW で動作確認 → Releases 画面で Publish → ポートフォリオサイトに自動掲載
- Pro 版は手元で `-DLOUDNAVI_PRO=ON` でビルドして BOOTH / itch.io で販売(公開リポジトリには置かない)
- 出品文・タグは [`store/listing.md`](store/listing.md)、画面は `store/screenshot.png`

## 動作確認(2026-12-14 クラウド環境 / Linux)
- 計測テスト 26 項目すべて成功(`tests/LoudnessTests.cpp`)
  - K 特性の係数が BS.1770 の 48kHz 規格値と 1e-8 以内で一致
  - EBU Tech 3341 ケース1〜4(1kHz -23 / -33 dBFS、相対ゲート、絶対+相対ゲート)→ すべて ±0.02 LU 以内
  - 44.1 / 88.2 / 96 / 192kHz でも -23.0 ±0.02、モノラルはステレオより 3.01 LU 小さい
  - EBU Tech 3342 ケース1〜4(LRA 10 / 5 / 20 / 15 LU)→ すべて ±0.01 LU
  - トゥルーピーク: fs/4・45° のサイン(サンプルピーク -9.03)→ -5.91 dBTP(真値 -6.02、規格の許容 +0.2/-0.4 内)、9.5kHz でも -0.91(真値 -0.92)
  - ブロック長 1 / 64 / 4096 で結果が完全一致、無音で NaN なし、1 時間計測でも値が安定、リセット・履歴・目標差
  - 負荷: ステレオ 10 秒を約 48ms で計測(CPU 約 0.5%)
- JUCE 8.0.4 で Pro 版・Free 版とも VST3 + Standalone のビルド成功(自分のコードからの警告なし)
- スナップショットツールで UI を描画して確認(上のスクショ / 無料版は `docs/screenshot-free.png`)
- 未確認: Windows でのビルド、DAW 上での動作(自動リセット・オートメーション・状態保存)、市販の計測器との実曲での突き合わせ、macOS(AU)

## 公開までのTODO
- [ ] Windows(VS2022)でビルドし、Reaper / FL Studio / Cubase / Studio One のマスターに挿して確認(再生開始の自動リセット、モノラルトラック、プロジェクト保存でリファレンスが残るか)
- [ ] 手持ちの曲を数曲、DAW 付属のラウドネスメーター等と並べて値が ±0.1 LU で合うか確認
- [ ] 各配信サービスの最新の推奨値を確認して `targetPresets` を更新(必要ならプリセット追加)
- [ ] 名前「LoudNavi」の商標・同名プラグインチェック
- [ ] 「YouTube に上げる前に」15 秒動画を作って X / TikTok / Shorts に投稿
- [ ] Actions の下書きリリースを確認して Publish、KVR 登録、BOOTH / itch.io に出品(`store/listing.md`)
