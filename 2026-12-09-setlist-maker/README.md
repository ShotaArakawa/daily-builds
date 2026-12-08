# Setori — セトリメーカー

ライブのセトリ(セットリスト)をブラウザで作り、持ち時間を自動計算して、**ステージ足元用の印刷・SNS 用のセトリ画像・配信アーカイブ用の YouTube チャプター**まで1か所で作れる Web ツール。完全クライアント側(サーバー・API 不要)なので Cloudflare Pages の無料枠だけで動く。

公開予定URL: https://setori.pages.dev

![画面](docs/screenshot.png)

## 概要
- 編集: 曲・MC・転換・アンコールの区切りを追加。↑↓ ボタン/つまみ(⠿)のドラッグで並べ替え、複製、削除
  - 長さは `4:30` / `4.5`(分)/ `270s` / 全角 `４：３０` のどれでも入力できる
  - 曲番号を自動で振る(M1, M2…、アンコール後は EN1, EN2…)
- 計算: 合計時間、曲/MC・転換の内訳、**持ち時間との差(残り/オーバー)**、開演時刻からの各曲の開始時刻と終演時刻
- 警告: 持ち時間オーバー・同じ曲の重複・長さ未入力
- 書き出し(右側のタブ)
  - **画像**: 1080×1350 の縦長 PNG(X / Instagram 向け)。テーマ5種(無料2・Pro3)。スマホでは共有シートから画像つきで投稿
  - **足元用**: A4 縦。曲数に合わせて文字を自動で最大化し、メモ(キー・カポ等)は曲名の下に小さく。MC・転換/開始時刻の表示切り替え。[印刷サンプル](docs/print-sample.png)
  - **テキスト**: 「M1. 曲名」形式。SNS・概要欄に貼る用
  - **YouTube**: 配信アーカイブ用のチャプター(0:00 始まりを自動で補う。1曲目の開始位置を指定できる)
- 共有: URL の `#` にセトリを埋め込み、メンバーに送るだけで同じセトリが開く(サーバー不要)
- 保存: ブラウザ内(localStorage)に保存。編集中は自動で下書き保存。保存済みの曲は**持ち曲リスト**として曲名の入力補完に出て、長さとメモが自動で入る
- 検索流入用の読みもの: `/guide/` に「セトリの決め方」「足元セトリの作り方」「ライブ配信にチャプターをつける」(ビルド時に静的 HTML を生成)

## 想定ユーザー
- ライブハウスに出るアマチュア・インディーバンド、弾き語り、地下アイドル運営、学生の軽音部
- 毎回 Excel やメモ帳でセトリを作り、マジックで足元セトリを書いている人
- ライブ配信のアーカイブに曲ごとのチャプターをつけたい配信者

## 集客方法
1. **検索流入**: 「セトリ 作成」「セトリ メーカー」「足元 セトリ」「セットリスト テンプレート」「YouTube チャプター ライブ」をトップとガイドページで狙う
2. **画像が宣伝になる**: 終演後の「本日のセトリ」画像に小さく `setori.pages.dev` のクレジット(無料版)。X / Instagram で対バン相手・お客さんの目に入る
3. **メンバー間の共有URL**: 1人が使うとバンド全員が開く
4. 軽音部・ライブハウスの X アカウント、バンドマン向け Discord、note で「30分枠のセトリの組み方」記事

## 売り方と価格案
- 無料: 全機能(保存3件まで・画像テーマ2種・画像に小さなクレジット)
- **Pro 買い切り ¥500**(BOOTH / Gumroad / Lemon Squeezy): 保存無制限、画像テーマ追加(ネオン・さくら・モノクロ)、クレジット非表示
  - 購入者にライセンスキー `ST-XXXX-XXXX-XXXX` を渡す。発行: `node scripts/keygen.mjs 10`
  - v0.1 は端末内の形式チェックだけの簡易方式(静的サイトのため)。売れ始めたら Lemon Squeezy の License API 等での照合に変える
- 広告: AdSense 審査が通ったらガイドページの下部にだけ表示(ツール画面には出さない)
- 運用コスト: Cloudflare Pages 無料枠のみ(¥0/月)

## 技術構成
- Vite 7 + TypeScript(フレームワークなし、JS 約21KB / gzip 9KB)/ Vitest
- `src/setlist.ts` データ構造・時間計算・テキスト/チャプター生成・警告(DOM 非依存)
- `src/state.ts` URL 共有(UTF-8 → base64url、壊れた入力は null)
- `src/library.ts` 保存・持ち曲リスト・下書き
- `src/print.ts` 足元セトリ(印刷は mm、プレビューは cqh 単位で同じレイアウト)
- `src/image.ts` canvas でセトリ画像、`src/pro.ts` ライセンス
- `src/data/guides.ts` + `vite.config.ts` 読みものページの静的生成。`public/sitemap.xml` とはテストで一致を確認

## ローカル実行
```bash
npm ci
npm run dev     # http://localhost:5173
npm test        # 31 テスト
npm run build   # dist/ に出力
```

## デプロイ・公開手順
- `deploy.json`(`type: pages`, name `setori`)があるので、main に push すると GitHub Actions が Cloudflare Pages に公開し、Search Console 登録とサイトマップ送信まで自動で行う(DEPLOY.md)
- 手動なら: `npm run build && npx wrangler pages deploy dist --project-name setori`
- `setori` が取られていて別の URL になった場合は、`index.html` / `vite.config.ts` / `src/main.ts` / `src/image.ts` / `public/robots.txt` / `public/sitemap.xml` / `tests/setlist.test.ts` の `setori.pages.dev` を置き換える

## 動作確認(2026-12-09)
- `npm ci` → `npm test`(31件)→ `npm run build` 成功
- Playwright(Chromium)で E2E: サンプル表示・曲追加と長さ入力・不正値の警告表示・並べ替え・削除・持ち時間オーバー警告・テキスト/チャプター生成とコピー・足元セトリ(印刷メディアでの表示)・PNG ダウンロード・Pro テーマのゲート→キーで解除・保存と保存済み一覧・持ち曲の自動入力・共有URLの再現・リロードで下書き復元・ガイドページ・無料版の保存上限・スマホ幅(390px)で横はみ出しなし、コンソールエラー0
- 未確認: 実機プリンターでの印刷、iPhone/Android の共有シート(`navigator.share` の画像共有)、ドラッグ並べ替えのタッチ操作(スマホは ↑↓ ボタンで操作する想定)

## 公開までの TODO
- [ ] push 後に https://setori.pages.dev が開くか確認(Cloudflare Secrets 設定済みなら自動)
- [ ] 自分のバンド/知人のセトリで実際に印刷して、足元から読めるか確認
- [ ] スマホ実機で「X に投稿」の共有シートを確認
- [ ] BOOTH に Pro(¥500)を出品し、`index.html` の購入リンク(`#pro-buy`)を差し替え
- [ ] X で「#セトリ」「#足元セトリ」の投稿にツールを紹介、軽音部・ライブハウス向けに note 記事
- [ ] v0.2 候補: 曲ごとの BPM からクリック音(カウント)、PDF 直接書き出し、バンドメンバーとのリアルタイム共同編集(Supabase)
