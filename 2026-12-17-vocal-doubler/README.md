# WingVox — ボーカル用ワンノブ・ダブラー(ADT / VST3)

![WingVox](docs/screenshot.png)

## 概要
1本録りのボーカルから「もう1回歌ったような声」を作り、左右に置いて広げるダブラー(ADT: Artificial Double Tracking)。
WIDTH ノブ1つで **ダブルの音量・ピッチの揺れ・タイミングのズレ・左右の広がり** が連動する。原音は真ん中にそのまま(遅れなし)残る。
広げすぎてモノラル再生で声が痩せていないかを確かめる **MONO CHECK ボタンと相関メーター** を無料版から付けた。

| | 無料版(WingVox Free) | Pro 版(WingVox) |
|---|---|---|
| WIDTH(1ノブ)/ OUTPUT | ○ | ○ |
| MONO CHECK・相関メーター・定位の表示 | ○ | ○ |
| プリセット8種 | ○(WIDTH のみ反映) | ○ |
| ダブルの数(VOICES) | 2 固定 | 2 / 4 / 6(音量はそろえる) |
| 音程ずらし(SHIFT) | – | ±12 半音(オクターブ・ハモり風) |
| ローカット(LOW CUT) | 150Hz 固定 | 20〜800Hz |
| 広がり(SPREAD) | WIDTH に連動 | 個別に調整 |

- WIDTH 0→100% で: ダブル音量 0→約 −1.4dB(原音比)、遅れの揺れ幅 ±0.5→±4.5ms、基本の遅れ時間 ×0.8→×1.2(声部ごとに 11〜33ms)、広がり 65→100%
- 揺れはコサイン補間のなめらかな乱数で遅れ時間を動かす方式(=数セントのピッチ揺れ)。声部ごとに別の乱数・別の速さ(0.5〜1.1Hz)なので、モノにまとめても櫛形フィルタの谷が一か所に固定されない
- ダブルは中央成分 (L+R)/2 から作り、ローカット(2次 HPF)+ 9kHz の軽いハイカットで「少し奥」に置く
- SHIFT は 2タップのクロスフェード型ピッチシフト(窓 40ms)。軽いが、大きく混ぜると粒っぽい質感になる(出品文にも明記)
- レイテンシ 0。モノ入力→ステレオ出力、ステレオ→ステレオに対応。パラメータ変更は約20msで補間
- 負荷: 6声部+SHIFT でもステレオ処理で CPU 1コアの約1.4%(2声部ならもっと軽い)

## 想定ユーザー
- 歌ってみた・宅録ボーカル(サビを広く厚くしたいが、ダブルを録る時間・技術がない)
- ボカロP・DTMer のデモ制作、コーラスパートを少ないテイクで厚くしたい人
- ラップのアドリブ・合いの手を左右に散らしたいビートメイカー

## 集客方法
- **Before/After の 15秒動画**(サビで WIDTH を 0→70% に回す。イヤホンで聴くと分かる)を X / TikTok / Shorts に。「#歌ってみた #MIX #宅録」
- 「ダブリング プラグイン 無料」「ボーカル 広げる」「ダブラー 無料」「vocal doubler free vst」での検索流入
- KVR Audio の無料プラグイン登録、BOOTH の「VST 無料」、itch.io の Audio tools
- 既存のボーカル系(SilkEss ディエッサー・MaeVox コンプ)と並べて「ボーカル MIX 3点セット」として紹介。挿す順番(SilkEss → MaeVox → WingVox)の解説ツイート/記事
- モノ互換チェックを前面に出した解説(「広げすぎるとスマホで声が消える」)は MIX 初心者に刺さりやすい

## 売り方と価格案
- 無料版(1ノブ・2声部)で間口を広げる
- Pro 版 買い切り ¥1,000(ローンチ ¥700)/ 海外 $7
- バンドル案: SilkEss + MaeVox + WingVox「Vocal Starter Bundle」¥2,500
- 運用コストは 0 円(配布は GitHub Releases・BOOTH・itch.io)

## ビルド
### Windows(Visual Studio 2022)
```bat
cmake -S . -B build -G "Visual Studio 17 2022" -A x64
cmake --build build --config Release
ctest --test-dir build -C Release
```
- 無料版: `-DWINGVOX_PRO=OFF` を付けて configure(製品名が「WingVox Free」になる)
- 成果物: `build/WingVox_artefacts/Release/VST3/WingVox.vst3` → `C:\Program Files\Common Files\VST3\` にコピー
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
cmake -S . -B build-test -DWINGVOX_BUILD_PLUGIN=OFF -DCMAKE_BUILD_TYPE=Release && cmake --build build-test && ctest --test-dir build-test -V
```

### 出品用スクリーンショットの書き出し(Linux / WSL)
```bash
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release -DWINGVOX_BUILD_SNAPSHOT=ON
cmake --build build --target WingVoxSnapshot
xvfb-run -a build/WingVoxSnapshot_artefacts/Release/WingVoxSnapshot store/screenshot.png 3   # 3 = プリセット番号(Big Hook)
```

## ファイル構成
- `Source/dsp/DoublerCore.h` — JUCE 非依存の DSP(中央成分 → ローカット → 声部ごとの揺れる遅延/ピッチシフト → パン → 原音に加算、相関計測、MONO チェック)
- `Source/PluginProcessor.*` — パラメータ7個・プリセット8種・Free/Pro 切替(`-DWINGVOX_PRO`)
- `Source/PluginEditor.*` — シアン系 UI、大きな WIDTH ノブ、定位の表示(声部が揺れに合わせて動く)、相関メーター、MONO CHECK
- `tests/DoublerTests.cpp` — DSP テスト(29項目)
- `tools/Snapshot.cpp` — 合成音を流した状態の画面を PNG に書き出すツール
- `deploy.json` — 自動ビルド(無料版)とポートフォリオ掲載
- `store/` — 出品用素材(`listing.md`・`screenshot.png`)

## デプロイ・公開手順
- `deploy.json`(`type: vst`)により、main に push すると GitHub Actions が **無料版(WingVox Free)** を Windows でビルドし、下書きリリースに zip を置く
- DAW で動作確認 → Releases 画面で Publish → ポートフォリオサイトに自動掲載
- Pro 版は手元で `-DWINGVOX_PRO=ON` でビルドして BOOTH / itch.io で販売(公開リポジトリには置かない)
- 出品文・タグは [`store/listing.md`](store/listing.md)、画面は `store/screenshot.png`

## 動作確認(2026-12-17 クラウド環境 / Linux)
- DSP ユニットテスト 29 項目すべて成功(`tests/DoublerTests.cpp`)
  - WIDTH=0 で原音と完全一致、原音は遅れない(レイテンシ 0)
  - モノ入力の L/R 相関: WIDTH 30% 0.94 → 60% 0.83 → 100% 0.63(WIDTH に対して単調に広がる。逆相にはならない)
  - モノにまとめても 150Hz〜6kHz の正弦波で最大 −0.97dB しか下がらない(大きな打ち消しなし)
  - ピッチ揺れ: WIDTH 100% で RMS 4.5 セント / 最大 10.6 セント、平均 −0.15 セント(音程はずれない)
  - ダブルの遅れ時間は 44.1k / 48k / 96k で同じ(12.85ms、設計 14.0±2.5ms)
  - ローカット 150Hz でダブルの 50Hz は 1kHz より 19.8dB 小さい
  - 声部数 2 / 4 / 6 の音量差 1.1dB 以内
  - SHIFT +12 / −12 / +4 / +7 半音で、1周期ごとの周波数の最頻値が期待値から ±15 セント以内
  - 無音→無音、+34dB 入力で NaN なし、パラメータ急変で段差なし、reset 後・ブロックサイズ違いで同じ出力、ステレオ入力の定位を保つ
- JUCE 8.0.4 で Pro 版・Free 版とも VST3 + Standalone のビルド成功(自分のコードからの警告なし)
- スナップショットツールで UI 表示を確認(上のスクショ / 無料版は `docs/screenshot-free.png`)
- 未確認: Windows でのビルド、DAW 上での聴感(実際の歌声での自然さ)、macOS(AU)

## 公開までのTODO
- [ ] Windows(VS2022)でビルドし、Reaper / FL Studio / Cubase / Studio One で動作確認(モノラルトラックに挿してステレオになるか・オートメーション・プリセット切替)
- [ ] 実際の歌声(男性・女性・ラップ・ささやき)で聴いて、WIDTH のカーブ(`macroFor`)・声部ごとの遅れ時間(`kVoiceSpecs`)・プリセットを耳で調整
- [ ] SHIFT の音質を確認(粒っぽさが気になる場合は窓の長さ 40ms を調整)
- [ ] 名前「WingVox」の商標・同名プラグインチェック
- [ ] Before/After の 15秒動画を作って X / TikTok / Shorts に投稿
- [ ] Actions の下書きリリースを確認して Publish、KVR 登録、BOOTH / itch.io に出品(`store/listing.md`)
