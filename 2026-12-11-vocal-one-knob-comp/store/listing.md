# MaeVox 出品用素材

- 画像: `screenshot.png`(プラグイン画面。Pro 版の画面なので下段の ATTACK / RELEASE / CEILING / LIMITER が操作可能な状態)。無料版の画面は `../docs/screenshot-free.png`
- 無料版の配布ファイル: GitHub Releases の下書き(MaeVox Free、Actions が自動作成)
- Pro 版は公開リポジトリに置かない(手元で `-DMAEVOX_PRO=ON` でビルドして zip 化)

## 共通情報
- 商品名: **MaeVox**(無料版: MaeVox Free)
- キャッチコピー(30字以内): **ノブひとつで、声がオケの前に出る。**
- 短い説明(120字以内): コンプ・自動音量補正・明るさ補正をノブ1つにまとめたボーカル用コンプ。PUSH を回すだけで声の大小がそろい、オケに埋もれない声になります。Windows 64bit VST3。
- 価格案: 無料版 0円 / Pro 版 ¥1,200(ローンチ時 ¥800)/ 海外向け $9(ローンチ時 $6)
- 動作環境: Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき
- タグ(10個): `ボーカル` `コンプレッサー` `歌ってみた` `MIX` `宅録` `VST3` `DTM` `ポッドキャスト` `無料プラグイン` `Windows`

---

## BOOTH 用

### 商品名
MaeVox - ボーカル用ワンノブ・コンプ(VST3 / Windows)

### 商品説明
ノブひとつで、声がオケの前に出る。

MaeVox は、ボーカルを「前に出す」ための処理をノブ1つ(PUSH)にまとめたコンプレッサーです。
スレッショルド、レシオ、メイクアップゲイン…と設定を覚えなくても、PUSH を上げて耳で決めるだけで、声の大きい・小さいがそろい、オケに埋もれにくい声になります。

■ できること
・PUSH:これ1つで次の3つが連動します
  - 圧縮の深さ(スレッショルドとレシオが一緒に変わる。かかり方はなめらかなソフトニー)
  - 自動メイクアップ(圧縮で小さくなったぶんを自動で戻すので、音量に騙されずに効果を判断できます)
  - 明るさ補正(高域を最大 +4dB ほど少しだけ持ち上げて、言葉を聞き取りやすく)
・MIX(原音と混ぜるパラレルコンプ)/ OUTPUT(音量調整)
・入力と出力の関係が見えるカーブ表示
・プリセット6種(Pop Vocal / Ballad / Rap / Narration / Parallel Thick など)
・低い音(吹かれ・マイクのボコッという音)で潰れすぎないよう、検出に 100Hz 以下をカット
・遅延なし(レイテンシ 0)、軽い動作(一般的な PC で CPU 1% 未満)
・Pro 版のみ:ATTACK / RELEASE の個別調整、リミッター(CEILING)、ゲインリダクションメーター

■ 使いどころ
・歌ってみた・宅録のボーカルトラックの最初に挿す
・弾き語りやラップで、言葉の頭や語尾が聞こえにくいとき
・ポッドキャストやナレーションの音量をそろえる(Narration / Podcast プリセット)
・コーラスや仮歌を MIX で薄くまとめる(MIX を下げてパラレルで)

■ 動作環境
Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。
※ macOS / AU には未対応です。

■ 無料版と有料版の違い
| | 無料版(MaeVox Free) | Pro 版(MaeVox) |
|---|---|---|
| PUSH / MIX / OUTPUT | ○ | ○ |
| カーブ表示 | ○ | ○ |
| プリセット | ○(PUSH・MIX のみ反映) | ○ |
| ATTACK / RELEASE | 固定(8ms / 120ms) | 調整できる |
| リミッター(CEILING) | – | ○ |
| ゲインリダクションメーター | – | ○ |

まず無料版で声を通してから、Pro 版をご検討ください。

■ 内容物
MaeVox.vst3 / MaeVox.exe(スタンドアロン)/ 導入手順(テキスト)

■ 導入方法
MaeVox.vst3 を `C:\Program Files\Common Files\VST3\` にコピーし、DAW でプラグインを再スキャンしてください。

### 価格
¥1,200(ローンチ期間 ¥800)。無料版は 0円商品として別に出品(または同じ商品ページのバリエーションで 0円)。

### タグ
ボーカル / コンプレッサー / 歌ってみた / MIX / 宅録 / VST3 / DTM / ポッドキャスト / 無料プラグイン / Windows

---

## itch.io 用

### Title
MaeVox — One-Knob Vocal Compressor (VST3)

### Short description(Tagline)
One knob. Your vocal, up front.

### Description
MaeVox puts everything a vocal needs to sit in front of the mix into a single PUSH knob: compression, automatic make-up gain and a touch of brightness. No thresholds or ratios to learn — turn it up until the voice sits where you want it.

**Features**
- PUSH: one knob that drives
  - compression depth (threshold and ratio together, soft knee)
  - automatic make-up gain (level stays about the same, so you judge the sound, not the loudness)
  - gentle brightness (high shelf up to about +4 dB for clearer words)
- MIX (parallel compression) and OUTPUT
- Input/output curve display
- 6 presets (Pop Vocal, Ballad, Rap, Narration / Podcast, Parallel Thick, ...)
- 100 Hz high-pass in the detector so plosives and rumble don't over-compress
- Zero latency, very light on CPU (under 1% of one core)
- **Full version only:** ATTACK / RELEASE controls, limiter with CEILING, gain reduction meter

**Use it for**
- Cover-song and home-recorded vocals — put it first in the chain
- Rap and singer-songwriter vocals where word endings get lost
- Evening out podcast and narration levels
- Parallel compression on backing vocals

**System requirements**
Windows 10/11 64-bit, a 64-bit VST3 host. Standalone app included. No macOS/AU build yet.

**Free vs full version**
- Free: PUSH / MIX / OUTPUT, curve display, presets (push & mix only), fixed attack 8 ms / release 120 ms
- Full: + ATTACK / RELEASE + limiter (CEILING) + gain reduction meter

**Install**
Copy `MaeVox.vst3` to `C:\Program Files\Common Files\VST3\` and rescan plugins in your DAW.

### Pricing
Free version: $0 (or "name your own price", minimum $0). Full version: $9 (launch price $6).

### Tags
vocal, compressor, mixing, vst3, audio-plugin, podcast, music-production, free, windows, one-knob

---

## KVR Audio 用

### Product name
MaeVox

### Product type / Category
Effect plugin — Dynamics / Compressor (Vocal)

### Formats / OS
VST3 (64-bit), Standalone — Windows

### Short description
One-knob vocal compressor: compression, automatic make-up gain and gentle brightness in a single control.

### Description
MaeVox maps a vocal compression chain onto one PUSH knob, tuned so that any setting is usable.

- PUSH 0–100 %: threshold −10 → −30 dBFS, ratio 1:1 → 6:1 (8 dB soft knee), 4.5 kHz high shelf 0 → +4 dB
- Program-dependent automatic make-up gain (about 0.8 s average of the gain reduction, up to +18 dB)
- Stereo-linked peak detector with a 100 Hz side-chain high-pass
- Zero latency, MIX for parallel compression, OUTPUT, 6 presets, click-free parameter smoothing, very low CPU
- Full version adds ATTACK (0.5–50 ms), RELEASE (20–800 ms), a peak limiter with CEILING and a gain reduction meter

**MaeVox Free** includes PUSH, MIX, OUTPUT and the curve display with fixed attack/release.

### Price
Free (MaeVox Free) / USD 9 (MaeVox full version, launch price USD 6)

### Tags
vocal, compressor, dynamics, one-knob, auto-makeup, parallel-compression, limiter, podcast, vst3, freeware
