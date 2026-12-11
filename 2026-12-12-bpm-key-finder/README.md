# KeyTempo — 曲の BPM・キー判定

音源ファイル(mp3 / wav / m4a / flac など)をドロップするだけで、曲の **BPM(テンポ)とキー(調)** を判定する Web ツール。解析はすべてブラウザ内(Web Audio + Web Worker)で行い、音源をアップロードしない。サーバー・API 不要なので Cloudflare Pages の無料枠だけで動く。

公開予定URL: https://keytempo.pages.dev

![画面](docs/screenshot.png)

## 概要
- **BPM 判定**: 0.1 単位。信頼度(高/中/低)、「÷2」「×2」で半分・倍の切り替え
- **クリック音で確認**: 推定した拍の位置にクリックを重ねて再生(1拍目は高い音)。ずれていないかを耳で確認できる
- **キー判定**: `E♭` / `E♭メジャー(変ホ長調)` / Camelot 表記 `5B`。2〜4番目の候補も表示
- **カラオケのキー変更表**(−6〜+6)と DJ 向けの「つなぎやすいキー」
- **チューニング推定**: A=440Hz からずれた曲は `A=442Hz` のように表示
- **タップテンポ**: 音源がない曲はボタン(またはスペースキー)を叩いて測る。中央値で外れタップを無視
- 結果のコピー、X でシェア(`♪ 曲名 BPM 128 / Key Aマイナー(8A) #KeyTempo`)
- 検索流入用の読みもの `/guide/`: 「曲のBPMの調べ方」「曲のキーの調べ方」「キャメロット表と24キー対応表」(ビルド時に静的 HTML を生成)

## 想定ユーザー
- 歌ってみた・弾き語り・耳コピする人(キーと BPM を知りたい、カラオケのキー変更)
- DJ(BPM と Camelot で選曲・ハーモニックミックス)
- ダンサー・振付師、DTMer(サンプルやリファレンス曲のテンポ確認)

## 集客方法
1. **検索流入**: 「BPM 測定」「BPM 調べる」「曲 キー 調べる」「キー 判定」「キャメロット 表」を、トップとガイドページで狙う。どれも常に検索される定番ワードで、「アップロード不要」「日本語・日本語の調名(変ホ長調)」で差別化
2. **シェアが宣伝になる**: 判定結果の X シェア文に `#KeyTempo` と URL
3. 歌ってみた・DJ・ダンスの Discord / X コミュニティ、note で「耳コピの前にキーと BPM を調べる」記事
4. 既存の ChordRoll / Setori のフッターから相互リンク(同じ音楽系ツール群として回遊させる)

## 売り方と価格案
- 無料: 全機能(一度に3曲まで)
- **Pro 買い切り ¥600**(BOOTH / Lemon Squeezy): 何曲でもまとめて解析、CSV 書き出し(Excel で開ける BOM 付き)、BPM の範囲指定(例 85〜180。DnB を 87 でなく 174 で出す等)
  - ライセンスキー `KT-XXXX-XXXX-XXXX` を発行: `node scripts/keygen.mjs 10`
  - v0.1 は端末内の形式チェックだけの簡易方式。売れ始めたら Lemon Squeezy の License API 等で照合する
- 広告: AdSense 審査が通ったらガイドページ下部にだけ表示
- 運用コスト: Cloudflare Pages 無料枠のみ(¥0/月)

## 技術構成
- Vite 7 + TypeScript(フレームワークなし。JS 約14KB + Worker 6KB)/ Vitest
- `src/audio.ts` デコード → `OfflineAudioContext` でモノラル 11025Hz に変換(最大15分)、クリック付き再生
- `src/worker.ts` 解析は Web Worker で(画面を固めない)
- `src/dsp/fft.ts` 依存なしの基数2 FFT
- `src/dsp/tempo.ts` スペクトルフラックスのオンセット包絡(全帯域+低域)→ 自己相関 → くし形スコア+事前分布で候補を選び、低域(キック)の周期で半分/倍を見直し、16拍分の周期で 0.01 BPM 単位に詰める。拍の位置(位相)も推定
- `src/dsp/key.ts` スペクトルのピークからチューニングを推定 → ピークだけを数えたクロマ → Temperley のキープロファイルと相関
- `src/keys.ts` キーの表記(英・日本語・Camelot)と移調、`src/format.ts` コピー/CSV/シェア文、`src/tap.ts` タップテンポ
- `src/data/guides.ts` + `vite.config.ts` 読みものページの静的生成。`public/sitemap.xml` とはテストで一致を確認

## ローカル実行
```bash
npm ci
npm run dev     # http://localhost:5173
npm test        # 42 テスト
npm run build   # dist/ に出力
```

## デプロイ・公開手順
- `deploy.json`(`type: pages`, name `keytempo`)があるので、main に push すると GitHub Actions が Cloudflare Pages に公開し、Search Console 登録とサイトマップ送信まで自動で行う(DEPLOY.md)
- 手動なら: `npm run build && npx wrangler pages deploy dist --project-name keytempo`
- `keytempo` が取られていて別 URL になった場合は、`index.html` / `vite.config.ts` / `src/main.ts` / `public/robots.txt` / `public/sitemap.xml` / `tests/site.test.ts` の `keytempo.pages.dev` を置き換える

## 動作確認(2026-12-12)
- `npm ci` → `npm test`(42件)→ `npm run build` 成功
  - 合成ドラムで 72〜160 BPM と小数テンポ(123.5)を ±0.3 以内、揺れ±10ms でも ±0.5 以内、拍の位置 ±15ms 以内
  - 合成コード進行で 24 キーすべて(ドラムつき)正解、A=442Hz のチューニング推定
- Playwright(Chromium)で E2E: wav 3曲の同時解析(128/Am・76/D・140/E♭ すべて正解)、÷2/元に戻す、クリック付き再生/停止、キー変更表、コピー、CSV の Pro ゲート→キーで解除→CSV ダウンロード、壊れたファイルのエラー表示、タップテンポ、無料版の3曲制限、スマホ幅(390px)で横はみ出しなし、ガイド4ページ、コンソールエラー0
- **未確認**: 実際の市販曲での精度(合成音源のみでテスト)、iPhone Safari での m4a/mp3 デコードと再生、数百曲の一括解析時のメモリ
- 既知の限界: 174 BPM 前後(ドラムンベース等)は 87 で出ることがある(×2 か Pro の範囲指定で対応)。キーは平行調(C と Am)を取り違えることがあるため候補を表示

## 公開までの TODO
- [ ] push 後に https://keytempo.pages.dev が開くか確認
- [ ] 手持ちの曲 20 曲くらいで BPM・キーを確認し、外れたものの傾向を見る(特にバラード・転調曲・ジャズ)
- [ ] iPhone / Android の実機で、ファイル選択・解析・クリック再生を確認
- [ ] BOOTH に Pro(¥600)を出品し、`index.html` の購入リンク(`#pro-buy`)を差し替え
- [ ] ChordRoll / Setori のフッターに KeyTempo へのリンクを追加
- [ ] v0.2 候補: 曲の区間ごとの BPM/キー(テンポ変化・転調の検出)、ドラッグで再生位置の指定、PWA 化(オフライン利用)
