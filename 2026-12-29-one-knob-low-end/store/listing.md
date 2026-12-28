# Zuun 出品用素材

- 画像: `screenshot.png`(Pro 版の画面。ZUUN 70%、合成の「キック + ベース(55Hz / 41Hz)」を流した直後)。PHONE ON の画面は `../docs/screenshot-phone.png`、無料版は `../docs/screenshot-free.png`
- 画像は合成音を流したデモ(`tools/Snapshot.cpp` で書き出し)。DAW で撮り直す場合は、ベースかキックのトラックに挿して再生中、紫(倍音)と青(サブ)の線が出ている瞬間を撮る
- 無料版の配布ファイル: GitHub Releases の下書き(Zuun Free、Actions が自動作成)
- Pro 版は公開リポジトリに置かない(手元で `-DZUUN_PRO=ON` でビルドして zip 化)
- 出品前に Before/After の音源・動画を用意する。おすすめは **スマホのスピーカーで再生した様子を撮った 10秒動画**(「そのまま → ZUUN 70%」で低音が聞こえ始める)。PHONE ボタンで画面上でも同じ比較ができる

## 共通情報
- 商品名: **Zuun**(無料版: Zuun Free)
- キャッチコピー(30字以内): **スマホでも聞こえる低音を、ノブ1つで。**
- 短い説明(120字以内): ベースやキックに倍音とサブ(1オクターブ下)を足して、スマホやノートPCの小さいスピーカーでも低音が聞こえるようにするワンノブ・プラグイン。低域のモノ化とリミッター付きで割れにくい。Windows 64bit VST3。
- 価格案: 無料版 0円 / Pro 版 ¥1,000(ローンチ時 ¥700)/ 海外向け $7(ローンチ時 $5)
- 動作環境: Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。レイテンシ 1.5ms(DAW が自動で補正)
- タグ(10個): `低音` `ベース` `サブベース` `倍音` `キック` `808` `ビートメイク` `VST3` `無料プラグイン` `Windows`

---

## BOOTH 用

### 商品名
Zuun - スマホでも聞こえる低音を足すワンノブ・プラグイン(VST3 / Windows)

### 商品説明
スマホでも聞こえる低音を、ノブ1つで。

ヘッドホンでは太く聞こえるベースやキックが、スマホやノートPCのスピーカーで再生すると消えてしまう——
小さいスピーカーは 100Hz より下をほとんど鳴らせないためです。
Zuun はベースの低い成分から「倍音」(2・3・4倍の高さの音)を作って足し、小さいスピーカーでも低音の存在が分かるようにします。
同時に 1オクターブ下の「サブ」も足せるので、大きいスピーカーやイヤホンでは重さが増します。
トラックに挿して ZUUN を回すだけ。原音はそのまま残し、足りない成分だけを足します。

■ できること
・ZUUN(1ノブ):回すほど倍音とサブが足される(無料版は 倍音 60% / サブ 40%、100Hz より下が対象)。ダブルクリックで 0
・PHONE:スマホのスピーカー相当(220Hz より下を切る)で聴く確認用ボタン。ZUUN を回したときの違いがその場で分かる(書き出し前に OFF)
・BEFORE / AFTER:原音とかけた音をワンクリックで切り替えて聴き比べ(遅延をそろえ、10ms でなめらかに切替)
・低域のモノ化:100Hz より下の左右のずれを消してセンターにまとめる(ステレオのシンセベースもクラブで安定)
・リミッター:最後に先読みのピークリミッター(天井 −0.3dBFS)が入るので、低音を足しても割れにくい
・表示:直近約1.4秒の「低域の大きさ」「足した倍音(紫)」「足したサブ(青)」「リミッター(琥珀)」が流れる表示
・入力の大きさに依存しない倍音の作り方:小さいトラックでも大きいトラックでも同じ割合で足される。無音やノイズの床には何も足さない
・高い音(ボーカル・ハイハットなど)は触らない
・プリセット9種(Phone Bass / 808 Sub Weight / Kick Thump / Synth Bass Grit / Lo-fi Warm Bottom / Deep House Sub など)
・Pro 版のみ:
  - FREQ:低音として扱う上限(40〜250Hz)。キックだけ・ベースの胴まで、など
  - SUB / HARM:サブと倍音の割合(左いっぱい = サブだけ、右いっぱい = 倍音だけ)
  - MONO BELOW:モノにする周波数(OFF〜300Hz)

■ 使いどころ
・スマホで聴かれる曲(TikTok・Shorts・Reels 用の音源など)で、ベースが聞こえないと感じたとき(まず ZUUN 50% から)
・808 やサブベースに重さを足したいとき(Pro で SUB 寄り)
・Lo-fi や宅録で、ベースの輪郭をはっきりさせたいとき
・キックの「ドン」が小さいスピーカーで消えるとき(キックのトラックに挿して ZUUN 40〜60%)

■ 動作環境
Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。レイテンシ 1.5ms(DAW が自動で補正)。
※ macOS / AU には未対応です。

■ 無料版と有料版の違い
| | 無料版(Zuun Free) | Pro 版(Zuun) |
|---|---|---|
| ZUUN(1ノブ)/ OUTPUT / BEFORE・AFTER / PHONE | ○ | ○ |
| 表示・リミッター | ○ | ○ |
| プリセット9種 | ○(ZUUN のみ反映) | ○ |
| FREQ(対象の帯域 40〜250Hz) | 100Hz 固定 | ○ |
| SUB / HARM(サブと倍音の割合) | 40 / 60 固定 | ○ |
| MONO BELOW(モノ化の幅) | 100Hz 固定 | ○(OFF も可) |

まず無料版でお手持ちのベースやキックに挿してから、Pro 版をご検討ください。

■ 内容物
Zuun.vst3 / Zuun.exe(スタンドアロン)/ 導入手順(テキスト)

■ 導入方法
Zuun.vst3 を `C:\Program Files\Common Files\VST3\` にコピーし、DAW でプラグインを再スキャンしてください。ベース・キック・808 などのトラックのインサートに挿して使います。

### 価格
¥1,000(ローンチ期間 ¥700)。無料版は 0円商品として別に出品(または同じ商品ページのバリエーションで 0円)。

### タグ
低音 / ベース / サブベース / 倍音 / キック / 808 / ビートメイク / VST3 / 無料プラグイン / Windows

---

## itch.io 用

### Title
Zuun — One-Knob Low End: Bass You Can Hear on Phones (VST3, Windows)

### Short description / Tagline
Make your bass audible on phone speakers — with one knob.

### Description
Small speakers (phones, laptops) can barely reproduce anything below 100 Hz, so bass and kicks that sound big on headphones often disappear.
Zuun generates harmonics (2nd, 3rd and 4th) from the low end so your ear still hears the bass on small speakers, and adds a sub-octave for extra weight on big speakers and earbuds.
The original signal is kept as-is; Zuun only adds what is missing.

**Features**
- ZUUN: one knob for harmonics + sub (double-click to reset)
- PHONE: monitor through a phone-speaker-like high-pass to hear the difference instantly (turn off before export)
- BEFORE / AFTER switch, latency-compensated, with a 10 ms crossfade
- Low-end mono below 100 Hz
- Look-ahead peak limiter (ceiling −0.3 dBFS) so the added low end does not clip
- Scrolling display: low input, added harmonics (purple), added sub (blue), limiter (amber)
- Level-independent harmonic generation; silence and noise floor get nothing added; highs are untouched
- 9 presets
- **Pro only:** FREQ (40–250 Hz), SUB / HARM balance, MONO BELOW (off–300 Hz)

**Free vs Pro**
| | Free | Pro |
|---|---|---|
| ZUUN / OUTPUT / BEFORE-AFTER / PHONE / display / limiter | Yes | Yes |
| Presets | ZUUN only | Full |
| FREQ | 100 Hz | 40–250 Hz |
| SUB / HARM balance | 40 / 60 | Adjustable |
| MONO BELOW | 100 Hz | Off–300 Hz |

**Requirements**
Windows 10/11 64-bit, a 64-bit VST3 host. Standalone app included. Latency 1.5 ms (compensated by the host). macOS / AU not supported.

**Install**
Copy `Zuun.vst3` to `C:\Program Files\Common Files\VST3\` and rescan plugins in your DAW.

### Pricing
Free version: $0 (name your own price). Pro: $7 (launch: $5).

### Tags
bass, sub-bass, harmonics, low-end, vst3, audio-plugin, mixing, beatmaking, free, windows

---

## KVR Audio 用

### Product name
Zuun (Free: Zuun Free)

### Category
Effect > Distortion / Saturation > Bass Enhancer

### Formats / OS
VST3 (64-bit), Standalone / Windows

### Short description
One-knob bass enhancer: adds harmonics and a sub-octave so the low end is audible on phone speakers, with low-end mono and a look-ahead limiter.

### Description
Zuun extracts the low end (below 100 Hz in the free version), generates level-independent 2nd/3rd/4th harmonics and a sub-octave from it, and adds them to the untouched original. A PHONE monitor button lets you hear the result through a phone-speaker-like filter, and a look-ahead limiter (−0.3 dBFS) keeps the output from clipping. Latency is 1.5 ms.
The free version offers ZUUN, OUTPUT, BEFORE/AFTER, PHONE and the display. The Pro version adds FREQ (40–250 Hz), the SUB / HARM balance and MONO BELOW (off–300 Hz).

### Price
Free / Pro $7

### Tags
bass enhancer, sub bass, harmonics, low end, saturation, free, vst3, windows, mixing, beatmaking
