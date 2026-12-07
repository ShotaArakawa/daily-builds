# SilkEss 出品用素材

- 画像: `screenshot.png`(プラグイン画面。Pro 版の画面なので Mode / Detect が操作可能な状態)、`booth-1.png`〜`booth-5.png`(BOOTH 用の商品画像)
- 無料版の配布ファイル: GitHub Releases の下書き(SilkEss Free、Actions が自動作成)
- 有料版は公開リポジトリに置かない(手元で `-DSILK_PRO=ON` でビルドして zip 化)

## 共通情報
- 商品名: **SilkEss**(無料版: SilkEss Free)
- キャッチコピー(30字以内): **痛いサ行を、ノブ4つでやわらかく。**
- 短い説明(120字以内): 歌ってみた・宅録ボーカル向けのディエッサー。ノブ4つとプリセットでサ行・シャ行の刺さりを抑え、削っている帯域を聴きながら調整できます。Windows 64bit VST3。
- 価格案: 無料版 0円 / 有料版 ¥1,200(ローンチ時 ¥800)/ 海外向け $9(ローンチ時 $6)
- 動作環境: Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。OBS の VST3 フィルタでも使用可
- タグ(10個): `ディエッサー` `歯擦音` `ボーカル` `歌ってみた` `MIX` `VST3` `DTM` `配信` `無料プラグイン` `Windows`

---

## BOOTH 用

### 商品名
SilkEss - ボーカル向けディエッサー(VST3 / Windows)

### 商品説明
痛いサ行を、ノブ4つでやわらかく。

SilkEss は、歌ってみた・宅録ボーカルの「サ行・シャ行が耳に刺さる」を手早く直すためのディエッサーです。
FREQ・THRESHOLD・RANGE・OUTPUT の4つのノブとプリセットだけで、迷わず調整できます。

■ できること
・FREQ(2〜12kHz):削る帯域を選ぶ
・THRESHOLD:どのくらいの大きさから削るか
・RANGE(最大 24dB):削る量の上限。かけすぎて舌足らずになるのを防ぎます
・OUTPUT(±12dB)
・Listen:削っている帯域だけを聴いて、FREQ をサ行に合わせられます
・GR メーター:いま何 dB 削っているかを表示
・プリセット5種(Female Vocal / Male Vocal / Gentle (Podcast/VTuber) など)
・レイテンシ 0、モノラル/ステレオ対応
・有料版のみ:Split モード(高域だけを下げるので声がこもりにくい)、Auto 検出(歌の音量が変わっても効き方が一定)

■ 使いどころ
・歌ってみたの MIX で、ボーカルのサ行・シャ行・ツの刺さりを抑える
・コンプや EQ で高域を上げたあとの歯擦音対策
・配信・ポッドキャストのマイク音声(OBS の VST3 フィルタに挿す)
・ハイハットやシンバルが耳に痛いときの補正にも

■ 動作環境
Windows 10/11 64bit、VST3 対応 DAW(64bit)。スタンドアロン版つき。
※ macOS / AU には未対応です。

■ 無料版と有料版の違い
| | 無料版(SilkEss Free) | 有料版(SilkEss) |
|---|---|---|
| FREQ / THRESHOLD / RANGE / OUTPUT | ○ | ○ |
| Listen・GR メーター・プリセット | ○ | ○ |
| Wide モード(全体を下げる) | ○ | ○ |
| Split モード(高域だけ下げる) | – | ○ |
| Auto 検出(音量に追従) | – | ○ |

まず無料版で音を確かめてから、有料版をご検討ください。

■ 内容物
SilkEss.vst3 / SilkEss.exe(スタンドアロン)/ 導入手順(テキスト)

■ 導入方法
SilkEss.vst3 を `C:\Program Files\Common Files\VST3\` にコピーし、DAW でプラグインを再スキャンしてください。

### 価格
¥1,200(ローンチ期間 ¥800)。無料版は 0円商品として別に出品(または同じ商品ページのバリエーションで 0円)。

### タグ
ディエッサー / 歯擦音 / ボーカル / 歌ってみた / MIX / VST3 / DTM / 配信 / 無料プラグイン / Windows

---

## itch.io 用

### Title
SilkEss — Vocal De-Esser (VST3)

### Short description(Tagline)
Tame harsh "s" sounds with four knobs.

### Description
SilkEss is a simple de-esser for home-recorded vocals, covers and podcasts. Four knobs and a few presets get harsh sibilance under control without dulling the voice.

**Features**
- FREQ (2–12 kHz), THRESHOLD, RANGE (up to 24 dB), OUTPUT (±12 dB)
- Listen: solo the band being reduced to find the right frequency
- Gain-reduction meter
- 5 presets (Female Vocal, Male Vocal, Gentle (Podcast/VTuber), ...)
- Zero latency, mono and stereo
- **Full version only:** Split mode (reduces only the highs, so the voice stays full) and Auto detection (consistent reduction even when the singer's level changes)

**Use it for**
- Sibilance on lead vocals in cover songs and home recordings
- Cleaning up highs after a bright EQ or heavy compression
- Streaming / podcast microphones (works as a VST3 filter in OBS)
- Taming harsh hi-hats and cymbals

**System requirements**
Windows 10/11 64-bit, a 64-bit VST3 host. Standalone app included. No macOS/AU build yet.

**Free vs full version**
- Free: all four knobs, Listen, meter, presets, Wide mode
- Full: + Split mode + Auto detection

**Install**
Copy `SilkEss.vst3` to `C:\Program Files\Common Files\VST3\` and rescan plugins in your DAW.

### Pricing
Free version: $0 (or "name your own price", minimum $0). Full version: $9 (launch price $6).

### Tags
de-esser, sibilance, vocals, mixing, vst3, audio-plugin, podcast, streaming, free, windows

---

## KVR Audio 用

### Product name
SilkEss

### Product type / Category
Effect plugin — De-Esser (Dynamics)

### Formats / OS
VST3 (64-bit), Standalone — Windows

### Short description
Simple vocal de-esser with four knobs, a Listen button and a gain-reduction meter. Zero latency.

### Description
SilkEss reduces harsh sibilance on vocals with a minimal set of controls.

- FREQ 2–12 kHz, THRESHOLD, RANGE (max reduction up to 24 dB), OUTPUT
- Band-pass detection, 4:1 soft-knee gain computer, stereo-linked
- Listen mode to solo the detection band, gain-reduction meter, 5 presets
- Zero latency, mono/stereo
- Full version adds Split mode (dynamic high-shelf, keeps low/mid body) and Auto (relative) detection

**SilkEss Free** includes everything except Split mode and Auto detection.

### Price
Free (SilkEss Free) / USD 9 (SilkEss full version, launch price USD 6)

### Tags
de-esser, sibilance, vocal, dynamics, mixing, podcast, obs, vst3, windows, freeware
