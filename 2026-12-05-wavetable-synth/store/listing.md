# PocketWave 出品用素材

- 画像: `screenshot.png`(プラグイン画面。`../docs/screenshot.png` と同じ)。BOOTH 用の紹介画像 `booth-1.png`〜`booth-5.png` も同じフォルダにある
- 無料版の配布ファイル: GitHub Releases の下書き(PocketWave Free、Actions が自動作成)
- Pro 版は公開リポジトリに置かない(手元で `-DPW_PRO=ON` でビルドして zip 化)
- 無料サンプルプリセット: `../presets/sample-pack/`(3音色)

## 共通情報
- 商品名: **PocketWave**(無料版: PocketWave Free)
- キャッチコピー(30字以内): **軽くて迷わない、ノブひとつで音が変わるシンセ。**
- 短い説明(120字以内): POSITION ノブ1つで音色がなめらかに変わるウェーブテーブル・シンセ。ノートPCでも軽く動き、16種のプリセットですぐ鳴らせます。Windows 64bit VST3。
- 価格案: 無料版 0円 / Pro 版 ¥1,500(ローンチ時 ¥980)/ 海外向け $12(ローンチ時 $8)/ プリセットパック 各 ¥500〜¥800
- 動作環境: Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき(画面の鍵盤で音出し可)
- タグ(10個): `シンセ` `ウェーブテーブル` `ソフトシンセ` `軽量` `プリセット` `VST3` `DTM` `ボカロ` `無料プラグイン` `Windows`

---

## BOOTH 用

### 商品名
PocketWave - 軽量ウェーブテーブル・シンセ(VST3 / Windows)

### 商品説明
軽くて迷わない、ノブひとつで音が変わるシンセ。

PocketWave は「重くない・迷わない・プリセットですぐ鳴る」を目指したウェーブテーブル・シンセです。
POSITION ノブを回すと、サイン → 三角 → ノコギリ → 矩形…と音色がなめらかに変わっていきます。画面の波形表示で、いまどんな音なのかが目で分かります。

■ できること
・ウェーブテーブル・オシレーター(4バンク × 8フレーム)
  - Classic:サイン/三角/ノコギリ/矩形/パルス
  - Vocal:A・E・I・O・U の母音(しゃべるような音)
  - Digital:ハードシンク系の鋭い音(Pro 版)
  - Organ:ドローバー・オルガン(Pro 版)
・サブオシレーター(1オクターブ下のサイン)、ユニゾン(無料版 1 / Pro 版 最大4、Detune・Spread)
・LFO で POSITION を揺らす(モジュレーションホイールで深さを追加)
・ローパスフィルター(Resonance・Filter Env・Key Track)、Amp / Filter それぞれ ADSR
・ベロシティ、グライド(ポルタメント)、ピッチベンド、8音ポリ
・ファクトリープリセット16種+ユーザープリセットの保存/読込(`.pwpreset`)
・軽い動作:8音 × ユニゾン4 でも CPU 1コアの約2%(テスト環境での計測)

■ 使いどころ
・ボカロ曲・J-POP の伴奏のパッド、リード、ベース
・Lo-fi / Future Bass のコードやキー
・ノートPC・低スペック PC での曲づくり(重いシンセの代わりに)
・母音バンク(Vocal)で「しゃべる」ようなベースやクワイア

■ 動作環境
Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。
※ macOS / AU には未対応です。

■ 無料版と有料版の違い
| | 無料版(PocketWave Free) | Pro 版(PocketWave) |
|---|---|---|
| Classic / Vocal バンク | ○ | ○ |
| Digital / Organ バンク | – | ○ |
| ユニゾン | 1 | 最大4(Supersaw 系の厚い音) |
| フィルター・LFO・エンベロープ・グライド | ○ | ○ |
| プリセット保存/読込 | ○ | ○ |
| ファクトリープリセット | ○(Pro 専用の部分は Classic・ユニゾン1 で鳴る) | ○ |

まず無料版で音と軽さを確かめてから、Pro 版をご検討ください。

■ 内容物
PocketWave.vst3 / PocketWave.exe(スタンドアロン)/ 導入手順(テキスト)

■ 導入方法
PocketWave.vst3 を `C:\Program Files\Common Files\VST3\` にコピーし、DAW でプラグインを再スキャンしてください。
プリセットファイル(.pwpreset)は `ドキュメント\PocketWave\Presets\` に置くと、プリセット欄の「User / Packs」に表示されます。

### 価格
¥1,500(ローンチ期間 ¥980)。無料版は 0円商品として別に出品(または同じ商品ページのバリエーションで 0円)。
プリセットパックは別商品で 各 ¥500〜¥800。

### タグ
シンセ / ウェーブテーブル / ソフトシンセ / 軽量 / プリセット / VST3 / DTM / ボカロ / 無料プラグイン / Windows

---

## itch.io 用

### Title
PocketWave — Lightweight Wavetable Synth (VST3)

### Short description(Tagline)
Light, simple, one knob to morph your sound.

### Description
PocketWave is a wavetable synth built to be light on your CPU and easy to understand. Turn the POSITION knob and the sound morphs smoothly from sine to triangle to saw to square — the waveform display shows exactly where you are.

**Features**
- Wavetable oscillator (4 banks × 8 frames)
  - Classic: sine / triangle / saw / square / pulse
  - Vocal: A-E-I-O-U vowel formants
  - Digital: hard-sync style tones (full version)
  - Organ: drawbar organ (full version)
- Sub oscillator, unison (1 in Free, up to 4 in the full version, with detune and spread)
- LFO to POSITION (mod wheel adds depth)
- Low-pass filter with resonance, filter envelope and key tracking; separate amp and filter ADSR
- Velocity, glide, pitch bend, 8-voice polyphony
- 16 factory presets + save / load your own (`.pwpreset`)
- Mip-mapped tables: no aliasing without oversampling; 8 voices × 4 unison at about 2% of one CPU core (measured in our test environment)

**Use it for**
- Pads, leads and basses for J-pop / vocal-synth songs
- Lo-fi and future bass chords
- Making music on a laptop where heavy synths struggle
- "Talking" basses and choirs with the Vocal bank

**System requirements**
Windows 10/11 64-bit, a 64-bit VST3 host. Standalone app with on-screen keyboard included. No macOS/AU build yet.

**Free vs full version**
- Free: Classic and Vocal banks, unison 1, full filter / LFO / envelopes, preset save & load
- Full: + Digital and Organ banks + unison up to 4

**Install**
Copy `PocketWave.vst3` to `C:\Program Files\Common Files\VST3\` and rescan plugins in your DAW. Put `.pwpreset` files in `Documents\PocketWave\Presets\`.

### Pricing
Free version: $0 (or "name your own price", minimum $0). Full version: $12 (launch price $8). Preset packs: $4–$6 each.

### Tags
synthesizer, wavetable, synth, vst3, audio-plugin, lightweight, presets, music-production, free, windows

---

## KVR Audio 用

### Product name
PocketWave

### Product type / Category
Instrument plugin — Synth / Wavetable

### Formats / OS
VST3 (64-bit), Standalone — Windows

### Short description
Lightweight wavetable synth with one-knob morphing, 4 wavetable banks, unison and 16 presets.

### Description
PocketWave focuses on low CPU use and a simple layout.

- Wavetable oscillator with 4 banks × 8 frames (Classic, Vocal formants, Digital hard-sync, Drawbar Organ)
- Band-limited mip-mapped tables (10 levels) — alias-free without oversampling
- Sub oscillator, up to 4-voice unison with detune / spread (full version)
- LFO → wavetable position, mod wheel depth
- 12 dB/oct TPT state-variable low-pass with resonance, filter envelope (±6 oct) and key tracking
- Amp and filter ADSR, velocity, glide, pitch bend ±2, 8-voice polyphony
- 16 factory presets, user preset save / load
- About 2% of one core with 8 voices × 4 unison (measured in our test environment)

**PocketWave Free** includes the Classic and Vocal banks with unison 1 and all filter / modulation features.

### Price
Free (PocketWave Free) / USD 12 (PocketWave full version, launch price USD 8)

### Tags
wavetable, synthesizer, lightweight, low-cpu, unison, formant, organ, presets, vst3, freeware
