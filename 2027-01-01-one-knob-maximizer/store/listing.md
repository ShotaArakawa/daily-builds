# Atsu 出品用素材

- 画像: `screenshot.png`(Pro 版の画面。ATSU 34%、合成のビート(キック・ベース・ハット・スネア・和音)を流した直後。−13.8 LUFS で緑の「ON TARGET」)。MATCH ON の画面は `../docs/screenshot-match.png`、無料版は `../docs/screenshot-free.png`
- 画像は合成音を流したデモ(`tools/Snapshot.cpp` で書き出し)。DAW で撮り直す場合は、マスタートラックの最後に挿して曲のサビを再生中、メーターが緑になっている瞬間を撮る
- 無料版の配布ファイル: GitHub Releases の下書き(Atsu Free、Actions が自動作成)
- Pro 版は公開リポジトリに置かない(手元で `-DATSU_PRO=ON` でビルドして zip 化)
- 出品前に Before/After の音源・動画を用意する。おすすめは **ATSU を回してメーターが青 → 緑に変わり、MATCH で同じ音量のまま聴き比べる 15秒動画**

## 共通情報
- 商品名: **Atsu**(無料版: Atsu Free)
- キャッチコピー(30字以内): **ノブ1つで配信向けの音圧に。天井は超えない。**
- 短い説明(120字以内): マスターに挿して1ノブで音圧を上げるマキシマイザー。トゥルーピーク −1dBTP を超えず、配信の目標 LUFS(YouTube −14 など)との差を色で表示。同じ音量で聴き比べる MATCH 付き。Windows VST3。
- 価格案: 無料版 0円 / Pro 版 ¥1,200(ローンチ時 ¥800)/ 海外向け $8(ローンチ時 $6)
- 動作環境: Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。レイテンシ 3.3ms(48kHz で 160 サンプル、DAW が自動で補正)
- タグ(10個): `マキシマイザー` `リミッター` `音圧` `マスタリング` `LUFS` `トゥルーピーク` `歌ってみた` `VST3` `無料プラグイン` `Windows`

---

## BOOTH 用

### 商品名
Atsu - ノブ1つで配信向けの音圧に。ワンノブ・マキシマイザー(VST3 / Windows)

### 商品説明
ノブ1つで配信向けの音圧に。天井は超えない。

MIX までは自分でできたのに、YouTube やサブスクに上げると他の曲より小さく聞こえる——
Atsu はマスタートラックの最後に挿して、ATSU ノブを回すだけで音圧を上げるマキシマイザーです。
どれだけ回しても、サンプル間のピーク(トゥルーピーク)まで見て −1dBTP を超えないように止めます。
右のメーターが今のラウドネス(LUFS)を測り、目標との差を色で知らせるので、「どこまで回せばいいか」が分かります。

■ できること
・ATSU(1ノブ):回すほど音圧が上がる(+0〜+18dB)。天井 −1dBTP は超えない。ダブルクリックで 0
・LUFS メーター:ショートターム(大きな数字)・インテグレーテッド・トゥルーピークの最大。RESET で測り直し
・目標の色表示:YouTube −14 / Spotify −14 / Apple Music −16 / Amazon Music −14 / Loud Master −9 から選び、緑 = 目標どおり、青 = まだ小さい、琥珀 = 大きすぎ(配信先で下げられる)
・MATCH:かけた音を原音と同じ大きさまで下げて聴く確認用。「大きい方が良く聞こえる」錯覚なしに BEFORE / AFTER を比べられる(DAW の書き出し中は自動で無効)
・BEFORE / AFTER:原音とかけた音をワンクリックで切り替え(遅延をそろえ、10ms でなめらかに切替)
・流れる表示:直近約1.4秒の入力・出力・リミッター(琥珀)・クリップ(紫)と天井の線
・小さい音はそのまま持ち上げ、天井に届くところだけを抑える。サンプル間ピークは 8倍オーバーサンプリングで検出
・プリセット8種(Streaming -14 / Vocal Cover Master / Beat Loud / EDM Dense / Acoustic Clean / Lo-fi Glue / Apple Music -16 など)
・Pro 版のみ:
  - CEILING:天井(−3〜0dBTP)
  - RELEASE:リミッターの戻りの速さ(10〜500ms)。短いほど大きく、長いほど自然
  - STYLE:CLEAN(リミッターだけ)/ SMOOTH(ピークをやわらかく丸める)/ LOUD(密度重視)
  - WIDTH:ステレオの広がり(0〜200%)
  - AUTO TARGET:曲のいちばん盛り上がる所を 8 秒流すと、目標の LUFS になる ATSU を自動で探して合わせる

■ 使いどころ
・歌ってみた・宅録の MIX が終わったあと、配信用に音圧をそろえたいとき(まず目標を YouTube −14 にして、メーターが緑になるまで ATSU を回す)
・ビートを配るときに、他のビートと並べても小さく聞こえないようにしたいとき(Pro で LOUD)
・アコースティックやバラードを自然なまま少しだけ持ち上げたいとき(Pro で CLEAN・RELEASE 長め)

■ 動作環境
Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。レイテンシ 3.3ms(DAW が自動で補正)。
※ macOS / AU には未対応です。

■ 無料版と有料版の違い
| | 無料版(Atsu Free) | Pro 版(Atsu) |
|---|---|---|
| ATSU(1ノブ)/ BEFORE・AFTER / MATCH | ○ | ○ |
| LUFS メーター・目標の色表示・流れる表示 | ○ | ○ |
| プリセット8種 | ○(ATSU のみ反映) | ○ |
| CEILING(天井) | −1dBTP 固定 | −3〜0dBTP |
| RELEASE | 80ms 固定 | 10〜500ms |
| STYLE | SMOOTH 固定 | CLEAN / SMOOTH / LOUD |
| WIDTH | 100% 固定 | 0〜200% |
| AUTO TARGET(LUFS 自動合わせ) | × | ○ |

まず無料版でお手持ちの曲に挿してから、Pro 版をご検討ください。

■ 内容物
Atsu.vst3 / Atsu.exe(スタンドアロン)/ 導入手順(テキスト)

■ 導入方法
Atsu.vst3 を `C:\Program Files\Common Files\VST3\` にコピーし、DAW でプラグインを再スキャンしてください。マスタートラックのインサートの **いちばん最後** に挿して使います。

### 価格
¥1,200(ローンチ期間 ¥800)。無料版は 0円商品として別に出品(または同じ商品ページのバリエーションで 0円)。

### タグ
マキシマイザー / リミッター / 音圧 / マスタリング / LUFS / トゥルーピーク / 歌ってみた / VST3 / 無料プラグイン / Windows

---

## itch.io 用

### Title
Atsu — One-Knob Maximizer for Streaming Loudness (VST3, Windows)

### Short description / Tagline
Louder with one knob. Never over the ceiling.

### Description
Put Atsu last on your master bus and turn one knob. It raises the loudness while stopping inter-sample peaks at −1 dBTP, and a built-in LUFS meter tells you by colour when you hit your streaming target.

**Features**
- ATSU: one knob, +0 to +18 dB of drive; the true-peak ceiling is never exceeded (double-click to reset)
- LUFS meter: short-term, integrated and true-peak max (BS.1770 / EBU R128)
- Targets: YouTube −14, Spotify −14, Apple Music −16, Amazon Music −14, Loud Master −9. Green = on target, blue = too quiet, amber = too loud (will be turned down)
- MATCH: listen to the processed sound at the same loudness as the original, so louder does not fool your ears (ignored during offline export)
- BEFORE / AFTER switch, latency-compensated, with a 10 ms crossfade
- 8x oversampled true-peak detection with a 2 ms look-ahead
- Scrolling display: input, output, limiting (amber), clipping (purple) and the ceiling line
- 8 presets
- **Pro only:** CEILING (−3 to 0 dBTP), RELEASE (10–500 ms), STYLE (Clean / Smooth / Loud), stereo WIDTH (0–200%), AUTO TARGET (play 8 seconds of your song and Atsu finds the ATSU setting that hits your LUFS target)

**Free vs Pro**
| | Free | Pro |
|---|---|---|
| ATSU / BEFORE-AFTER / MATCH / meter / display | Yes | Yes |
| Presets | ATSU only | Full |
| Ceiling | −1 dBTP | −3 to 0 dBTP |
| Release | 80 ms | 10–500 ms |
| Style | Smooth | Clean / Smooth / Loud |
| Width | 100% | 0–200% |
| Auto Target | No | Yes |

**Requirements**
Windows 10/11 64-bit, a 64-bit VST3 host. Standalone app included. Latency 3.3 ms at 48 kHz (compensated by the host). macOS / AU not supported.

**Install**
Copy `Atsu.vst3` to `C:\Program Files\Common Files\VST3\` and rescan plugins in your DAW. Insert it last on the master bus.

### Pricing
Free version: $0 (name your own price). Pro: $8 (launch: $6).

### Tags
maximizer, limiter, loudness, mastering, lufs, true-peak, vst3, audio-plugin, free, windows

---

## KVR Audio 用

### Product name
Atsu (Free: Atsu Free)

### Category
Effect > Dynamics > Limiter / Maximizer

### Formats / OS
VST3 (64-bit), Standalone / Windows

### Short description
One-knob true-peak maximizer with a built-in LUFS meter that shows by colour when you reach your streaming target, plus level-matched A/B listening.

### Description
Atsu drives the signal by up to +18 dB into an optional soft clipper and an 8x-oversampled true-peak look-ahead limiter (2 ms), keeping the output at or below the ceiling (−1 dBTP in the free version). A BS.1770 / EBU R128 meter shows short-term and integrated loudness and true-peak max, coloured against the selected target (YouTube / Spotify −14, Apple Music −16, Amazon Music −14, Loud −9). MATCH lowers the processed signal to the loudness of the original for fair A/B comparisons. Latency is 160 samples at 48 kHz.
The free version offers ATSU, BEFORE/AFTER, MATCH, the meter and the display. The Pro version adds CEILING (−3 to 0 dBTP), RELEASE (10–500 ms), STYLE (Clean / Smooth / Loud), stereo WIDTH and AUTO TARGET (finds the drive that hits the target LUFS from 8 seconds of audio).

### Price
Free / Pro $8

### Tags
maximizer, limiter, true peak, loudness, lufs, mastering, free, vst3, windows, streaming
