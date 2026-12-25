# Hajiki — ドラム用ワンノブ・トランジェントシェイパー(VST3)

![Hajiki](docs/screenshot.png)

## 概要
ドラムの **アタック(鳴り始め)を「立てる↔丸める」を PUNCH ノブ1つで** 調整するプラグイン。右に回すとアタックが立って余韻は少し締まり、左に回すとアタックが丸まって余韻が少し伸びる。
検出は dB の「差」(速い包絡と遅い包絡の比)で行うので、**入力が −40dB でも 0dB でも同じかかり方**。スレッショルドを合わせる必要がない。
BEFORE / AFTER ボタンで原音とかけた音を 10ms のクロスフェードで切り替えて聴き比べられる。

| | 無料版(Hajiki Free) | Pro 版(Hajiki) |
|---|---|---|
| PUNCH(1ノブ)/ OUTPUT / BEFORE・AFTER | ○ | ○ |
| ゲインの流れる表示(持ち上げ=朱 / 下げ=青) | ○ | ○ |
| プリセット9種 | ○(PUNCH のみ反映) | ○ |
| ATTACK / SUSTAIN 個別(PUNCH に足し込み) | − | ○ |
| SPEED(アタックとみなす長さ 5〜42ms) | 15ms 固定 | ○ |
| FOCUS(FULL / LOW だけ / HIGH だけ、40Hz〜8kHz) | FULL のみ | ○ |
| MIX(パラレル) | 100% 固定 | ○ |

- しくみ: ベース包絡 env(瞬時に上がり 60ms で下がる)、slow(env を 15ms でゆっくり追う)、hold(env より遅く 250ms で下がる)を作り、
  アタック量 = dB(env) − dB(slow)、サステイン量 = dB(hold) − dB(env)。ゲイン[dB] = ATTACK × アタック量 + 0.8 × SUSTAIN × サステイン量
- 上限: アタック ±15dB、サステイン ±12dB。低音の周期ごとの揺れ(〜1.5dB)は不感帯で無視するので、ベースやパッドに挿してもほぼ触らない
- −60dBFS より小さい音(ノイズの床・無音)は持ち上げない(12dB かけてなめらかにゲート)
- FOCUS: 2次ローパス(TPT SVF)で分け、片側だけにゲインをかける(高域 = 原音 − 低域 なので、ゲイン 0 なら原音に完全に戻る)
- レイテンシ 0(先読みなし)。左右は同じゲイン(ステレオリンク)。モノ→モノ、モノ→ステレオ、ステレオ→ステレオ
- 負荷: 48kHz ステレオで実時間の約400倍速(CPU 1コアの約0.25%)

## 想定ユーザー
- ビートメイカー(Hip-hop / Lo-fi / EDM)で、サンプルのドラムを前に出したい・ループのアタックを整えたい人
- 宅録ドラム・打ち込みドラムで「キックが埋もれる」「スネアがぼやける」「ルームが鳴りすぎ」に困っている DTMer
- コンプのアタック/リリースの調整が難しいと感じている初心者(PUNCH を回すだけ)

## 集客方法
- 「トランジェントシェイパー 無料」「ドラム 前に出す」「キック 埋もれる」「free transient shaper vst」の検索流入
- **TikTok / Shorts / X のドラム Before/After**: 8小節のドラムループで BEFORE/AFTER を交互に切り替える 10秒動画(画面のゲイン表示が打点ごとに跳ねるのが映える)。「#DTM #ドラム #ビートメイク」
- KVR Audio の無料プラグイン登録(Dynamics / Transient)、BOOTH「VST 無料」、itch.io の Audio tools
- 既存の NoriPump(ポンプ)・HazeFi(Lo-fi)と並べた「ビートメイカー向けワンノブ」シリーズとして紹介

## 売り方と価格案
- 無料版(PUNCH 1ノブ)で間口を広げる。ほとんどの「アタックを立てたい」はこれで足りる
- Pro 版 買い切り ¥1,000(ローンチ ¥700)/ 海外 $7。キックの胴だけ(LOW)・スネアのスナッピーだけ(HIGH)・パラレル(MIX)で差をつける
- バンドル案: NoriPump + Hajiki「Beat Maker Starter」¥1,800
- 運用コストは 0 円(配布は GitHub Releases・BOOTH・itch.io)

## ビルド
### Windows(Visual Studio 2022)
```bat
cmake -S . -B build -G "Visual Studio 17 2022" -A x64
cmake --build build --config Release
ctest --test-dir build -C Release
```
- 無料版: `-DHAJIKI_PRO=OFF` を付けて configure(製品名が「Hajiki Free」になる)
- 成果物: `build/Hajiki_artefacts/Release/VST3/Hajiki.vst3` → `C:\Program Files\Common Files\VST3\` にコピー
- JUCE を手元に持っている場合は `-DFETCHCONTENT_SOURCE_DIR_JUCE=C:/path/to/JUCE`(JUCE 8.0.4 で確認)

### WSL / Linux
```bash
sudo apt install cmake ninja-build g++ libasound2-dev libx11-dev libxrandr-dev libxinerama-dev \
  libxcursor-dev libxcomposite-dev libxext-dev libfreetype-dev libfontconfig1-dev
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build build -j2 && ctest --test-dir build
```
※ WSL で作るのは Linux 版 VST3。Windows 用 .vst3 は上の Visual Studio 手順で作る。メモリが少ない環境では `-j2` 程度に抑える(LTO のリンクが重い)。

### DSPテストだけ(JUCE不要・数秒)
```bash
cmake -S . -B build-test -DHAJIKI_BUILD_PLUGIN=OFF -DCMAKE_BUILD_TYPE=Release && cmake --build build-test && ctest --test-dir build-test -V
```

### 出品用スクリーンショットの書き出し(Linux / WSL)
```bash
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release -DHAJIKI_BUILD_SNAPSHOT=ON
cmake --build build --target HajikiSnapshot
xvfb-run -a build/HajikiSnapshot_artefacts/Release/HajikiSnapshot store/screenshot.png      # 引数なし = PUNCH +70%
xvfb-run -a build/HajikiSnapshot_artefacts/Release/HajikiSnapshot snare.png 2               # 2 = プリセット番号(Snare Crack)
```

## ファイル構成
- `Source/dsp/ShaperCore.h` — JUCE 非依存の DSP(包絡3本 → アタック量/サステイン量 → ゲイン、FOCUS の帯域分割、BEFORE/AFTER クロスフェード)
- `Source/PluginProcessor.*` — パラメータ9個・プリセット9種・表示用の履歴・Free/Pro 切替(`-DHAJIKI_PRO`)
- `Source/PluginEditor.*` — 朱色系 UI、大きな PUNCH ノブ(打点で「はじく」)、ゲインの流れる表示、BEFORE/AFTER ボタン
- `tests/ShaperTests.cpp` — DSP テスト(32項目)
- `tools/Snapshot.cpp` — 合成ドラムを流した直後の画面を PNG に書き出すツール
- `deploy.json` — 自動ビルド(無料版)とポートフォリオ掲載
- `store/` — 出品用素材(`listing.md`・`screenshot.png`)

## デプロイ・公開手順
- `deploy.json`(`type: vst`)により、main に push すると GitHub Actions が **無料版(Hajiki Free)** を Windows でビルドし、下書きリリースに zip を置く
- DAW で動作確認 → Releases 画面で Publish → ポートフォリオサイトに自動掲載
- Pro 版は手元で `-DHAJIKI_PRO=ON` でビルドして BOOTH / itch.io で販売(公開リポジトリには置かない)
- 出品文・タグは [`store/listing.md`](store/listing.md)、画面は `store/screenshot.png`

## 動作確認(2026-12-26 クラウド環境 / Linux)
- DSP ユニットテスト 32 項目すべて成功(`tests/ShaperTests.cpp`)
  - ATTACK 0 / SUSTAIN 0、BEFORE、MIX 0% で原音とビット一致(レイテンシ 0)
  - 合成キックで ATTACK +100% は鳴り始め +14.4dB、−100% は −14.4dB、150ms 後には 0.00dB に戻る
  - レベル非依存: −30dB と −6dB、−40dB と 0dB の入力でゲインの動きの差 0.0000dB
  - SUSTAIN ±100% で 200ms 後の余韻が ±7.4dB、SUSTAIN だけならアタックは触らない
  - 40 / 60 / 110 / 1000Hz の一定のサインはゲイン ±0.00dB(ベース・パッドを壊さない)、−90dB のノイズは持ち上げない
  - FOCUS LOW は 6kHz を −0.01dB(触らない)、HIGH は +8.4dB。ゲイン 0 なら分割しても原音に完全に戻る
  - AFTER→BEFORE の切替で段差なし、OUTPUT +6dB で 1.995 倍
  - 44.1kHz / 96kHz で同じかかり方(+14.40 / +14.42dB)、ブロックサイズ 1 と 512 で一致、モノ/ステレオ一致、左右のゲインが常に同じ
  - SPEED 速い/標準/遅いで +3dB 以上の時間が 6.2 / 12.8 / 28.9ms、140BPM の16分連打でも毎回 +4.6dB 以上
  - ランダムなパラメータ・インパルス・DC・極小値で NaN/Inf なし、ゲインは上限内
- JUCE 8.0.4 で Pro 版・Free 版とも VST3 + Standalone のビルド成功(自分のコードからの警告なし)。Free 版は deploy.json と同じ `-DHAJIKI_PRO=OFF -DHAJIKI_BUILD_TESTS=OFF` で確認
- スナップショットツールで UI 表示を確認(上のスクショ / 無料版は `docs/screenshot-free.png`)
- 未確認: Windows でのビルド、DAW 上での動作、実際のドラム素材での聴感、macOS(AU)

## 公開までのTODO
- [ ] Windows(VS2022)でビルドし、Reaper / FL Studio / Ableton Live / Cubase / Studio One で動作確認(オートメーション・プリセット切替・BEFORE/AFTER、モノラルトラック)
- [ ] 実際のドラム(キック・スネア・ループ・ルームマイク)で PUNCH のカーブ、SUSTAIN の強さ(0.8)、ゲート −60dB を耳で調整
- [ ] 同名プラグインのチェック(「Hajiki」)
- [ ] BEFORE/AFTER の 10秒動画を撮って投稿
- [ ] Releases で Publish → KVR 登録、BOOTH / itch.io に出品(`store/listing.md`)、Pro 版は手元でビルドして BOOTH へ
- [ ] (任意)先読み(数 ms のレイテンシ)で最初の1波から持ち上げる「LOOKAHEAD」を Pro に追加
