# HazeFi — ワンノブ Lo-fi エフェクト(VST3)

![HazeFi](docs/screenshot.png)

## 概要
ノブ1つ(AMOUNT)を回すだけで、**ビットクラッシュ・サンプルレート低下・こもり(ローパス+軽い歪み)・テープの揺れ・レコードノイズ** がバランスよく同時にかかる Lo-fi エフェクト。
Pro 版では5つのセクションの深さを個別に調整でき、ノイズの種類(Vinyl / Tape / Hum)を選べる。

| | 無料版(HazeFi Free) | Pro 版(HazeFi) |
|---|---|---|
| AMOUNT(1ノブ)/ MIX / OUTPUT | ○ | ○ |
| プリセット6種 | ○(Amount・Mix のみ反映) | ○ |
| BITS / RATE / NOISE / TONE / WOBBLE の個別調整 | – | ○ |
| ノイズの種類 Vinyl / Tape / Hum | Vinyl 固定 | ○ |

- 信号の流れ: 揺れ(4ms 固定遅延の変調)→ ビット落とし(16→4bit)→ サンプルレート低下(→3kHz)→ ソフト歪み+ローパス(20k→1.5kHz)→ ノイズ → Mix
- レイテンシ 4ms を DAW に報告(Dry も同じだけ遅らせるので、Mix を下げても位相がずれない)
- AMOUNT=0 なら原音と完全一致。パラメータ変更は約20msで補間してプチノイズを防止
- 負荷: 全セクション最大でステレオ処理 CPU 1コアの約0.6%

## 想定ユーザー
- Lo-fi Hip Hop / チルビートの制作者、ビートメイカー(SP-404 っぽい質感が欲しい人)
- 歌ってみた・ボカロPで「電話っぽい声」「古いレコードっぽいイントロ」を作りたい人
- DTM 初心者(ビットクラッシャーやテープシミュを個別に揃えずに済む)

## 集客方法
- **Before/After の 15秒動画**(ノブを 0→100% に回すだけ)を TikTok / YouTube Shorts / X に投稿。「#lofi #beatmaker #typebeat」
- KVR Audio の無料プラグイン登録、itch.io の Audio tools、BOOTH の「VST 無料」
- 「lo-fi プラグイン 無料」「ビットクラッシャー 無料 VST」「lofi vst free」での検索流入(配布ページ=GitHub Pages)
- 既存の DriftDelay(テープディレイ)・PocketWave(シンセ)と相互リンク

## 売り方と価格案
- 無料版(1ノブ・Vinyl ノイズ固定)で間口を広げる
- Pro 版 買い切り ¥1,000(ローンチ ¥700)/ 海外 $8
- 将来: ノイズ素材の追加パック(雨音・カセットのメカノイズ等)を Pro のアップデートで追加
- バンドル案: DriftDelay + HazeFi「Lo-fi Bundle」¥2,000

## ビルド
### Windows(Visual Studio 2022)
```bat
cmake -S . -B build -G "Visual Studio 17 2022" -A x64
cmake --build build --config Release
ctest --test-dir build -C Release
```
- 無料版: `-DHAZE_PRO=OFF` を付けて configure(製品名が「HazeFi Free」になる)
- 成果物: `build/HazeFi_artefacts/Release/VST3/HazeFi.vst3` → `C:\Program Files\Common Files\VST3\` にコピー
- JUCE を手元に持っている場合は `-DFETCHCONTENT_SOURCE_DIR_JUCE=C:/path/to/JUCE`(JUCE 8.0.4 で確認)

### WSL / Linux
```bash
sudo apt install cmake ninja-build g++ libasound2-dev libx11-dev libxrandr-dev libxinerama-dev \
  libxcursor-dev libxext-dev libfreetype-dev libfontconfig1-dev libgl1-mesa-dev
cmake -S . -B build -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build build && ctest --test-dir build
```
※ WSL で作るのは Linux 版 VST3。Windows 用 .vst3 は上の Visual Studio 手順で作る。

### DSPテストだけ(JUCE不要・数秒)
```bash
cmake -S . -B build-test -DHAZE_BUILD_PLUGIN=OFF && cmake --build build-test && ctest --test-dir build-test -V
```

## デプロイ・公開手順
- `deploy.json`(`type: vst`)により、main に push すると GitHub Actions が **無料版(HazeFi Free)** を Windows でビルドし、下書きリリースに zip を置く
- DAW で動作確認 → Releases 画面で Publish → ポートフォリオサイトに自動掲載
- Pro 版は手元で `-DHAZE_PRO=ON` でビルドして BOOTH / itch.io で販売(公開リポジトリには置かない)
- 出品文・タグは [`store/listing.md`](store/listing.md)、画面は `store/screenshot.png`

## 動作確認(2026-12-08 クラウド環境 / Linux)
- DSP ユニットテスト 22 項目すべて成功(`tests/LofiCoreTests.cpp`)
  - AMOUNT=0・MIX=0 で原音(4ms 遅延)と誤差 0
  - BITS 最大で 4bit 相当(値の種類 15)、RATE 最大で約 3kHz のサンプル&ホールド
  - TONE 最大で 10kHz −32dB / 200Hz −0.4dB
  - ノイズ: Vinyl −40 / Tape −31 / Hum −32 dBFS(rms)、ピークは −16dBFS 以下
  - WOBBLE でゼロクロス間隔が ±約6サンプル揺れる、AMOUNT を上げるほど変化量が単調に増える
  - 全部最大+大音量スパイクでも NaN/発散なし、AMOUNT を急に動かしても段差なし
  - 負荷: ステレオ 10秒を 0.058秒で処理(CPU 約0.6%)
- JUCE 8.0.4 で Pro 版・Free 版とも VST3 + Standalone のビルド成功(警告なし)
- 仮想ディスプレイで Standalone を起動し UI 表示を確認(上のスクショ / 無料版は `docs/screenshot-free.png`)
- 未確認: Windows でのビルド、DAW 上での聴感、macOS(AU)

## 公開までのTODO
- [ ] Windows(VS2022)でビルドし、Reaper / FL Studio / Cubase / Studio One で動作確認(レイテンシ補正・オートメーション・プリセット切替)
- [ ] ドラムループ・ローズピアノ・ボーカルで聴いて、無料版の固定バランス(`defaultDepths`)とプリセットを耳で調整
- [ ] 名前「HazeFi」の商標・同名プラグインチェック
- [ ] Before/After の 15秒動画を作って X / TikTok / Shorts に投稿
- [ ] Actions の下書きリリースを確認して Publish、KVR 登録、BOOTH / itch.io に出品(`store/listing.md`)
