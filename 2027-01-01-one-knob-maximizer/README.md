# Atsu — ワンノブ・マキシマイザー(配信向け音圧)(VST3)

![Atsu](docs/screenshot.png)

## 概要
マスタートラックの最後に挿して **ATSU ノブ1つで音圧を上げる** マキシマイザー。どれだけ回しても **トゥルーピーク −1dBTP(天井)を超えない**。
右のメーターが出力のラウドネス(LUFS)を測り、目標(YouTube / Spotify −14、Apple Music −16 など)との差を **色で知らせる**(緑 = 目標どおり / 青 = まだ小さい / 琥珀 = 大きすぎて配信先で下げられる)。
**MATCH** を押すと、かけた音を原音と同じ大きさまで下げて聴けるので、「大きい方が良く聞こえる」錯覚なしに BEFORE / AFTER を比べられる。
Pro 版は天井・リリース・スタイル3種・ステレオ幅に加え、**AUTO TARGET**(曲を 8 秒流すと、目標の LUFS になる ATSU を自動で探して合わせる)が使える。

| | 無料版(Atsu Free) | Pro 版(Atsu) |
|---|---|---|
| ATSU(1ノブ・+0〜+18dB)/ BEFORE・AFTER / MATCH | ○ | ○ |
| LUFS メーター(ショートターム・インテグレーテッド・トゥルーピーク)と目標の色表示 | ○ | ○ |
| 目標の選択(YouTube / Spotify / Apple Music / Amazon Music / Loud Master) | ○ | ○ |
| 流れる表示(入力・出力・リミッター・クリップ)/ プリセット8種 | ○(ATSU のみ反映) | ○ |
| CEILING(天井 −3〜0dBTP) | −1dBTP 固定 | ○ |
| RELEASE(10〜500ms) | 80ms 固定 | ○ |
| STYLE(CLEAN / SMOOTH / LOUD) | SMOOTH 固定 | ○ |
| WIDTH(ステレオ幅 0〜200%) | 100% 固定 | ○ |
| AUTO TARGET(LUFS 自動合わせ) | × | ○ |

- しくみ:
  1. WIDTH: M/S でサイドだけを 0〜2倍(100% のときは何もしない)
  2. ドライブ: ATSU 0〜100% → +0〜+18dB(20ms でなめらかに変化)
  3. スタイル: CLEAN はクリップなし。SMOOTH は天井から上の +4dB をやわらかく丸め、LOUD は天井 −3dB から丸めて +1dB で頭打ち(ひざで傾き1の tanh カーブ。残りはリミッターが受け持つ)
  4. リミッター: **8倍オーバーサンプリング(128 タップの Kaiser 窓 sinc)でサンプル間ピークまで検出** → 先読み 2ms の窓の最小値 → リリース → 同じ長さの移動平均。どの時点のゲインも必要なゲインを上回らない作りなので、天井を守る。ステレオはリンク
  5. BEFORE: 遅延をそろえた原音(10ms クロスフェード)/ MATCH: 原音とかけた音のショートターム LUFS の差だけ、かけた音を下げる(下げるだけ)。DAW のオフライン書き出し中は MATCH を自動で無視する
  6. メーター: ITU-R BS.1770-4 / EBU R128 準拠(LoudNavi と同じ計測部)。MATCH ON でも「書き出される音」を測る
  7. AUTO TARGET: 原音を 8 秒(ほぼ無音のところは飛ばす)録り、別スレッドで最初から処理し直して、出力のインテグレーテッドが目標になる ATSU を二分探索(10 回・約5秒)
- レイテンシ: 先読み 2ms + トゥルーピーク検出 64 サンプル(48kHz で 160 サンプル = 3.3ms。ホストに報告するので自動で補正される)
- モノ→モノ、モノ→ステレオ、ステレオ→ステレオ
- 負荷: 48kHz ステレオで実時間の約34倍速(CPU 1コアの約3%。精密なトゥルーピーク検出が大半)

## 想定ユーザー
- 歌ってみた・宅録・ボカロPで、自分で MIX まで終えて「音圧が足りない」「配信で小さく聞こえる」と感じている人
- ビートメイカー(YouTube / BOOTH / BandLab でビートを配る人)
- マスタリングの知識はないけれど、YouTube / Spotify / Apple Music の基準に合わせたい初心者

## 集客方法
- 「マキシマイザー 無料」「音圧 上げる プラグイン」「リミッター 無料 VST」「-14 LUFS 合わせ方」「free maximizer vst」の検索流入
- **LoudNavi(ラウドネスメーター)と並べた「マスタリング2点セット」**: LoudNavi の配布ページ・README から相互リンク。メーターで測る → Atsu で合わせる、の流れ
- 動画: ATSU を回すとメーターが青 → 緑に変わり、MATCH で同じ音量のまま聴き比べる 15秒動画(#DTM #歌ってみた #MIX)を X / Shorts / TikTok に
- KVR Audio の無料プラグイン登録(Maximizer / Limiter)、BOOTH「VST 無料」、itch.io の Audio tools
- 歌ってみた向けワンノブ(MaeVox・WingVox・HaloVox)と並べたボーカルカバー向けシリーズとしても紹介

## 売り方と価格案
- 無料版(ATSU 1ノブ + MATCH + LUFS メーター)で間口を広げる。−1dBTP 固定でも配信向けには十分
- Pro 版 買い切り ¥1,200(ローンチ ¥800)/ 海外 $8。天井・リリース・スタイル・幅と AUTO TARGET で差をつける
- バンドル案: LoudNavi Pro + Atsu Pro「配信マスタリング・セット」¥1,800
- 運用コストは 0 円(配布は GitHub Releases・BOOTH・itch.io)

## ビルド
### Windows(Visual Studio 2022)
```bat
cmake -S . -B build -G "Visual Studio 17 2022" -A x64
cmake --build build --config Release
ctest --test-dir build -C Release
```
- 無料版: `-DATSU_PRO=OFF` を付けて configure(製品名が「Atsu Free」になる)
- 成果物: `build/Atsu_artefacts/Release/VST3/Atsu.vst3` → `C:\Program Files\Common Files\VST3\` にコピー
- JUCE を手元に持っている場合は `-DFETCHCONTENT_SOURCE_DIR_JUCE=C:/path/to/JUCE`(JUCE 8.0.4 で確認)

### WSL / Linux
```bash
sudo apt install cmake ninja-build g++ libasound2-dev libx11-dev libxrandr-dev libxinerama-dev \
  libxcursor-dev libxcomposite-dev libxext-dev libfreetype-dev libfontconfig1-dev
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build build -j2 && ctest --test-dir build
```
※ WSL で作るのは Linux 版 VST3。Windows 用 .vst3 は上の Visual Studio 手順で作る。メモリが少ない環境では `-j2` 程度に抑える(LTO のリンクが重い)。

### DSPテストだけ(JUCE不要・30秒ほど)
```bash
cmake -S . -B build-test -DATSU_BUILD_PLUGIN=OFF -DCMAKE_BUILD_TYPE=Release && cmake --build build-test && ctest --test-dir build-test -V
```

### 出品用スクリーンショットの書き出し(Linux / WSL)
```bash
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release -DATSU_BUILD_SNAPSHOT=ON
cmake --build build --target AtsuSnapshot
xvfb-run -a build/AtsuSnapshot_artefacts/Release/AtsuSnapshot store/screenshot.png 34          # ATSU 34%(-14 LUFS 付近 = 緑)
xvfb-run -a build/AtsuSnapshot_artefacts/Release/AtsuSnapshot match.png 62 match              # MATCH ON
xvfb-run -a build/AtsuSnapshot_artefacts/Release/AtsuSnapshot learn.png 0 learn               # AUTO TARGET を実際に動かして確認
```

## ファイル構成
- `Source/dsp/AtsuCore.h` — JUCE 非依存の DSP(幅 → ドライブ → ソフトクリップ → トゥルーピーク先読みリミッター、BEFORE・MATCH、メーター、AUTO TARGET の探索)
- `Source/dsp/Loudness.h` — BS.1770 のラウドネス計測(LoudNavi と同じもの)
- `Source/PluginProcessor.*` — パラメータ8個・プリセット8種・表示用の履歴・AUTO TARGET の録音と解析スレッド・Free/Pro 切替(`-DATSU_PRO`)・レイテンシ報告
- `Source/PluginEditor.*` — ローズの UI、目標との差で色が変わる大きな ATSU ノブ、流れる表示、LUFS パネル、STYLE ボタン
- `tests/AtsuTests.cpp` — DSP テスト(32項目。独立した 16倍オーバーサンプリングのトゥルーピークで天井を確認)
- `tools/Snapshot.cpp` — 合成のビートを流した直後の画面を PNG に書き出すツール(AUTO TARGET の通し確認も)
- `deploy.json` — 自動ビルド(無料版)とポートフォリオ掲載
- `store/` — 出品用素材(`listing.md`・`screenshot.png`)

## デプロイ・公開手順
- `deploy.json`(`type: vst`)により、main に push すると GitHub Actions が **無料版(Atsu Free)** を Windows でビルドし、下書きリリースに zip を置く
- DAW で動作確認 → Releases 画面で Publish → ポートフォリオサイトに自動掲載
- Pro 版は手元で `-DATSU_PRO=ON` でビルドして BOOTH / itch.io で販売(公開リポジトリには置かない)
- 出品文・タグは [`store/listing.md`](store/listing.md)、画面は `store/screenshot.png`

## 動作確認(2027-01-01 クラウド環境 / Linux)
- DSP ユニットテスト 32 項目すべて成功(`tests/AtsuTests.cpp`)
  - ATSU 0%(天井より小さい素材)と BEFORE(ATSU 100% でも)は原音(遅延 160 サンプル)とビット一致
  - 小さい音は ATSU 50% でちょうど +9.000dB、リミッターは動かない
  - **トゥルーピーク**: 曲っぽい合成素材 + ATSU 100% で、3スタイル × 天井(−1 / −0.1 / −3)× 44.1 / 48 / 96kHz のすべてで天井 +0.074dB 以内(テスト側は独立した 16倍・128 タップの検出)。fs/4・45度の正弦(サンプル間ピーク +3dB)で −1.000dBTP、無音から +18dB のノイズでも −0.92dBTP
  - ラウドネス: ATSU 0 / 25 / 50 / 75 / 100% で −19.8 / −15.4 / −12.0 / −9.0 / −6.7 LUFS(単調)。同じ ATSU で LOUD ≥ SMOOTH ≥ CLEAN
  - 計測の基準: 997Hz −20dBFS ステレオ = −20.00 LUFS
  - リリース 50ms / 300ms で −1dB まで戻るのに 90ms / 535ms
  - MATCH ON: 原音 −23.8 / MATCH −23.7 LUFS(MATCH なし −8.7)。メーターは MATCH 前の音を測る。BEFORE/AFTER・MATCH の切替で段差なし
  - WIDTH 0% で L = R、200% でサイド +6.02dB・センター ±0
  - AUTO TARGET: −14 LUFS を ±0.01 で、−16 は小さい ATSU で見つける。届かない目標・もともと大きい素材・無音も正しく扱う
  - ブロックサイズ 1 と 512 で一致、モノ処理と L=R ステレオが一致、無音は無音、ランダムなパラメータ・NaN/Inf/1e30 で NaN/Inf なし・サンプルピークは天井以下、実時間の34倍速
- JUCE 8.0.4 で Pro 版・Free 版とも VST3 + Standalone のビルド成功(自分のコードからの警告なし)。Free 版は deploy.json と同じ `-DATSU_PRO=OFF -DATSU_BUILD_TESTS=OFF` で確認
- スナップショットツールで UI 表示を確認(上のスクショ / MATCH ON は `docs/screenshot-match.png` / 無料版は `docs/screenshot-free.png`)
- AUTO TARGET をプロセッサ経由で通し確認: 合成のビートで 録音 → 解析(約4.8秒)→ ATSU 33.3% に設定 → 流し直して −14.02 LUFS
- 未確認: Windows でのビルド、DAW 上での動作(オートメーション・レイテンシ補正・オフライン書き出し)、実際の曲での聴感、macOS(AU)

## 公開までのTODO
- [ ] Windows(VS2022)でビルドし、Reaper / FL Studio / Ableton Live / Cubase / Studio One で動作確認(レイテンシ補正・オートメーション・プリセット・BEFORE/AFTER・MATCH・AUTO TARGET、モノラルトラック、オフライン書き出し)
- [ ] 実際の歌ってみた MIX・ビート・アコースティック曲で、SMOOTH / LOUD のクリップ量と ATSU のカーブを耳で調整(歪みが目立つならクリップを 2倍オーバーサンプリングにする)
- [ ] 書き出した音源を LoudNavi や DAW 付属のメーターで測り、−1dBTP・LUFS 表示が一致するか確認
- [ ] 同名プラグインのチェック(「Atsu」)
- [ ] 「青 → 緑」になる 15秒動画を撮って投稿
- [ ] Releases で Publish → KVR 登録、BOOTH / itch.io に出品(`store/listing.md`)、Pro 版は手元でビルドして BOOTH へ
