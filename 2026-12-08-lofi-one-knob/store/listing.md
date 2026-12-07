# HazeFi 出品用素材

- 画像: `screenshot.png`(プラグイン画面。Pro 版の画面なので下段の個別調整が操作可能な状態)。無料版の画面は `../docs/screenshot-free.png`
- 無料版の配布ファイル: GitHub Releases の下書き(HazeFi Free、Actions が自動作成)
- Pro 版は公開リポジトリに置かない(手元で `-DHAZE_PRO=ON` でビルドして zip 化)

## 共通情報
- 商品名: **HazeFi**(無料版: HazeFi Free)
- キャッチコピー(30字以内): **ノブひとつで、音にほこりとぬくもりを。**
- 短い説明(120字以内): ビットクラッシュ・サンプルレート低下・こもり・テープの揺れ・レコードノイズを、ノブ1つでまとめてかける Lo-fi エフェクト。ビートにもボーカルにもすぐ使えます。Windows 64bit VST3。
- 価格案: 無料版 0円 / Pro 版 ¥1,000(ローンチ時 ¥700)/ 海外向け $8(ローンチ時 $5)
- 動作環境: Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき
- タグ(10個): `Lo-fi` `ローファイ` `ビットクラッシャー` `テープ` `レコードノイズ` `VST3` `DTM` `ビートメイク` `無料プラグイン` `Windows`

---

## BOOTH 用

### 商品名
HazeFi - ワンノブ Lo-fi エフェクト(VST3 / Windows)

### 商品説明
ノブひとつで、音にほこりとぬくもりを。

HazeFi は、Lo-fi らしさを作る5つの処理をノブ1つ(AMOUNT)にまとめたエフェクトです。
ビットクラッシャー、サンプルレート低下、テープシミュレーター、ノイズ…と個別に並べなくても、回すだけで「少し古くて、丸くて、ざらっとした」音になります。

■ できること
・AMOUNT:これ1つで下の5つが同時に、バランスよく深くなります
  - BITS(ビット数を落としてザラつき)
  - RATE(サンプルレートを落として古いサンプラー風に)
  - TONE(高域を落として丸く・軽いサチュレーション)
  - WOBBLE(テープのゆっくりした揺れと細かい揺れ)
  - NOISE(レコードのプチプチ・ヒスノイズ)
・MIX(原音と混ぜる)/ OUTPUT(音量調整)
・プリセット6種(Dusty Vinyl / Old Cassette / Sampler 12bit / Phone Speaker など)
・AMOUNT を 0 にすると原音と完全に同じ。動かしてもプチノイズが出にくい作り
・軽い動作(一般的な PC で CPU 1% 未満)
・Pro 版のみ:5つの処理の深さを個別に調整、ノイズの種類(Vinyl / Tape / Hum)を切替

■ 使いどころ
・Lo-fi Hip Hop / チルビートのドラムやローズピアノに、マスターっぽく薄くかける
・ボーカルを「電話越し」「古いラジオ」っぽくする(Phone Speaker プリセット)
・曲のイントロだけ Lo-fi にして、サビで AMOUNT を 0 に戻す(オートメーション)
・サンプルを古いサンプラーで取り込んだような質感に(Sampler 12bit プリセット)

■ 動作環境
Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。
※ macOS / AU には未対応です。

■ 無料版と有料版の違い
| | 無料版(HazeFi Free) | Pro 版(HazeFi) |
|---|---|---|
| AMOUNT / MIX / OUTPUT | ○ | ○ |
| プリセット | ○(AMOUNT・MIX のみ反映) | ○ |
| 5つの処理の個別調整 | – | ○ |
| ノイズの種類 | Vinyl のみ | Vinyl / Tape / Hum |
| 今後追加するノイズ素材 | – | ○ |

まず無料版で音を確かめてから、Pro 版をご検討ください。

■ 内容物
HazeFi.vst3 / HazeFi.exe(スタンドアロン)/ 導入手順(テキスト)

■ 導入方法
HazeFi.vst3 を `C:\Program Files\Common Files\VST3\` にコピーし、DAW でプラグインを再スキャンしてください。

### 価格
¥1,000(ローンチ期間 ¥700)。無料版は 0円商品として別に出品(または同じ商品ページのバリエーションで 0円)。

### タグ
Lo-fi / ローファイ / ビットクラッシャー / テープ / レコードノイズ / VST3 / DTM / ビートメイク / 無料プラグイン / Windows

---

## itch.io 用

### Title
HazeFi — One-Knob Lo-fi Effect (VST3)

### Short description(Tagline)
One knob. Dust, warmth and wobble.

### Description
HazeFi packs five lo-fi processes into a single AMOUNT knob. Turn it up and your sound gets older, rounder and dustier — no need to chain a bitcrusher, a downsampler, a tape sim and a noise generator.

**Features**
- AMOUNT: one knob that drives all five sections in a balanced way
  - BITS (bit reduction), RATE (sample-rate reduction)
  - TONE (low-pass with gentle saturation)
  - WOBBLE (tape wow & flutter)
  - NOISE (vinyl crackle / hiss)
- MIX and OUTPUT
- 6 presets (Dusty Vinyl, Old Cassette, Sampler 12bit, Phone Speaker, ...)
- AMOUNT at 0 is a clean bypass; smooth parameter changes without clicks
- Very light on CPU (under 1% of one core)
- **Full version only:** per-section depth controls and noise type selection (Vinyl / Tape / Hum)

**Use it for**
- Lo-fi hip hop / chill beats: drums, Rhodes, the whole beat bus
- "Telephone" or "old radio" vocals
- Lo-fi intros that open up into a clean chorus (automate AMOUNT)
- Making samples sound like they came through an old sampler

**System requirements**
Windows 10/11 64-bit, a 64-bit VST3 host. Standalone app included. No macOS/AU build yet.

**Free vs full version**
- Free: AMOUNT / MIX / OUTPUT, presets (amount & mix only), vinyl noise
- Full: + per-section depth controls + Tape / Hum noise types + upcoming noise sources

**Install**
Copy `HazeFi.vst3` to `C:\Program Files\Common Files\VST3\` and rescan plugins in your DAW.

### Pricing
Free version: $0 (or "name your own price", minimum $0). Full version: $8 (launch price $5).

### Tags
lofi, bitcrusher, tape, vinyl, vst3, audio-plugin, beatmaking, music-production, free, windows

---

## KVR Audio 用

### Product name
HazeFi

### Product type / Category
Effect plugin — Lo-Fi / Bitcrusher / Degradation

### Formats / OS
VST3 (64-bit), Standalone — Windows

### Short description
One-knob lo-fi effect: bit reduction, sample-rate reduction, low-pass saturation, tape wobble and vinyl noise in a single control.

### Description
HazeFi turns five degradation processes into one AMOUNT knob, balanced so that any setting sounds usable.

- Bit reduction (16 → 4 bit), sample-rate reduction (down to 3 kHz)
- Low-pass (20 kHz → 1.5 kHz) with gentle saturation
- Tape wow & flutter (constant 4 ms latency reported to the host, dry path aligned)
- Vinyl crackle & hiss
- MIX, OUTPUT, 6 presets, click-free parameter smoothing, very low CPU
- Full version adds per-section depth controls and Tape / Hum noise types

**HazeFi Free** includes the one-knob AMOUNT, MIX and OUTPUT with vinyl noise.

### Price
Free (HazeFi Free) / USD 8 (HazeFi full version, launch price USD 5)

### Tags
lo-fi, bitcrusher, downsampler, tape, wow, flutter, vinyl, noise, vst3, freeware
