# Hajiki 出品用素材

- 画像: `screenshot.png`(Pro 版の画面。PUNCH +70%、合成ドラム「キック・ハット・スネア・ハット」を流した直後)。無料版の画面は `../docs/screenshot-free.png`
- 画像は合成音を流したデモ(`tools/Snapshot.cpp` で書き出し)。DAW で撮り直す場合は、ドラムバスに挿して再生中、ゲイン表示に打点ごとの朱色の線が出ている瞬間を撮る
- 無料版の配布ファイル: GitHub Releases の下書き(Hajiki Free、Actions が自動作成)
- Pro 版は公開リポジトリに置かない(手元で `-DHAJIKI_PRO=ON` でビルドして zip 化)
- 出品前に Before/After の音源(10〜15秒。「ドラムループそのまま」「PUNCH +70%」「PUNCH −50%」の3つ)を用意し、BOOTH・itch.io の説明に埋め込む

## 共通情報
- 商品名: **Hajiki**(無料版: Hajiki Free)
- キャッチコピー(30字以内): **ドラムのアタック、ノブ1つで立てる・丸める。**
- 短い説明(120字以内): ドラムの鳴り始めを持ち上げたり丸めたりする、ワンノブのトランジェントシェイパー。入力の大きさに左右されない検出なので、挿して PUNCH を回すだけ。BEFORE/AFTER ですぐ聴き比べ。Windows 64bit VST3。
- 価格案: 無料版 0円 / Pro 版 ¥1,000(ローンチ時 ¥700)/ 海外向け $7(ローンチ時 $5)
- 動作環境: Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。レイテンシ 0
- タグ(10個): `トランジェントシェイパー` `ドラム` `アタック` `キック` `スネア` `ビートメイク` `ミックス` `VST3` `無料プラグイン` `Windows`

---

## BOOTH 用

### 商品名
Hajiki - ドラム用ワンノブ・トランジェントシェイパー(VST3 / Windows)

### 商品説明
ドラムのアタック、ノブ1つで立てる・丸める。

キックが埋もれる、スネアがぼやける、ループのアタックが強すぎて耳に痛い——
こうした悩みはコンプレッサーでも直せますが、スレッショルド・アタック・リリースの組み合わせを探すのは意外と大変です。
Hajiki は音の「鳴り始め」と「余韻」を見分けて、その部分だけ音量を上げ下げします。
入力の大きさに左右されない検出なので、スレッショルドは不要。トラックに挿して PUNCH を回すだけです。

■ できること
・PUNCH(1ノブ):右に回すとアタックが立ち(余韻は少し締まる)、左に回すとアタックが丸まる(余韻は少し伸びる)。ダブルクリックで 0
・BEFORE / AFTER:原音とかけた音をワンクリックで切り替えて聴き比べ(10ms でなめらかに切替、プチッといわない)
・ゲイン表示:直近約1.3秒の「どこを何 dB 持ち上げ/下げたか」が流れる表示(持ち上げ=朱色 / 下げ=青)
・入力レベルに依存しない検出:小さいトラックでも大きいトラックでも同じかかり方
・ベースやパッドのような鳴りっぱなしの音はほぼ触らない。無音やノイズの床も持ち上げない
・レイテンシ 0。モノラル/ステレオ対応(左右は同じかかり方)
・プリセット9種(Kick Punch / Snare Crack / Tight Room / Fat Toms / Soft Overheads / Loop Smack / Kick Low End Only / Tame Clicky Kick など)
・Pro 版のみ:
  - ATTACK / SUSTAIN:アタックと余韻を個別に調整(PUNCH に足し込み)。ルームマイクの鳴りを締める・タムの胴鳴りを伸ばす
  - SPEED:アタックとみなす長さ(約5〜42ms)。短いほどクリック、長いほど胴鳴りまで持ち上がる
  - FOCUS:FULL / LOW(指定周波数より下だけ)/ HIGH(上だけ)。キックの胴だけ、スネアのスナッピーだけ、など
  - MIX:原音と混ぜるパラレル処理

■ 使いどころ
・打ち込みのキック・スネアをミックスの中で前に出したいとき(まず PUNCH +50% から)
・サンプルのドラムループのアタックを整えたい/強すぎるアタックを丸めたいとき
・宅録ドラムのルームやオーバーヘッドの鳴りを締めたいとき(Pro の SUSTAIN −)
・アコギのストロークやピアノのアタックを少し立てたいとき

■ 動作環境
Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。レイテンシ 0。
※ macOS / AU には未対応です。

■ 無料版と有料版の違い
| | 無料版(Hajiki Free) | Pro 版(Hajiki) |
|---|---|---|
| PUNCH(1ノブ)/ OUTPUT / BEFORE・AFTER | ○ | ○ |
| ゲイン表示 | ○ | ○ |
| プリセット9種 | ○(PUNCH のみ反映) | ○ |
| ATTACK / SUSTAIN 個別 | − | ○ |
| SPEED(検出の速さ) | 標準で固定 | ○ |
| FOCUS(低域だけ / 高域だけ) | 全帯域のみ | ○ |
| MIX(パラレル) | 100% 固定 | ○ |

まず無料版でお手持ちのドラムに挿してから、Pro 版をご検討ください。

■ 内容物
Hajiki.vst3 / Hajiki.exe(スタンドアロン)/ 導入手順(テキスト)

■ 導入方法
Hajiki.vst3 を `C:\Program Files\Common Files\VST3\` にコピーし、DAW でプラグインを再スキャンしてください。キック・スネアなどのトラック、またはドラムバスのインサートに挿して使います。

### 価格
¥1,000(ローンチ期間 ¥700)。無料版は 0円商品として別に出品(または同じ商品ページのバリエーションで 0円)。

### タグ
トランジェントシェイパー / ドラム / アタック / キック / スネア / ビートメイク / ミックス / VST3 / 無料プラグイン / Windows

---

## itch.io 用

### Title
Hajiki — One-Knob Drum Transient Shaper (VST3, Windows)

### Short description / Tagline
Make your drums snap — or soften them — with one knob.

### Description
Hajiki shapes the attack and sustain of drums with a single PUNCH knob.
Turn it right for a sharper attack (and a slightly tighter tail), left for a softer attack (and a slightly longer tail).
Detection works on level differences, not a threshold, so it behaves the same on quiet and loud tracks — just insert it and turn the knob.

**Features**
- PUNCH: one bipolar knob for attack up / down (double-click to reset)
- BEFORE / AFTER switch with a 10 ms crossfade for instant comparison
- Scrolling gain display (boost in red, cut in blue)
- Level-independent detection; steady tones such as bass and pads are left almost untouched; silence and noise floor are not boosted
- Zero latency, mono and stereo (linked)
- 9 presets
- **Pro only:** separate ATTACK / SUSTAIN, SPEED (attack window approx. 5–42 ms), FOCUS (full / low band only / high band only, 40 Hz–8 kHz), MIX (parallel)

**Free vs Pro**
| | Free | Pro |
|---|---|---|
| PUNCH / OUTPUT / BEFORE-AFTER / display | Yes | Yes |
| Presets | PUNCH only | Full |
| ATTACK / SUSTAIN separately | – | Yes |
| SPEED | Fixed | Yes |
| FOCUS (low / high only) | Full band | Yes |
| MIX | 100% | Yes |

**Requirements**
Windows 10/11 64-bit, a 64-bit VST3 host. Standalone app included. macOS / AU not supported.

**Install**
Copy `Hajiki.vst3` to `C:\Program Files\Common Files\VST3\` and rescan plugins in your DAW.

### Pricing
Free version: $0 (name your own price). Pro: $7 (launch: $5).

### Tags
transient-shaper, drums, vst3, audio-plugin, mixing, beatmaking, free, windows, dynamics, music-production

---

## KVR Audio 用

### Product name
Hajiki (Free: Hajiki Free)

### Category
Effect > Dynamics > Transient Shaper

### Formats / OS
VST3 (64-bit), Standalone / Windows

### Short description
One-knob drum transient shaper with level-independent detection and an instant BEFORE/AFTER switch.

### Description
Hajiki boosts or softens the attack of drums with a single PUNCH knob. Detection compares fast and slow envelopes in decibels, so it reacts the same regardless of input level and needs no threshold. Steady sounds are left almost untouched and the noise floor is not boosted. Zero latency.
The free version offers PUNCH, OUTPUT, BEFORE/AFTER and the gain display. The Pro version adds separate ATTACK / SUSTAIN, SPEED, FOCUS (low or high band only) and MIX.

### Price
Free / Pro $7

### Tags
transient shaper, drums, attack, sustain, punch, free, vst3, windows, mixing, beatmaking
