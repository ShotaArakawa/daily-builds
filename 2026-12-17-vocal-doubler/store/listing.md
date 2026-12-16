# WingVox 出品用素材

- 画像: `screenshot.png`(Pro 版の画面。プリセット「Big Hook (6 voices)」で6声部が左右に広がった状態)。無料版の画面は `../docs/screenshot-free.png`
- 画像は合成した声っぽい音を流したデモ(`tools/Snapshot.cpp` で書き出し)。実際の歌で撮り直す場合は README の「出品用スクリーンショットの書き出し」か、DAW のボーカルトラックに挿して再生中の画面を撮る
- 無料版の配布ファイル: GitHub Releases の下書き(WingVox Free、Actions が自動作成)
- Pro 版は公開リポジトリに置かない(手元で `-DWINGVOX_PRO=ON` でビルドして zip 化)
- 出品前に Before/After の音源(10〜15秒)を用意し、BOOTH・itch.io の説明に埋め込む

## 共通情報
- 商品名: **WingVox**(無料版: WingVox Free)
- キャッチコピー(30字以内): **ノブ1つで、歌を左右に広げるダブラー。**
- 短い説明(120字以内): 1本録りのボーカルを、2回歌って重ねたように左右へ自然に広げるダブラー(ADT)。ノブ1つで音量・揺れ・ズレ時間が連動し、モノラル再生での痩せも相関メーターで確認できます。Windows 64bit VST3。
- 価格案: 無料版 0円 / Pro 版 ¥1,000(ローンチ時 ¥700)/ 海外向け $7(ローンチ時 $5)
- 動作環境: Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき
- タグ(10個): `ダブラー` `ダブリング` `ADT` `ボーカル` `ステレオ` `歌ってみた` `MIX` `VST3` `無料プラグイン` `Windows`

---

## BOOTH 用

### 商品名
WingVox - ボーカル用ワンノブ・ダブラー(VST3 / Windows)

### 商品説明
ノブ1つで、歌を左右に広げるダブラー。

サビで声を厚く・広くしたいとき、本来は同じパートを2回以上歌って左右に振る「ダブリング」をします。
WingVox は、1本録りのボーカルから「もう1回歌ったような声」を作って左右に置くプラグインです。
WIDTH ノブを上げるだけで、ダブルの音量・ピッチの揺れ・タイミングのズレ・左右の広がりがまとめて変わります。
原音は真ん中にそのまま(遅れなし)残るので、歌の芯はぼやけません。

■ できること
・WIDTH(1ノブ):ダブルの音量・揺れの深さ・ズレ時間(約10〜40ms)・広がりが連動
・ダブルはそれぞれ別のテンポでゆっくり揺れる(数セント程度のピッチ揺れ)ので、機械的なコーラスっぽさが出にくい
・MONO CHECK ボタン:モノラルにまとめて聴ける(スマホのスピーカー・店内放送などで声が痩せないかの確認)
・MONO COMPAT(相関メーター):左右の関係を -1〜+1 で表示。マイナス側(打ち消しが出る状態)は赤で表示
・定位の表示:ダブルが左右のどこに、どれくらい遅れて置かれているかを点で表示
・ダブルには自動でローカット(150Hz)がかかり、低域がもたつかない
・モノラルトラックに挿すとステレオに広げて出力
・プリセット8種(Natural ADT / Wide Chorus Vocal / Big Hook / Rap Ad-lib / Octave Down Double など)
・Pro 版のみ:
  - VOICES:ダブルの数を 2 / 4 / 6 に(数を変えても音量はほぼ同じ)
  - SHIFT:ダブルの音程を ±12 半音ずらす(オクターブ下で太く、オクターブ上で空気感、3度上でハモり風)
  - LOW CUT:ダブルのローカットを 20〜800Hz で調整
  - SPREAD:左右に振る幅を調整

■ 使いどころ
・歌ってみた・オリジナル曲のサビを広く・厚くしたいとき(1本しか録っていなくても)
・ラップのアドリブ・合いの手を左右に散らす
・コーラスパートを少ないテイクで厚くする
・弾き語り配信のアーカイブ音源を少しだけ広げる

■ 動作環境
Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。レイテンシ 0。
※ macOS / AU には未対応です。

■ 無料版と有料版の違い
| | 無料版(WingVox Free) | Pro 版(WingVox) |
|---|---|---|
| WIDTH(1ノブ)/ OUTPUT | ○ | ○ |
| MONO CHECK・相関メーター・定位の表示 | ○ | ○ |
| プリセット8種 | ○(WIDTH のみ反映) | ○ |
| ダブルの数(VOICES) | 2 固定 | 2 / 4 / 6 |
| 音程ずらし(SHIFT) | – | ±12 半音 |
| ローカット(LOW CUT) | 150Hz 固定 | 20〜800Hz |
| 広がり(SPREAD) | WIDTH に連動 | 個別に調整 |

まず無料版でお手持ちの歌に挿してから、Pro 版をご検討ください。

※ SHIFT は軽い処理のピッチシフトです。小さな音程差(オクターブ・3度など)を薄く重ねる用途向けで、大きく混ぜると少しザラついた質感になります。

■ 内容物
WingVox.vst3 / WingVox.exe(スタンドアロン)/ 導入手順(テキスト)

■ 導入方法
WingVox.vst3 を `C:\Program Files\Common Files\VST3\` にコピーし、DAW でプラグインを再スキャンしてください。ボーカルトラック(または AUX)に挿して使います。

### 価格
¥1,000(ローンチ期間 ¥700)。無料版は 0円商品として別に出品(または同じ商品ページのバリエーションで 0円)。

### タグ
ダブラー / ダブリング / ADT / ボーカル / ステレオ / 歌ってみた / MIX / VST3 / 無料プラグイン / Windows

---

## itch.io 用

### Title
WingVox — One-Knob Vocal Doubler (VST3)

### Short description(Tagline)
One knob to spread a single vocal take across the stereo field.

### Description
WingVox turns a single vocal take into a natural-sounding double track, placed left and right while your original stays dry and centred (zero latency). Turn up WIDTH and the double's level, pitch drift, timing offset and stereo spread all move together.

**Features**
- WIDTH (one knob): double level, drift depth, timing offset (about 10–40 ms) and stereo spread in one control
- Each double drifts at its own slow, random rate (a few cents of pitch movement), so it sounds less like a chorus and more like a second performance
- MONO CHECK button to hear the mono fold-down
- Correlation meter (-1 to +1) with a red zone for phase cancellation risk
- Stereo field display showing where each double sits and how late it is
- Automatic 150 Hz low cut on the doubles
- Mono in → stereo out
- 8 presets (Natural ADT, Wide Chorus Vocal, Big Hook, Rap Ad-lib, Octave Down Double and more)
- **Full version only:** VOICES 2 / 4 / 6 (level-matched), SHIFT ±12 semitones for octave or harmony-style doubles, adjustable LOW CUT (20–800 Hz), SPREAD

**System requirements**
Windows 10/11 64-bit, a 64-bit VST3 host. Standalone app included. Zero latency. No macOS/AU build yet.

**Free vs full version**
- Free: WIDTH, OUTPUT, MONO CHECK, correlation meter, 2 voices, fixed 150 Hz low cut
- Full: + 4/6 voices + SHIFT + adjustable LOW CUT + SPREAD

SHIFT uses a lightweight pitch shifter meant for subtle octave or harmony layers; it gets slightly grainy when pushed loud.

**Install**
Copy `WingVox.vst3` to `C:\Program Files\Common Files\VST3\`, rescan plugins in your DAW and insert it on a vocal track or an aux.

### Pricing
Free version: $0 (or "name your own price", minimum $0). Full version: $7 (launch price $5).

### Tags
doubler, vocal, adt, stereo-widener, mixing, vst3, audio-plugin, free, windows, singing

---

## KVR Audio 用

### Product name
WingVox

### Product type / Category
Effect plugin — Doubler / Stereo Widener

### Formats / OS
VST3 (64-bit), Standalone — Windows

### Short description
One-knob vocal doubler (ADT) with slow random drift per voice, a mono check button and a correlation meter.

### Description
WingVox creates artificial double tracking for vocals. The dry signal passes through untouched in the centre (zero latency) while delayed, slowly drifting copies are panned left and right.

- One WIDTH control maps double level, drift depth (smooth random delay modulation, a few cents of pitch movement), base delay (about 10–40 ms) and spread
- Per-voice independent drift rates, so the comb filtering in mono does not sit on one fixed frequency
- MONO CHECK fold-down and a -1..+1 correlation meter
- High-passed doubles (150 Hz) with a gentle high cut
- Mono-to-stereo and stereo-to-stereo layouts
- Full version adds 2/4/6 level-matched voices, ±12 semitone shift for octave or harmony-style doubles, adjustable low cut and spread

**WingVox Free** includes WIDTH, OUTPUT, MONO CHECK, the correlation meter and 2 voices.

### Price
Free (WingVox Free) / USD 7 (WingVox full version, launch price USD 5)

### Tags
doubler, adt, vocal, stereo, widener, chorus, mixing, vst3, freeware, windows
