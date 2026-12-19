# HaloVox — ボーカル用ワンノブ・リバーブ(VST3)

![HaloVox](docs/screenshot.png)

## 概要
歌にかけるためのリバーブ。SPACE ノブ1つで **残響の量・長さ(部屋 → ホール)・プリディレイ・濁り(低域)と刺さり(高域)のカット・ダッキング** がまとめて動く。
「リバーブをかけると歌が奥に引っ込む・こもる」という宅録の悩みに向けて、**歌っている間だけ残響を下げ、歌の切れ目でふわっと戻す(ダッキング)** を無料版から入れた。

| | 無料版(HaloVox Free) | Pro 版(HaloVox) |
|---|---|---|
| SPACE(1ノブ)/ OUTPUT | ○ | ○ |
| 残響の形の表示・ダッキングメーター | ○ | ○ |
| ダッキング・濁り/刺さりの自動カット | ○(SPACE に連動) | ○ |
| プリセット8種 | ○(SPACE のみ反映) | ○ |
| MODE(響きの種類) | Auto 固定 | Auto / Room / Plate / Hall |
| PRE-DELAY | SPACE に連動(8〜45ms) | 0〜200ms |
| DUCK(ダッキング量) | SPACE に連動(30〜60%) | 0〜100% |
| WIDTH(残響の広がり) | SPACE に連動(80〜100%) | 0〜150% |

- SPACE 0→100% で: 残響の音量 0 → −6dB(原音比、50% で約 −14dB)、RT60 0.35 → 3.2 秒、プリディレイ 8 → 45ms、ループ内の高域減衰 9k → 4.5kHz、ローカット 280 → 180Hz、ハイカット 10k → 7kHz
- エンジン: 中央成分 → プリディレイ → オールパス4段で拡散 → 8本の遅延線のフィードバック・ディレイ・ネットワーク(ハウスホルダー行列、遅延線ごとに RT60 から減衰量を計算、ループ内に1次ローパス)→ 2次 HPF×2 + 2次 LPF → M/S で幅 → ダッキング → 原音に加算
- ダッキング: 入力のエンベロープ(アタック 8ms / リリース 60ms)が −42dB を超えると残響を最大 −12dB × DUCK 量まで下げる(戻りは 250ms)
- レイテンシ 0。モノ入力→ステレオ出力、ステレオ→ステレオに対応。パラメータ変更は約20msで補間。SPACE=0 で原音と完全一致
- 負荷: CPU 1コアの約0.3%(48kHz ステレオ)

## 想定ユーザー
- 歌ってみた・宅録ボーカル(DAW 付属のリバーブはパラメータが多すぎて、かけすぎ・こもりがち)
- ボカロP・DTMer のデモ制作(とりあえず歌を「それっぽい空間」に置きたい)
- 弾き語り配信・ASMR の声に薄く空気感を足したい人

## 集客方法
- **Before/After の 15秒動画**(サビで SPACE を回す。ダッキングあり/なしの比較で「歌がこもらない」を見せる)を X / TikTok / Shorts に。「#歌ってみた #MIX #宅録」
- 「リバーブ 無料 ボーカル」「ボーカル リバーブ かけ方」「vocal reverb free vst」での検索流入
- KVR Audio の無料プラグイン登録、BOOTH の「VST 無料」、itch.io の Audio tools
- 既存のボーカル系と並べて **「ボーカル MIX 4点セット」** として紹介: SilkEss(ディエッサー)→ MaeVox(コンプ)→ WingVox(ダブラー)→ HaloVox(リバーブ)。挿す順番の解説記事
- ダッキングの解説(「リバーブで歌が引っ込むのを防ぐ」)は MIX 初心者向けの記事・動画のネタにしやすい

## 売り方と価格案
- 無料版(1ノブ・Auto モード)で間口を広げる
- Pro 版 買い切り ¥1,200(ローンチ ¥800)/ 海外 $8
- バンドル案: SilkEss + MaeVox + WingVox + HaloVox「Vocal Starter Bundle」¥3,000
- 運用コストは 0 円(配布は GitHub Releases・BOOTH・itch.io)

## ビルド
### Windows(Visual Studio 2022)
```bat
cmake -S . -B build -G "Visual Studio 17 2022" -A x64
cmake --build build --config Release
ctest --test-dir build -C Release
```
- 無料版: `-DHALOVOX_PRO=OFF` を付けて configure(製品名が「HaloVox Free」になる)
- 成果物: `build/HaloVox_artefacts/Release/VST3/HaloVox.vst3` → `C:\Program Files\Common Files\VST3\` にコピー
- JUCE を手元に持っている場合は `-DFETCHCONTENT_SOURCE_DIR_JUCE=C:/path/to/JUCE`(JUCE 8.0.4 で確認)

### WSL / Linux
```bash
sudo apt install cmake ninja-build g++ libasound2-dev libx11-dev libxrandr-dev libxinerama-dev \
  libxcursor-dev libxext-dev libfreetype-dev libfontconfig1-dev
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build build -j2 && ctest --test-dir build
```
※ WSL で作るのは Linux 版 VST3。Windows 用 .vst3 は上の Visual Studio 手順で作る。メモリが少ない環境では `-j2` 程度に抑える(LTO のリンクが重い)。

### DSPテストだけ(JUCE不要・数秒)
```bash
cmake -S . -B build-test -DHALOVOX_BUILD_PLUGIN=OFF -DCMAKE_BUILD_TYPE=Release && cmake --build build-test && ctest --test-dir build-test -V
```

### 出品用スクリーンショットの書き出し(Linux / WSL)
```bash
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release -DHALOVOX_BUILD_SNAPSHOT=ON
cmake --build build --target HaloVoxSnapshot
xvfb-run -a build/HaloVoxSnapshot_artefacts/Release/HaloVoxSnapshot store/screenshot.png 3   # 3 = プリセット番号(Ballad Hall)
```

## ファイル構成
- `Source/dsp/ReverbCore.h` — JUCE 非依存の DSP(プリディレイ → 拡散 → 8本 FDN → 濁り/刺さりカット → 幅 → ダッキング)。`macroFor()` が SPACE → 各値の対応表
- `Source/PluginProcessor.*` — パラメータ6個・プリセット8種・Free/Pro 切替(`-DHALOVOX_PRO`)
- `Source/PluginEditor.*` — ラベンダー系 UI、大きな SPACE ノブ、残響の形の表示(プリディレイの隙間・減衰カーブ・ダッキング中の下がり)、ダッキングメーター
- `tests/ReverbTests.cpp` — DSP テスト(27項目)
- `tools/Snapshot.cpp` — 合成音を流した状態の画面を PNG に書き出すツール
- `deploy.json` — 自動ビルド(無料版)とポートフォリオ掲載
- `store/` — 出品用素材(`listing.md`・`screenshot.png`)

## デプロイ・公開手順
- `deploy.json`(`type: vst`)により、main に push すると GitHub Actions が **無料版(HaloVox Free)** を Windows でビルドし、下書きリリースに zip を置く
- DAW で動作確認 → Releases 画面で Publish → ポートフォリオサイトに自動掲載
- Pro 版は手元で `-DHALOVOX_PRO=ON` でビルドして BOOTH / itch.io で販売(公開リポジトリには置かない)
- 出品文・タグは [`store/listing.md`](store/listing.md)、画面は `store/screenshot.png`

## 動作確認(2026-12-20 クラウド環境 / Linux)
- DSP ユニットテスト 27 項目すべて成功(`tests/ReverbTests.cpp`)
  - SPACE=0 で原音と完全一致(レイテンシ 0)
  - RT60(Schroeder 積分の T20 から算出): SPACE 25/50/75/100% で 0.60 / 1.09 / 1.74 / 2.51 秒(設計値の 0.78〜0.85 倍。ループ内の高域減衰で広帯域の値が短めに出る)。SPACE に対して単調に長くなる
  - 44.1k / 48k / 96k で RT60(1.35 / 1.36 / 1.34 秒)と最初の反射の時刻(30.2ms)がそろう
  - プリディレイ: 自動 SPACE 20% → 15.4ms / 90% → 41.3ms、手動 120ms → 119.98ms
  - 残響の 60Hz は 1kHz より −43.7dB、12kHz は −19.9dB(濁り・刺さりのカット)
  - ダッキング 100%: 歌っている間の残響 −11.1dB、歌い終わって 0.5 秒後には −1.1dB まで戻る。DUCK 0% なら下がらない
  - 残響の L/R 相関 0.21(広がる)、WIDTH 0% で 1.00(モノ)
  - Auto / Room / Plate / Hall すべて SPACE 100% で発振せず減衰(末尾/先頭 −129〜−132dB)
  - +6dB のノイズ 10秒で NaN なし、ブロックサイズ 64 / 512 で同じ出力、reset 後は無音、SPACE 急変で段差なし
  - SPACE 50% の残響は原音より −19.7dB(歌を覆わない)
- JUCE 8.0.4 で Pro 版・Free 版とも VST3 + Standalone のビルド成功(自分のコードからの警告なし)
- スナップショットツールで UI 表示を確認(上のスクショ / 無料版は `docs/screenshot-free.png`)
- 未確認: Windows でのビルド、DAW 上での聴感(実際の歌声での響きの自然さ・金属っぽさ)、macOS(AU)

## 公開までのTODO
- [ ] Windows(VS2022)でビルドし、Reaper / FL Studio / Cubase / Studio One で動作確認(モノラルトラック→ステレオ、オートメーション、プリセット切替、テール(5秒)が切れないか)
- [ ] 実際の歌声(男性・女性・ラップ・ささやき)で聴いて、`macroFor()` のカーブ・モードごとの部屋の大きさ(`modeSpec`)・ダッキングのしきい値(−42dB)とプリセットを耳で調整
- [ ] 長い残響で金属っぽい響き(遅延線の周期感)が気になる場合は、遅延線の長さに小さな揺らぎ(モジュレーション)を足す
- [ ] 名前「HaloVox」の商標・同名プラグインチェック
- [ ] Before/After(ダッキングあり/なし)の 15秒動画を作って X / TikTok / Shorts に投稿
- [ ] Actions の下書きリリースを確認して Publish、KVR 登録、BOOTH / itch.io に出品(`store/listing.md`)
