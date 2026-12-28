# Zuun — ワンノブ・ローエンド(スマホでも聞こえる低音)(VST3)

![Zuun](docs/screenshot.png)

## 概要
ベースやキックに **倍音(2・3・4倍音)とサブ(1オクターブ下)を ZUUN ノブ1つで足す** プラグイン。
スマホ・ノートPCのスピーカーは 100Hz より下をほとんど鳴らせないので、ヘッドホンでは太いベースが消えてしまう。Zuun は低域から倍音を作って足すので、小さいスピーカーでも低音の存在が分かる。サブは大きいスピーカー・イヤホンでの重さに効く。
原音はそのまま残し、足りない成分だけを足す(ZUUN 0% なら原音とビット一致)。最後に先読みリミッター(−0.3dBFS)が入るので割れない。
**PHONE** ボタンでスマホのスピーカー相当(220Hz より下を切る)で聴けるので、効果がその場で分かる。

| | 無料版(Zuun Free) | Pro 版(Zuun) |
|---|---|---|
| ZUUN(1ノブ)/ OUTPUT / BEFORE・AFTER / PHONE | ○ | ○ |
| 流れる表示(低域・倍音・サブ・リミッター)/ リミッター | ○ | ○ |
| プリセット9種 | ○(ZUUN のみ反映) | ○ |
| FREQ(低音として扱う上限 40〜250Hz) | 100Hz 固定 | ○ |
| SUB / HARM(サブと倍音の割合) | 40 / 60 固定 | ○ |
| MONO BELOW(モノ化の幅 OFF〜300Hz) | 100Hz 固定 | ○ |

- しくみ:
  1. 中央(M)の低域を LR4 ローパス(FREQ)で取り出す
  2. 倍音: 低域を包絡(瞬時に上がり 100ms で下がる)で割って ±1 にそろえ、チェビシェフ多項式 T2/T3/T4(0.55 / 0.35 / 0.18)で倍音を作り、包絡を掛け直す → **入力レベルに依存しない**。FREQ×0.9 のハイパスと 3kHz のローパスで帯域を整える
  3. サブ: 低域のゼロクロス(ヒステリシス付き)ごとに符号を反転する「フリップフロップ」を掛けて 1オクターブ下を作り、ローパス(FREQ×0.55、30〜80Hz)と 22Hz ハイパスで丸める
  4. 足す量 = ZUUN × (CHARACTER × 倍音 + (1 − CHARACTER) × 1.1 × サブ)。低域が −60dBFS 未満ならゲートで足さない。足す成分はモノ(センター)
  5. 低域のモノ化: サイド(S)を MONO 周波数の LR4 ハイパスに通す
  6. 先読み 1.5ms のピークリミッター(窓の最小値 + 同じ長さの移動平均で、天井を必ず守る / 戻り 80ms)
  7. BEFORE は遅延をそろえた原音、PHONE はリミッターの後ろ(BEFORE/AFTER の比較にも効く)。どちらも 10ms のクロスフェード
- レイテンシ: 1.5ms(48kHz で 71 サンプル。ホストに報告するので自動で補正される)
- モノ→モノ、モノ→ステレオ、ステレオ→ステレオ
- 負荷: 48kHz ステレオで実時間の約150倍速(CPU 1コアの1%未満)

## 想定ユーザー
- ビートメイカー(Hip-hop / Lo-fi / EDM / Trap)で、808 やベースがスマホで聞こえない人
- TikTok・Shorts・Reels 向けに音源を作る人(視聴者の多くがスマホのスピーカーで聴く)
- 宅録・DTM 初心者で「ミックスの低音が出ない」「スマホで聴くとスカスカ」と悩んでいる人

## 集客方法
- 「低音 強調 プラグイン 無料」「サブベース 足す」「スマホ 低音 聞こえない ミックス」「free bass enhancer vst」の検索流入
- **スマホ再生の Before/After 動画**: スマホのスピーカーで再生しているところを撮り、ZUUN 0% → 70% で低音が聞こえ始める 10秒動画(PHONE ボタンの画面も映す)。「#DTM #ビートメイク #808」で TikTok / Shorts / X
- KVR Audio の無料プラグイン登録(Bass Enhancer)、BOOTH「VST 無料」、itch.io の Audio tools
- NoriPump(ポンプ)・Hajiki(トランジェント)・HazeFi(Lo-fi)と並べた「ビートメイカー向けワンノブ」シリーズとして紹介

## 売り方と価格案
- 無料版(ZUUN 1ノブ + PHONE)で間口を広げる。「スマホで聞こえない」はほぼこれで解決
- Pro 版 買い切り ¥1,000(ローンチ ¥700)/ 海外 $7。帯域・倍音とサブの割合・モノ化の幅で差をつける
- バンドル案: NoriPump + Hajiki + Zuun「Beat Maker Starter」¥2,400
- 運用コストは 0 円(配布は GitHub Releases・BOOTH・itch.io)

## ビルド
### Windows(Visual Studio 2022)
```bat
cmake -S . -B build -G "Visual Studio 17 2022" -A x64
cmake --build build --config Release
ctest --test-dir build -C Release
```
- 無料版: `-DZUUN_PRO=OFF` を付けて configure(製品名が「Zuun Free」になる)
- 成果物: `build/Zuun_artefacts/Release/VST3/Zuun.vst3` → `C:\Program Files\Common Files\VST3\` にコピー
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
cmake -S . -B build-test -DZUUN_BUILD_PLUGIN=OFF -DCMAKE_BUILD_TYPE=Release && cmake --build build-test && ctest --test-dir build-test -V
```

### 出品用スクリーンショットの書き出し(Linux / WSL)
```bash
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release -DZUUN_BUILD_SNAPSHOT=ON
cmake --build build --target ZuunSnapshot
xvfb-run -a build/ZuunSnapshot_artefacts/Release/ZuunSnapshot store/screenshot.png          # 引数なし = ZUUN 70%
xvfb-run -a build/ZuunSnapshot_artefacts/Release/ZuunSnapshot phone.png 1 phone             # 1 = プリセット番号、3つ目の引数で PHONE ON
```

## ファイル構成
- `Source/dsp/LowCore.h` — JUCE 非依存の DSP(低域の抽出 → 倍音・サブの生成 → 低域のモノ化 → 先読みリミッター、BEFORE/AFTER・PHONE)
- `Source/PluginProcessor.*` — パラメータ7個・プリセット9種・表示用の履歴・Free/Pro 切替(`-DZUUN_PRO`)・レイテンシ報告
- `Source/PluginEditor.*` — 紫×青の UI、低音に合わせて揺れる大きな ZUUN ノブ、流れる表示、BEFORE/AFTER・PHONE ボタン
- `tests/LowTests.cpp` — DSP テスト(36項目)
- `tools/Snapshot.cpp` — 合成のキック + ベースを流した直後の画面を PNG に書き出すツール
- `deploy.json` — 自動ビルド(無料版)とポートフォリオ掲載
- `store/` — 出品用素材(`listing.md`・`screenshot.png`)

## デプロイ・公開手順
- `deploy.json`(`type: vst`)により、main に push すると GitHub Actions が **無料版(Zuun Free)** を Windows でビルドし、下書きリリースに zip を置く
- DAW で動作確認 → Releases 画面で Publish → ポートフォリオサイトに自動掲載
- Pro 版は手元で `-DZUUN_PRO=ON` でビルドして BOOTH / itch.io で販売(公開リポジトリには置かない)
- 出品文・タグは [`store/listing.md`](store/listing.md)、画面は `store/screenshot.png`

## 動作確認(2026-12-29 クラウド環境 / Linux)
- DSP ユニットテスト 36 項目すべて成功(`tests/LowTests.cpp`)
  - ZUUN 0% と BEFORE は原音(遅延 71 サンプル)とビット一致(モノ素材 / MONO OFF のステレオ素材)
  - 50Hz のサインに倍音のみ 100%: 2倍音 −9.4dB・3倍音 −10.7dB(基音比)、スマホ帯域(220Hz〜)が +31dB、基音は −0.05dB
  - −30dB と −6dB の入力で倍音の比が同じ(−8.02 / −8.02dB)
  - 80Hz にサブのみ 100%: 40Hz が基音の −7.6dB(副産物の 120Hz は −37dB)。標準設定で倍音 −12.3dB・サブ −13.3dB
  - 1kHz のサインは ±0.000dB(高域は触らない)
  - リミッター: 0.99 の 50Hz + ZUUN 100%、大きなノイズ + OUTPUT +12dB でもピーク 0.9661(−0.3dBFS)以下、急に 14dB 上がっても段差なし、−20dB の素材ではかからない
  - MONO 150Hz で逆相の 50Hz が −38dB、2kHz のステレオ感はそのまま。足した低音は左右で完全に同じ
  - 無音は無音、−90dB のノイズには何も足さない
  - BEFORE/AFTER・PHONE の切替で段差なし。PHONE ON で 50Hz −51dB・1kHz −0.02dB
  - 44.1k / 48k / 96k で倍音の量が同じ、ブロックサイズ 1 と 512 で一致、モノ/ステレオ一致、FREQ の効き
  - ランダムなパラメータ・インパルス・DC・極小値・過大入力で NaN/Inf なし、実時間の約150倍速
- JUCE 8.0.4 で Pro 版・Free 版とも VST3 + Standalone のビルド成功(自分のコードからの警告なし)。Free 版は deploy.json と同じ `-DZUUN_PRO=OFF -DZUUN_BUILD_TESTS=OFF` で確認
- スナップショットツールで UI 表示を確認(上のスクショ / PHONE ON は `docs/screenshot-phone.png` / 無料版は `docs/screenshot-free.png`)
- 未確認: Windows でのビルド、DAW 上での動作、実際のベース・808 素材での聴感、実機のスマホでの聞こえ方、macOS(AU)

## 公開までのTODO
- [ ] Windows(VS2022)でビルドし、Reaper / FL Studio / Ableton Live / Cubase / Studio One で動作確認(レイテンシ補正・オートメーション・プリセット・BEFORE/AFTER・PHONE、モノラルトラック)
- [ ] 実際のベース・808・キックで ZUUN のカーブ、倍音の配合(T2/T3/T4)、サブの追従(速いフレーズ・和音のベースで暴れないか)を耳で調整
- [ ] 書き出した音源を実機のスマホで再生して効果を確認(PHONE の 220Hz が実感に近いか)
- [ ] 同名プラグインのチェック(「Zuun」)
- [ ] スマホ再生の Before/After 10秒動画を撮って投稿
- [ ] Releases で Publish → KVR 登録、BOOTH / itch.io に出品(`store/listing.md`)、Pro 版は手元でビルドして BOOTH へ
- [ ] (任意)PHONE を ON のまま書き出さないよう、Standalone 以外では再生停止で自動 OFF にする案
