# NoriPump — ワンノブ・ポンプ(サイドチェイン風ダッキング / VST3)

![NoriPump](docs/screenshot.png)

## 概要
BPM に合わせて音量を周期的に下げ、**キックをサイドチェインに送らなくても「ポンプ感」(ノリ)を出す** プラグイン。
PUMP ノブ1つで **ダッキングの深さと戻りの長さ** が一緒に動く。カーブは SMOOTH / PUNCH / HARD の3種。
DAW の再生位置(拍)に合わせて動き、止まっているときはその BPM で自走するので、ループ再生やプレビューでもずれない。

| | 無料版(NoriPump Free) | Pro 版(NoriPump) |
|---|---|---|
| PUMP(1ノブ)/ OUTPUT | ○ | ○ |
| カーブ SMOOTH / PUNCH / HARD | ○ | ○ |
| カーブ表示・今の位置と下がり量の表示 | ○ | ○ |
| プリセット8種 | ○(PUMP・CURVE のみ反映) | ○ |
| RATE(拍の長さ) | 1/4 固定 | 1/1・1/2・1/4・1/8・1/16・1/4T・1/8T・1/4. |
| CUSTOM カーブ(ドラッグで描く / HOLD・RELEASE・TENSION) | − | ○ |
| LOW ONLY(指定周波数より下だけダッキング、40〜400Hz) | − | ○ |

- PUMP 0→100%: 深さ 0 → −26dB(50% で約 −6.5dB)、戻りの長さは 0.7 → 1.2 倍
- カーブ: SMOOTH(半コサインでなめらかに戻る)/ PUNCH(すぐ戻り始める、キックのサイドチェインらしい形)/ HARD(周期の約22%下がったまま粘ってから戻る)
- クリック対策: 下がり始めは 1.5〜4ms の smoothstep、さらにゲインを 0.5ms でならす。周期の終わりまでに必ず戻りきる
- LOW ONLY: Linkwitz-Riley 4次(バターワース2次×2)で2帯域に分け、低域だけにゲインをかけて足し戻す。切替は 20ms のクロスフェード
- レイテンシ 0。モノ→モノ、モノ→ステレオ、ステレオ→ステレオに対応。左右は同じゲイン(モノ互換)
- 負荷: CPU 1コアの約0.2%(48kHz ステレオ、LOW ONLY あり)

## 想定ユーザー
- EDM / Future Bass / Lo-fi / Hip-hop のビートメイカー(パッド・コード・ベースを揺らしたい)
- DTM 初心者(サイドチェインのルーティングがわからない・DAW 付属のコンプでは思った形にならない)
- 歌ってみたのオケを作る人、配信用 BGM を作る人

## 集客方法
- 「サイドチェイン 無料 プラグイン」「サイドチェイン やり方」「ポンプ感 出し方」「free sidechain vst」での検索流入
- **TikTok / Shorts / X のビート制作デモ**: 1本のコードパッドに挿して PUMP を 0 → 80% に回す 10秒動画(画面のカーブが拍に合わせて動くのが映える)。「#DTM #ビートメイク #FutureBass」
- KVR Audio の無料プラグイン登録(Dynamics / Volume shaper)、BOOTH「VST 無料」、itch.io の Audio tools
- 「キック無しでサイドチェイン」「ベースだけ揺らす(LOW ONLY)」の解説記事・動画は初心者向けのネタにしやすい
- 既存の HazeFi(ワンノブ Lo-fi)と組み合わせた「Lo-fi ビートの作り方」紹介

## 売り方と価格案
- 無料版(1ノブ・1/4 固定)で間口を広げる。サイドチェインの「入口」として一番使われる 1/4 は無料で十分使える
- Pro 版 買い切り ¥1,000(ローンチ ¥700)/ 海外 $7
- バンドル案: HazeFi + NoriPump「Beat Maker Starter」¥1,800
- 運用コストは 0 円(配布は GitHub Releases・BOOTH・itch.io)

## ビルド
### Windows(Visual Studio 2022)
```bat
cmake -S . -B build -G "Visual Studio 17 2022" -A x64
cmake --build build --config Release
ctest --test-dir build -C Release
```
- 無料版: `-DNORIPUMP_PRO=OFF` を付けて configure(製品名が「NoriPump Free」になる)
- 成果物: `build/NoriPump_artefacts/Release/VST3/NoriPump.vst3` → `C:\Program Files\Common Files\VST3\` にコピー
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
cmake -S . -B build-test -DNORIPUMP_BUILD_PLUGIN=OFF -DCMAKE_BUILD_TYPE=Release && cmake --build build-test && ctest --test-dir build-test -V
```

### 出品用スクリーンショットの書き出し(Linux / WSL)
```bash
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release -DNORIPUMP_BUILD_SNAPSHOT=ON
cmake --build build --target NoriPumpSnapshot
xvfb-run -a build/NoriPumpSnapshot_artefacts/Release/NoriPumpSnapshot store/screenshot.png 4   # 4 = プリセット番号(Bass Only Pump)
```

## ファイル構成
- `Source/dsp/PumpCore.h` — JUCE 非依存の DSP(拍位置 → 周期内の位置 → カーブ → ゲイン、LR4 の帯域分割)。`shapeFor()` がカーブ3種+Custom の形、`depthFor()` が PUMP → 深さ
- `Source/PluginProcessor.*` — パラメータ9個・プリセット8種・DAW の拍位置/BPM の取得・Free/Pro 切替(`-DNORIPUMP_PRO`)
- `Source/PluginEditor.*` — ライム系 UI、大きな PUMP ノブ(ダッキングに合わせて脈打つ)、カーブ表示(今の位置・下がり量)、Pro はドラッグでカーブを描ける
- `tests/PumpTests.cpp` — DSP テスト(31項目)
- `tools/Snapshot.cpp` — 合成音を流した状態の画面を PNG に書き出すツール
- `deploy.json` — 自動ビルド(無料版)とポートフォリオ掲載
- `store/` — 出品用素材(`listing.md`・`screenshot.png`)

## デプロイ・公開手順
- `deploy.json`(`type: vst`)により、main に push すると GitHub Actions が **無料版(NoriPump Free)** を Windows でビルドし、下書きリリースに zip を置く
- DAW で動作確認 → Releases 画面で Publish → ポートフォリオサイトに自動掲載
- Pro 版は手元で `-DNORIPUMP_PRO=ON` でビルドして BOOTH / itch.io で販売(公開リポジトリには置かない)
- 出品文・タグは [`store/listing.md`](store/listing.md)、画面は `store/screenshot.png`

## 動作確認(2026-12-23 クラウド環境 / Linux)
- DSP ユニットテスト 31 項目すべて成功(`tests/PumpTests.cpp`)
  - PUMP=0 で原音と完全一致(レイテンシ 0)
  - 120BPM・1/4 で拍の頭から 7.5ms で最小点、深さは設計値どおり(PUMP 60% で −8.30dB)、次の拍の直前には 0.000dB まで戻る。毎拍同じ形(最大差 0)
  - PUMP に対して深さが単調に増え、100% で −26.0dB
  - RATE 1/8・1/1・1/16・1/4T で4拍あたりの回数が 8・1・16・6 回
  - DAW の拍位置に追従(0.5拍から再生 → 周期の真ん中から)、ループで頭に戻ると即座にその拍のダッキングが入る
  - 停止中は BPM で自走(100BPM で3秒に5回)
  - 44.1k / 48k / 96k で戻りの時刻がそろう(すべて 59.9ms)
  - 段差なし: 全カーブ×全 RATE、174BPM、PUMP 100% でサンプル間のゲイン変化が最大 0.015
  - PUNCH は SMOOTH より早く戻り、HARD は周期の 15% まで下がったまま、TENSION −1 / 0 / +1 で戻り方が変わる
  - LOW ONLY: 50Hz は 24dB 揺れ、5kHz は 0.00dB(揺れない)。帯域分割を足し戻すと 40Hz〜8kHz で平ら(誤差 0.000dB)
  - ブロックサイズ 64 / 512 で同じ出力、左右一致、+6dB ノイズで NaN なし、OUTPUT 急変で段差なし
- JUCE 8.0.4 で Pro 版・Free 版とも VST3 + Standalone のビルド成功(自分のコードからの警告なし)
- スナップショットツールで UI 表示を確認(上のスクショ / 無料版は `docs/screenshot-free.png`)
- 未確認: Windows でのビルド、DAW 上での拍同期(特に FL Studio のパターン再生・Ableton のループ)、実際の曲での聴感、macOS(AU)

## 公開までのTODO
- [ ] Windows(VS2022)でビルドし、Reaper / FL Studio / Ableton Live / Cubase / Studio One で動作確認(拍に合っているか、ループ・テンポ変更・オートメーション・プリセット切替、モノラルトラック)
- [ ] 実際のパッド・コード・ベースで聴いて、カーブ3種の形(`shapeFor()`)と PUMP の深さのカーブ(`depthFor()`)・プリセットを耳で調整
- [ ] 必要なら「拍の頭をずらす(OFFSET)」をPro に追加(キックの位置がずれている曲向け)
- [ ] 名前「NoriPump」の商標・同名プラグインチェック
- [ ] PUMP を回す 10秒動画(パッド1本、カーブが動く画面つき)を X / TikTok / Shorts に投稿
- [ ] Actions の下書きリリースを確認して Publish、KVR 登録、BOOTH / itch.io に出品(`store/listing.md`)
