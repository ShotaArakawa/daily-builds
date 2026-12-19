# HaloVox 出品用素材

- 画像: `screenshot.png`(Pro 版の画面。プリセット「Ballad Hall」で歌っている最中=ダッキングが効いている状態)。無料版の画面は `../docs/screenshot-free.png`
- 画像は合成した声っぽい音を流したデモ(`tools/Snapshot.cpp` で書き出し)。実際の歌で撮り直す場合は README の「出品用スクリーンショットの書き出し」か、DAW のボーカルトラックに挿して再生中の画面を撮る
- 無料版の配布ファイル: GitHub Releases の下書き(HaloVox Free、Actions が自動作成)
- Pro 版は公開リポジトリに置かない(手元で `-DHALOVOX_PRO=ON` でビルドして zip 化)
- 出品前に Before/After の音源(10〜15秒。「リバーブなし」「ダッキングなし」「HaloVox」の3つ)を用意し、BOOTH・itch.io の説明に埋め込む

## 共通情報
- 商品名: **HaloVox**(無料版: HaloVox Free)
- キャッチコピー(30字以内): **ノブ1つで、歌がこもらないリバーブ。**
- 短い説明(120字以内): 歌のためのワンノブ・リバーブ。SPACE を回すだけで残響の量と長さ(部屋→ホール)・プリディレイ・濁りカットが連動し、歌っている間は残響を自動で引っ込めます。Windows 64bit VST3。
- 価格案: 無料版 0円 / Pro 版 ¥1,200(ローンチ時 ¥800)/ 海外向け $8(ローンチ時 $6)
- 動作環境: Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき
- タグ(10個): `リバーブ` `ボーカル` `ダッキング` `空間系` `歌ってみた` `MIX` `宅録` `VST3` `無料プラグイン` `Windows`

---

## BOOTH 用

### 商品名
HaloVox - ボーカル用ワンノブ・リバーブ(VST3 / Windows)

### 商品説明
ノブ1つで、歌がこもらないリバーブ。

リバーブは歌を「その場で歌っている」ように聴かせるための大事な仕上げですが、
かけすぎると歌が奥に引っ込んだり、低域がもやもやしたり、言葉が聞き取りにくくなったりします。
HaloVox は歌にかけるために作ったリバーブです。SPACE ノブを上げるだけで、
残響の量・長さ・プリディレイ(歌から残響が始まるまでの時間)・濁りと刺さりのカットがまとめて変わります。
さらに、歌っている間だけ残響を下げ、歌の切れ目でふわっと戻す「ダッキング」を最初から入れています。

■ できること
・SPACE(1ノブ):小さな部屋(約0.35秒)→ 大きなホール(約3.2秒)まで。残響の量・長さ・プリディレイ(8〜45ms)・高域の減衰・ローカットが連動
・ダッキング:歌っている間は残響を最大 −12dB まで下げ、言葉の聞き取りやすさを保つ。歌の切れ目・語尾で残響が戻る
・残響だけにローカットとハイカットを自動でかけ、低域のもやもややサ行の刺さりが残響に乗りにくい
・残響の形の表示:プリディレイの隙間・減衰のカーブ・ダッキング中の下がり具合が見える
・ダッキングメーター:今どれくらい残響を下げているかを表示
・モノラルトラックに挿すとステレオの残響で出力。レイテンシ 0
・プリセット8種(Small Room / Pop Plate / Ballad Hall / Rap Dry Room / Whisper Close / Big Chorus Hall など)
・Pro 版のみ:
  - MODE:響きの種類を Auto / Room / Plate / Hall から選択
  - PRE-DELAY:0〜200ms で個別に調整
  - DUCK:ダッキング量を 0〜100% で調整(0% で普通のリバーブとして使える)
  - WIDTH:残響の広がりを 0〜150% で調整

■ 使いどころ
・歌ってみた・オリジナル曲のボーカルに、空間を足したいとき(まず SPACE 30〜50% から)
・バラードのサビで残響を長くしても、言葉を埋もれさせたくないとき
・ラップに短い部屋鳴りだけ足したいとき
・弾き語り配信・ASMR の声に薄く空気感を足すとき
・センド(AUX)に挿す場合は OUTPUT で量を調整し、SPACE で響きの長さを選ぶ

■ 動作環境
Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。レイテンシ 0。
※ macOS / AU には未対応です。

■ 無料版と有料版の違い
| | 無料版(HaloVox Free) | Pro 版(HaloVox) |
|---|---|---|
| SPACE(1ノブ)/ OUTPUT | ○ | ○ |
| ダッキング・濁り/刺さりの自動カット | ○(SPACE に連動) | ○ |
| 残響の形の表示・ダッキングメーター | ○ | ○ |
| プリセット8種 | ○(SPACE のみ反映) | ○ |
| MODE(響きの種類) | Auto 固定 | Auto / Room / Plate / Hall |
| PRE-DELAY | SPACE に連動 | 0〜200ms |
| DUCK | SPACE に連動 | 0〜100% |
| WIDTH | SPACE に連動 | 0〜150% |

まず無料版でお手持ちの歌に挿してから、Pro 版をご検討ください。

■ 内容物
HaloVox.vst3 / HaloVox.exe(スタンドアロン)/ 導入手順(テキスト)

■ 導入方法
HaloVox.vst3 を `C:\Program Files\Common Files\VST3\` にコピーし、DAW でプラグインを再スキャンしてください。ボーカルトラックに直接挿すか、AUX(センド)に挿して使います。

### 価格
¥1,200(ローンチ期間 ¥800)。無料版は 0円商品として別に出品(または同じ商品ページのバリエーションで 0円)。

### タグ
リバーブ / ボーカル / ダッキング / 空間系 / 歌ってみた / MIX / 宅録 / VST3 / 無料プラグイン / Windows

---

## itch.io 用

### Title
HaloVox — One-Knob Vocal Reverb (VST3)

### Short description(Tagline)
One knob from small room to hall, with built-in ducking so vocals stay clear.

### Description
HaloVox is a reverb made for vocals. Turn up SPACE and the reverb level, decay time (about 0.35 s to 3.2 s), pre-delay, high damping and low cut all move together. Built-in ducking lowers the reverb while you sing and lets it bloom back in the gaps, so the words stay upfront.

**Features**
- SPACE (one knob): small room → hall; level, decay, pre-delay (8–45 ms), damping and filtering in one control
- Ducking: up to -12 dB of reverb reduction while the vocal is present, released in the gaps
- Automatic low cut and high cut on the reverb only, to keep it from getting muddy or harsh
- Decay display showing the pre-delay gap, the decay curve and the current ducking
- Ducking meter
- Mono in → stereo out, zero latency
- 8 presets (Small Room, Pop Plate, Ballad Hall, Rap Dry Room, Whisper Close, Big Chorus Hall and more)
- **Full version only:** MODE (Auto / Room / Plate / Hall), PRE-DELAY 0–200 ms, DUCK amount 0–100%, WIDTH 0–150%

**System requirements**
Windows 10/11 64-bit, a 64-bit VST3 host. Standalone app included. Zero latency. No macOS/AU build yet.

**Free vs full version**
- Free: SPACE, OUTPUT, automatic ducking and filtering, displays, Auto mode
- Full: + MODE + PRE-DELAY + DUCK + WIDTH

**Install**
Copy `HaloVox.vst3` to `C:\Program Files\Common Files\VST3\`, rescan plugins in your DAW and insert it on a vocal track or an aux send.

### Pricing
Free version: $0 (or "name your own price", minimum $0). Full version: $8 (launch price $6).

### Tags
reverb, vocal, ducking, mixing, vst3, audio-plugin, free, windows, singing, ambience

---

## KVR Audio 用

### Product name
HaloVox

### Product type / Category
Effect plugin — Reverb

### Formats / OS
VST3 (64-bit), Standalone — Windows

### Short description
One-knob vocal reverb (room to hall) with built-in ducking, automatic wet filtering and a decay display.

### Description
HaloVox is a vocal-oriented algorithmic reverb: pre-delay, a four-stage allpass diffuser and an 8-line feedback delay network (Householder matrix, per-line decay gains derived from RT60, in-loop damping), followed by high-pass and low-pass filtering on the wet signal, M/S width and an envelope-driven ducker.

- One SPACE control maps wet level, RT60 (about 0.35–3.2 s), pre-delay (8–45 ms), damping, low cut and high cut
- Built-in ducking (up to -12 dB) keyed from the input, so the tail opens up between phrases
- Decay display and ducking meter
- Mono-to-stereo and stereo-to-stereo layouts, zero latency
- Full version adds Room / Plate / Hall modes, manual pre-delay (0–200 ms), duck amount and width (0–150%)

**HaloVox Free** includes SPACE, OUTPUT, automatic ducking and filtering in Auto mode.

### Price
Free (HaloVox Free) / USD 8 (HaloVox full version, launch price USD 6)

### Tags
reverb, vocal, ducking, room, hall, plate, mixing, vst3, freeware, windows
