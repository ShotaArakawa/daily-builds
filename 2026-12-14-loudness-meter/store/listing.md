# LoudNavi 出品用素材

- 画像: `screenshot.png`(プラグイン画面。Pro 版の画面なので、配信先の切り替え・LRA・リファレンス比較・履歴グラフが表示された状態)。無料版の画面は `../docs/screenshot-free.png`
- 画像の数値は合成音を流したデモ(`tools/Snapshot.cpp` で書き出し)。実際の曲で撮り直す場合は README の「出品用スクリーンショットの書き出し」か、DAW のマスターに挿して曲を1分以上流した状態で画面を撮る
- 無料版の配布ファイル: GitHub Releases の下書き(LoudNavi Free、Actions が自動作成)
- Pro 版は公開リポジトリに置かない(手元で `-DLOUDNAVI_PRO=ON` でビルドして zip 化)
- 目標値は各サービスが公開している推奨値の目安。出品前に最新の値を確認する

## 共通情報
- 商品名: **LoudNavi**(無料版: LoudNavi Free)
- キャッチコピー(30字以内): **配信前に、音量の「ちょうどいい」を数字で。**
- 短い説明(120字以内): LUFS とトゥルーピークを大きく表示し、YouTube・Spotify などの目標値との差がひと目で分かるラウドネスメーター。マスターに挿して曲を流すだけ。Windows 64bit VST3。
- 価格案: 無料版 0円 / Pro 版 ¥1,000(ローンチ時 ¥700)/ 海外向け $7(ローンチ時 $5)
- 動作環境: Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき
- タグ(10個): `ラウドネスメーター` `LUFS` `トゥルーピーク` `マスタリング` `歌ってみた` `MIX` `YouTube` `VST3` `無料プラグイン` `Windows`

---

## BOOTH 用

### 商品名
LoudNavi - 配信向けラウドネスメーター(VST3 / Windows)

### 商品説明
配信前に、音量の「ちょうどいい」を数字で。

YouTube やサブスクに曲を上げると、大きすぎる曲は自動で音量を下げられます(ラウドネス・ノーマライズ)。
LoudNavi は、曲の大きさ(LUFS)とトゥルーピークを大きな数字で表示し、配信先の目標値と比べて「あと何 dB 大きい/小さいか」をひと目で分かるようにしたメーターです。
マスタートラックの最後に挿して、曲を最初から最後まで流すだけで使えます。音は一切変えません。

■ できること
・インテグレーテッド LUFS(曲全体の大きさ)を大きく表示
・目標との差を色で表示(±1 LU 以内は緑、±3 LU 以内は黄、それ以上は赤)
・大きすぎるときは「配信先で約 ○ dB 下げられる」目安を表示
・ショートターム(3秒)/ モーメンタリ(0.4秒)LUFS と、それぞれの最大値
・トゥルーピーク(dBTP)。目標の上限を超えると赤で警告
・目標値のまわりを横バーで表示(いまの大きさと曲全体の大きさの位置)
・DAW の再生開始で自動リセット(AUTO RESET)/ RESET ボタン
・Pro 版のみ:
  - 配信先プリセット(YouTube / Spotify / Apple Music / Amazon Music / Podcast / Broadcast(R128)/ Club)
  - ラウドネスレンジ(LRA:曲の中の大小の幅)
  - ショートタームの履歴グラフ(直近2分)
  - リファレンス比較(お手本の曲を流して SET REF → 自分の曲との差を表示。プロジェクトに保存されます)

■ 計測の仕様
・ITU-R BS.1770-4 / EBU R128 に沿った計測(K 特性、ゲーティング)。LRA は EBU Tech 3342 準拠
・トゥルーピークは 4 倍オーバーサンプリング
・EBU の公開テストケース(Tech 3341 / 3342)を再現したテストで確認しています
・何時間計測してもメモリが増えない、軽い動作(一般的な PC で CPU 1% 未満)

■ 使いどころ
・歌ってみた・オリジナル曲を YouTube やサブスクに上げる前の最終チェック
・マスタリングで「どこまで音圧を上げるか」を決めるとき
・ポッドキャストや実況動画の音量チェック(Podcast プリセット)
・お手本の曲と自分の曲の大きさ・ダイナミクスを比べる(Pro 版のリファレンス比較)

■ 動作環境
Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。
※ macOS / AU には未対応です。

■ 無料版と有料版の違い
| | 無料版(LoudNavi Free) | Pro 版(LoudNavi) |
|---|---|---|
| LUFS(I / S / M)・最大値・トゥルーピーク | ○ | ○ |
| 目標との差・色分け・目標バー | ○(-14 LUFS / -1 dBTP 固定) | ○ |
| 配信先プリセット(7種) | – | ○ |
| ラウドネスレンジ(LRA) | – | ○ |
| 履歴グラフ | – | ○ |
| リファレンス比較 | – | ○ |

まず無料版で手持ちの曲を測ってから、Pro 版をご検討ください。

※ 目標値は各サービスが公開している推奨値・基準の目安です。サービス側の仕様は変わることがあります。

■ 内容物
LoudNavi.vst3 / LoudNavi.exe(スタンドアロン)/ 導入手順(テキスト)

■ 導入方法
LoudNavi.vst3 を `C:\Program Files\Common Files\VST3\` にコピーし、DAW でプラグインを再スキャンしてください。マスタートラックの一番最後に挿して使います。

### 価格
¥1,000(ローンチ期間 ¥700)。無料版は 0円商品として別に出品(または同じ商品ページのバリエーションで 0円)。

### タグ
ラウドネスメーター / LUFS / トゥルーピーク / マスタリング / 歌ってみた / MIX / YouTube / VST3 / 無料プラグイン / Windows

---

## itch.io 用

### Title
LoudNavi — Loudness Meter for Streaming (VST3)

### Short description(Tagline)
Know your LUFS before you upload.

### Description
LoudNavi shows your track's loudness (LUFS) and true peak in big, readable numbers and tells you at a glance how far you are from your streaming target. Put it last on your master bus and play the song — that's it. It never changes your audio.

**Features**
- Big integrated LUFS readout, colour-coded against your target (green within ±1 LU, yellow within ±3 LU, red beyond)
- "Turned down about X dB" hint when your master is louder than the target
- Short-term (3 s) and momentary (400 ms) LUFS with max values
- True peak (dBTP) with an over-the-ceiling warning
- Target bar showing where the current and overall loudness sit
- Auto reset when the host starts playback, plus a RESET button
- **Full version only:** target presets (YouTube, Spotify, Apple Music, Amazon Music, Podcast, Broadcast R128, Club), loudness range (LRA), 2-minute short-term history graph, reference compare (capture a reference track, then see the difference; saved with your project)

**Measurement**
- ITU-R BS.1770-4 / EBU R128 (K-weighting, absolute and relative gating); LRA per EBU Tech 3342
- 4x oversampled true peak
- Verified against the EBU Tech 3341 / 3342 test cases in an automated test suite
- Fixed memory use for hours-long sessions, very light on CPU

**System requirements**
Windows 10/11 64-bit, a 64-bit VST3 host. Standalone app included. No macOS/AU build yet.

**Free vs full version**
- Free: integrated / short-term / momentary LUFS, true peak, target difference fixed at -14 LUFS / -1 dBTP
- Full: + target presets + LRA + history graph + reference compare

Target values are guides based on publicly stated platform recommendations and may change.

**Install**
Copy `LoudNavi.vst3` to `C:\Program Files\Common Files\VST3\`, rescan plugins in your DAW and put it last on the master bus.

### Pricing
Free version: $0 (or "name your own price", minimum $0). Full version: $7 (launch price $5).

### Tags
loudness, lufs, meter, true-peak, mastering, vst3, audio-plugin, streaming, free, windows

---

## KVR Audio 用

### Product name
LoudNavi

### Product type / Category
Effect plugin — Analyzer / Loudness Meter

### Formats / OS
VST3 (64-bit), Standalone — Windows

### Short description
Loudness meter for streaming: big LUFS and true peak readouts with the difference to your platform target at a glance.

### Description
LoudNavi is a straightforward BS.1770 / EBU R128 loudness meter aimed at musicians who upload to video and streaming platforms.

- Integrated, short-term and momentary loudness (LUFS) with max values
- 4x oversampled true peak (2x at 88.2/96 kHz, 1x at 176.4 kHz and above)
- Absolute (-70 LUFS) and relative (-10 LU) gating; LRA per EBU Tech 3342 (full version)
- Colour-coded difference to target and an estimate of how much a louder master will be turned down
- Auto reset on host playback start
- Histogram-based gating: constant memory and CPU for long sessions
- Full version adds 7 target presets, LRA, a 2-minute short-term history graph and reference-track comparison

**LoudNavi Free** includes all loudness and true peak readouts with a fixed -14 LUFS / -1 dBTP target.

### Price
Free (LoudNavi Free) / USD 7 (LoudNavi full version, launch price USD 5)

### Tags
loudness, lufs, meter, analyzer, true-peak, ebu-r128, mastering, streaming, vst3, freeware
