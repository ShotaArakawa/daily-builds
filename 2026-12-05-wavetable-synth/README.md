# PocketWave(軽量ウェーブテーブル・シンセ VST3)

![PocketWave](docs/screenshot.png)

## 概要
「重くない・迷わない・プリセットですぐ鳴る」ウェーブテーブル・シンセ。
ノートPCでも8音ポリ×ユニゾン4が CPU 1コアの約2%で動く軽さと、POSITION ノブ1つで音色がモーフする分かりやすさが売り。

- オシレーター: ウェーブテーブル(4バンク × 8フレーム)+ サブOSC(1oct下サイン)+ ユニゾン最大4(Detune / Spread)
  - Classic: サイン → 三角 → ノコギリ → 矩形 → パルス
  - Vocal: A → E → I → O → U のフォルマント(しゃべる系の音)
  - Digital: ハードシンク・ノコギリ(シンク比 1→6)
  - Organ: ドローバー 8段階
- LFO → Position(ウェーブテーブルを周期的にスキャン)。モジュレーションホイールで深さを足せる
- フィルター: 12dB/oct ローパス(TPT SVF)、Resonance、Filter Env(±6oct)、Key Track
- エンベロープ: Amp / Filter それぞれ ADSR。Velocity 感度、Glide(ポルタメント)、ピッチベンド ±2
- 8ボイス・ポリ(同じノートは再トリガー、溢れたらリリース中の小さい音から奪う)
- ファクトリープリセット16種(DAWのプログラム切替にも対応)+ ユーザープリセット保存/読込(`.pwpreset`)
- 画面下の鍵盤で Standalone 単体でも音出し可能。波形表示は LFO 込みの現在位置をリアルタイム表示
- 軽さの理由: 起動時に加算合成で作る **ミップマップ・テーブル**(倍音 512→1 の10段)で、オーバーサンプリングなしでもエイリアスが出ない。フィルター係数は16サンプルごと更新、鳴っていないボイスは処理しない
- DSP は `Source/dsp/`(`Wavetables.h` / `SynthCore.h`)に JUCE 非依存で実装 → テストが JUCE なしで回る
- フォーマット: VST3 + Standalone(JUCE 8.0.4 / CMake)
- 既存の Saturator-1 / EQ-1、DriftDelay / SilkEss(エフェクト)とは別カテゴリの **初のインストゥルメント**

## 想定ユーザー
- 初中級 DTMer(付属シンセに飽きたが Serum/Vital は難しい・重いと感じる人)
- ノートPC・低スペック PC で曲を作る学生、ボカロP の伴奏づくり
- Lo-fi / Future Bass / ボカロ系で「すぐ使えるプリセット」が欲しい人

## 集客方法
- **無料版を配布サイトへ**: KVR Audio、Plugins4Free、Bedroom Producers Blog(無料シンセは定番の人気カテゴリで記事化されやすい)、DTM系ブログの「無料シンセまとめ」
- **短尺デモ**: POSITION ノブを回して音色が変わる様子+波形表示の動きを X / YouTube Shorts / TikTok に(#DTM #無料プラグイン #シンセ)
- 「軽い」訴求: CPU メーター比較動画(ノートPCで 8音×ユニゾンでも余裕)
- **プリセットパック自体が集客になる**: 無料サンプルパック3音色(`presets/sample-pack/`)を配布 → 有料パックへ誘導。BOOTH の「プリセット」カテゴリ検索流入も狙う
- 検索流入: 「無料 シンセ 軽い」「ウェーブテーブル 無料 VST」「lightweight wavetable synth free」で配布ページ(GitHub Pages)

## 売り方と価格案
| 版 | 内容 | 価格 |
|---|---|---|
| PocketWave Free | Classic / Vocal バンク、ユニゾン1、全機能のフィルター・LFO・エンベロープ、プリセット保存/読込 | 無料 |
| PocketWave(Pro) | + Digital / Organ バンク、ユニゾン最大4(Supersaw 系) | 買い切り ¥1,500 / $12(ローンチ ¥980) |
| プリセットパック | ジャンル別 30〜50 音色(Lo-fi Keys、Future Bass、Vocaloid 伴奏、Game/Chiptune 風 など) | 各 ¥500〜¥800 |
| バンドル | Pro + パック全部 + DriftDelay / SilkEss | ¥3,500 前後 |

- 販売: Gumroad / BOOTH(手数料のみ、固定費0円)。ライセンス認証なしで開始
- プリセットパックは `.pwpreset`(XML)を zip で売るだけ → 在庫・サーバー不要。Free でも Classic/Vocal 系のパックは使える(Pro 機能部分は Classic・ユニゾン1 にフォールバック)
- `-DPW_PRO=OFF` で無料版、`ON`(既定)で有料版をビルドし分け(PLUGIN_CODE も別なので両方同時に入れられる)
- 運用コスト: 0円(配布ページは GitHub Pages)

## デプロイ・公開手順(Windows)
1. Visual Studio 2022(C++デスクトップ開発)と CMake 3.22+ を入れる
2. ビルド(JUCE は自動取得。手元にある場合は `-DFETCHCONTENT_SOURCE_DIR_JUCE=C:/path/JUCE`)
   ```powershell
   cmake -S . -B build -G "Visual Studio 17 2022" -A x64
   cmake --build build --config Release
   # 無料版
   cmake -S . -B build-free -G "Visual Studio 17 2022" -A x64 -DPW_PRO=OFF
   cmake --build build-free --config Release
   ```
3. 生成物: `build/PocketWave_artefacts/Release/VST3/PocketWave.vst3` → `C:\Program Files\Common Files\VST3\` にコピーして DAW で確認(Standalone は `.../Standalone/PocketWave.exe`)
4. テスト: `ctest --test-dir build -C Release`
5. プリセット: `ドキュメント\PocketWave\Presets\` に `.pwpreset` を置くとプリセット欄の「User / Packs」に出る(Save ボタンもここに保存)
6. zip 化して Gumroad/BOOTH(Pro・パック)、KVR・GitHub Releases(Free)にアップ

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
cmake -S . -B build-test -DPW_BUILD_PLUGIN=OFF && cmake --build build-test && ctest --test-dir build-test -V
```

## 動作確認(2026-12-05 クラウド環境 / Linux)
- DSP ユニットテスト 20 項目すべて成功
  - テーブル生成 約70ms(4バンク×8フレーム×10段)、全値が有限
  - A4 = 439.999Hz、Position 0 のサインは2倍音 -190dB 以下
  - 約5kHz のノコギリでも折り返し成分 -160dB 以下(ミップマップが効いている)
  - Cutoff 500Hz で 3.96kHz 成分 -36dB・基音 -0.4dB、リリース後にボイス解放&完全無音
  - 8ボイス上限・同音再トリガー、ユニゾン4でクリップなし、LFO で Position が全域を移動、グライド
  - 全バンク×最大レゾナンス×ユニゾン4×8音でも NaN/発散なし
  - **負荷: 8ボイス×ユニゾン4 で CPU 1コアの約2%**
- JUCE 8.0.4 で Pro 版・Free 版とも VST3 + Standalone のビルド成功(Linux)
- 仮想ディスプレイで Standalone を起動し UI 表示を確認(上のスクショ)
- 未確認: Windows でのビルド、DAW 上での実演奏・聴感、macOS(AU)

## 公開までのTODO
- [ ] Windows(VS2022)でビルドし、Reaper / Cubase / Studio One / FL Studio で動作確認(MIDI・オートメーション・プリセット切替)
- [ ] 16プリセットを耳で調整(音量差をそろえる、特に Organ と Digital)
- [ ] プラグイン名「PocketWave」の商標・同名プラグインチェック、`PLUGIN_MANUFACTURER_CODE` を確定
- [ ] 有料プリセットパック第1弾(30音色)を作る → `presets/` に置いて zip
- [ ] 15秒デモ動画(POSITION を回す+CPU メーター)と配布ページ(GitHub Pages)
- [ ] KVR 登録、Gumroad/BOOTH 出品(DriftDelay / SilkEss とのバンドルも)
- [ ] (任意)ユーザーが WAV を読み込んでテーブル化、2つ目のウェーブテーブルOSC、エフェクト(コーラス・リバーブ)、macOS 版
