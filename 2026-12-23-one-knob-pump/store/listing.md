# NoriPump 出品用素材

- 画像: `screenshot.png`(Pro 版の画面。プリセット「Bass Only Pump」、120BPM で自走中、周期の 30% の位置)。無料版の画面は `../docs/screenshot-free.png`
- 画像は合成音を流したデモ(`tools/Snapshot.cpp` で書き出し)。DAW で撮り直す場合は、パッドのトラックに挿して再生中の画面を撮る(カーブ上の点が拍に合わせて動いている瞬間)
- 無料版の配布ファイル: GitHub Releases の下書き(NoriPump Free、Actions が自動作成)
- Pro 版は公開リポジトリに置かない(手元で `-DNORIPUMP_PRO=ON` でビルドして zip 化)
- 出品前に Before/After の音源(10〜15秒。「パッドそのまま」「NoriPump SMOOTH」「Bass Only Pump」の3つ)を用意し、BOOTH・itch.io の説明に埋め込む

## 共通情報
- 商品名: **NoriPump**(無料版: NoriPump Free)
- キャッチコピー(30字以内): **キック無しでも、ノブ1つでポンプ感。**
- 短い説明(120字以内): BPM に合わせて音量を揺らす、サイドチェイン風のワンノブ・ダッキング。PUMP を回すだけで深さと戻りの長さが連動し、カーブは3種類。ルーティング不要で、パッドやベースにそのまま挿せます。Windows 64bit VST3。
- 価格案: 無料版 0円 / Pro 版 ¥1,000(ローンチ時 ¥700)/ 海外向け $7(ローンチ時 $5)
- 動作環境: Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき
- タグ(10個): `サイドチェイン` `ダッキング` `ポンプ` `ボリュームシェイパー` `EDM` `FutureBass` `Lo-fi` `VST3` `無料プラグイン` `Windows`

---

## BOOTH 用

### 商品名
NoriPump - ワンノブ・ポンプ(サイドチェイン風ダッキング / VST3 / Windows)

### 商品説明
キック無しでも、ノブ1つでポンプ感。

EDM や Future Bass、Lo-fi でおなじみの「キックに合わせてパッドやベースが息をするように揺れる」効果は、
ふつうはキックの音をコンプレッサーのサイドチェインに送って作ります。
ただ、ルーティングが DAW ごとに違ったり、キックが鳴っていない場所では揺れなかったりと、意外と手間がかかります。
NoriPump は DAW のテンポと拍の位置に合わせて音量を下げるので、トラックに挿して PUMP を回すだけで同じノリが出せます。

■ できること
・PUMP(1ノブ):ダッキングの深さ(最大 −26dB)と戻りの長さがまとめて変わる。50% で約 −6dB の自然なかかり方
・カーブ3種:SMOOTH(なめらかに戻る)/ PUNCH(すぐ戻り始める、キックのサイドチェインらしい形)/ HARD(下がったまま粘ってから戻る)
・DAW の拍の位置に合わせて動作。ループ再生でもずれず、停止中はそのテンポで動き続けるので音作りの最中も確認できる
・カーブ表示:1拍ぶんの音量の形と、今どこにいて何 dB 下がっているかを表示
・クリックノイズが出ないよう、下がり始めと戻りをなめらかに処理。レイテンシ 0
・モノラル/ステレオのトラックに対応(左右は同じかかり方で、モノラルにしても崩れない)
・プリセット8種(Future Bass Swell / Lo-fi Breath / EDM Sidechain / Bass Only Pump / Trance Gate 1/16 / Triplet Bounce など)
・Pro 版のみ:
  - RATE:1/1・1/2・1/4・1/8・1/16・3連符(1/4T・1/8T)・付点(1/4.)から選択
  - CUSTOM カーブ:画面のカーブをドラッグして形を描ける。HOLD(下がったままの長さ)・RELEASE(戻りの長さ)・TENSION(戻り方の粘り)を個別に調整
  - LOW ONLY:指定した周波数(40〜400Hz)より下だけダッキング。ベースだけ揺らして、上モノやボーカルはそのまま残せる

■ 使いどころ
・パッド・コード・シンセに挿して、キックに合わせた「うねり」を出したいとき(まず SMOOTH・PUMP 50% から)
・キックの無いイントロやブレイクでも、ノリを途切れさせたくないとき
・ベースとキックのぶつかりを避けたいとき(Pro の LOW ONLY)
・Lo-fi ビートに、ゆったりした揺れ(Lo-fi Breath)を足したいとき
・1/16 の HARD でトランスゲート風の刻みを作るとき(Pro)

■ 動作環境
Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき(スタンドアロンでは 120BPM で動作)。レイテンシ 0。
※ macOS / AU には未対応です。

■ 無料版と有料版の違い
| | 無料版(NoriPump Free) | Pro 版(NoriPump) |
|---|---|---|
| PUMP(1ノブ)/ OUTPUT | ○ | ○ |
| カーブ SMOOTH / PUNCH / HARD | ○ | ○ |
| カーブ表示 | ○ | ○ |
| プリセット8種 | ○(PUMP・カーブのみ反映) | ○ |
| RATE(拍の長さ) | 1/4 固定 | 8種類から選択 |
| CUSTOM カーブ(ドラッグで描く) | − | ○ |
| LOW ONLY(低域だけダッキング) | − | ○ |

まず無料版でお手持ちのトラックに挿してから、Pro 版をご検討ください。

■ 内容物
NoriPump.vst3 / NoriPump.exe(スタンドアロン)/ 導入手順(テキスト)

■ 導入方法
NoriPump.vst3 を `C:\Program Files\Common Files\VST3\` にコピーし、DAW でプラグインを再スキャンしてください。揺らしたいトラック(パッド・コード・ベースなど)のインサートに挿して使います。

### 価格
¥1,000(ローンチ期間 ¥700)。無料版は 0円商品として別に出品(または同じ商品ページのバリエーションで 0円)。

### タグ
サイドチェイン / ダッキング / ポンプ / ボリュームシェイパー / EDM / FutureBass / Lo-fi / VST3 / 無料プラグイン / Windows

---

## itch.io 用

### Title
NoriPump — One-Knob Tempo-Synced Pump (VST3)

### Short description(Tagline)
Sidechain-style pumping without a kick: one knob, three curves, locked to your DAW's beat.

### Description
NoriPump ducks the volume in time with your DAW's tempo and beat position, so you get the classic sidechain "pump" on pads, chords and bass without routing a kick into a compressor. Turn up PUMP and the depth (up to -26 dB) and the release length move together.

**Features**
- PUMP (one knob): depth and release length in one control (about -6 dB at 50%)
- Three curves: SMOOTH (gentle recovery), PUNCH (fast recovery, kick-sidechain style), HARD (holds down, then snaps back)
- Locked to the host's beat position, loops stay in sync; free-runs at the host tempo while stopped
- Curve display with the current position and gain reduction
- Click-free ramps, zero latency, mono and stereo tracks (same gain on both channels)
- 8 presets (Future Bass Swell, Lo-fi Breath, EDM Sidechain, Bass Only Pump, Trance Gate 1/16, Triplet Bounce and more)
- **Full version only:** RATE (1/1 to 1/16, triplets and dotted 1/4), CUSTOM curve you can draw by dragging (HOLD / RELEASE / TENSION), LOW ONLY band ducking below 40–400 Hz

**System requirements**
Windows 10/11 64-bit, a 64-bit VST3 host. Standalone app included (runs at 120 BPM). Zero latency. No macOS/AU build yet.

**Free vs full version**
- Free: PUMP, OUTPUT, three curves, curve display, rate fixed at 1/4
- Full: + RATE + CUSTOM curve drawing + LOW ONLY

**Install**
Copy `NoriPump.vst3` to `C:\Program Files\Common Files\VST3\`, rescan plugins in your DAW and insert it on the track you want to pump.

### Pricing
Free version: $0 (or "name your own price", minimum $0). Full version: $7 (launch price $5).

### Tags
sidechain, ducking, volume-shaper, edm, future-bass, lofi, vst3, audio-plugin, free, windows

---

## KVR Audio 用

### Product name
NoriPump

### Product type / Category
Effect plugin — Dynamics / Volume Shaper

### Formats / OS
VST3 (64-bit), Standalone — Windows

### Short description
One-knob tempo-synced ducker for sidechain-style pumping, with three curve shapes and a live curve display.

### Description
NoriPump is a host-synced volume shaper. It reads the host's PPQ position and tempo, computes the position inside the current period and applies a gain-reduction curve with click-free smoothstep attack and 0.5 ms gain smoothing. When the transport is stopped it free-runs at the host tempo.

- One PUMP control maps depth (0 to -26 dB) and release length
- SMOOTH, PUNCH and HARD curves
- Curve display with the current position and gain
- Mono, mono-to-stereo and stereo layouts, zero latency
- Full version adds RATE (1/1 to 1/16, 1/4T, 1/8T, 1/4.), a drawable CUSTOM curve (hold / release / tension) and LOW ONLY ducking via a Linkwitz-Riley 4th-order crossover (40–400 Hz)

**NoriPump Free** includes PUMP, OUTPUT and the three curves at a fixed 1/4 rate.

### Price
Free (NoriPump Free) / USD 7 (NoriPump full version, launch price USD 5)

### Tags
sidechain, ducking, pump, volume shaper, tempo sync, edm, mixing, vst3, freeware, windows
