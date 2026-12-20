# MixIrai — 歌ってみた MIX 依頼 見積もり&依頼書メーカー

## 概要

歌ってみたの MIX を依頼するときの「いくらくらい?」「何を書けばいい?」を1画面で解決する静的 Web ツール。

- 曲の長さ・メインボーカル本数・ハモり本数・ピッチ補正(なし/軽め/しっかり)・タイミング補正・オケ(2mix/パラ)・ショート版・納期を選ぶと、**相場の目安**を3段階(駆け出し/中堅/人気・プロ)の明細つきで表示
- MIX 師に送る**依頼書テキスト**(曲・BPM/キー・内容・書き出し形式・納期・要望・素材チェックリスト・予算の目安)を自動作成 → コピー / **共有URL** / **PDF・印刷**
- **MIX 師モード**: 名前・連絡先・ひとこと入りの「依頼フォームURL」を作ってプロフィールに貼れる。Pro なら**自分の料金表**で見積もりが出て、**ロゴ**表示・クレジット非表示
- 検索流入用の読みものページ: `/souba/`(相場)、`/kakikata/`(依頼書の書き方・例文)、`/sozai/`(素材の渡し方)
- 入力内容はサーバーに送らない(共有URLは `#` 以降に入るだけ。下書きは端末の localStorage)

![screenshot](docs/screenshot.png)

## 想定ユーザー

- 初めて MIX を依頼する歌い手(歌ってみた・Vsinger・弾き語り)
- 個人で MIX を受けている MIX 師(依頼内容をそろえて受けたい、料金表を見せたい)

## 集客方法

- 検索流入: 「MIX 依頼 相場」「歌ってみた MIX 依頼 書き方」「MIX 依頼 素材 渡し方」を読みもの3ページ+ツール本体で受ける
- **MIX 師がプロフィール・固定ポストにフォームURLを貼る** → 依頼者が毎回 MixIrai を開く(フォーム自体が宣伝になる。無料版はクレジット表示)
- 依頼書の共有URLが DM で回る(受け取った MIX 師が知る)
- 姉妹サービスからの相互リンク: Kurabe(届いた MIX の聴き比べ)、KeyTempo(BPM/キーを調べる)、Tunetto

## 売り方と価格案

- 無料: 相場の見積もり・依頼書・共有URL・PDF・MIX 師フォーム(名前・連絡先・ひとこと、見積もりは相場表示)
- **Pro ¥800 買い切り**(MIX 師向け、BOOTH でライセンスキー販売): 自分の料金表で見積もりが出るフォーム、ロゴ表示、依頼書・PDF のクレジット非表示
- ライセンスキーは `node scripts/keygen.mjs 10` で発行(`MR-XXXX-XXXX-XXXX`、端末内で形式チェックだけの簡易方式。フォームURLの Pro 表示も自己申告なので、売れ始めたら Lemon Squeezy 等の照合に差し替える)
- 将来: 読みものページ下部に広告(ツール本体の周りには置かない)

## 利用イベント(service-metrics)

| イベント | 意味 |
|---|---|
| `request_export` | 依頼書テキストのコピー / PDF・印刷 |
| `share_url` | 依頼書の共有URLをコピー |
| `form_create` | MIX 師が依頼フォームURLをコピー |

## 技術構成

- Vite + TypeScript(フレームワークなし)、マルチページ(`index.html` / `souba/` / `kakikata/` / `sozai/`)
- `src/core/estimate.ts` 見積もり計算(相場3段階の料金表、ハモりの補正はメインの半分、5分超は1分ごと+10%、急ぎ+30%・特急+50%、500円単位で切り上げ)
- `src/core/request.ts` 依頼書テキスト、`src/core/share.ts` 共有URL(base64url、読み込み時に型・長さ・https のみ検証)
- `src/pro.ts` ライセンス確認

## 動作確認

- `npm ci` / `npm run build` 成功
- `npm test`(vitest)22件成功: 見積もり計算(本数・補正・尺・納期・丸め)、尺の入力(3:45・4分30秒・全角)、依頼書の項目、共有URLの往復と不正値の除去、無料版フォームに料金表が入らないこと、ライセンスキー、robots/sitemap
- Playwright E2E: 入力→見積もり→依頼書→共有URLを別タブで開いて同じ内容、MIX 師モードで Pro 有効化→料金表入りフォームURL→スマホ幅で開いてその料金で見積もり、読みもの3ページ 200、利用イベント3種が発火、コンソールエラーなし

## デプロイ・公開手順

1. `deploy.json`(`type: pages`, `name: mixirai`)があるので、main に push すると GitHub Actions が Cloudflare Pages に公開
2. 公開URL予定: `https://mixirai.pages.dev`(Cloudflare 側で名前が使われていると `mixirai-xxx.pages.dev` になる。その場合は `index.html` / 読みもの3ページの canonical・og:url、`public/robots.txt`・`public/sitemap.xml`、`tests/core.test.ts` の URL を差し替える)
3. Search Console 登録・サイトマップ送信はデプロイ時に自動

ローカル: `npm ci && npm run dev`

## 公開までの TODO

- [ ] 公開URLの確認(`deployed.json` が `mixirai.pages.dev` 以外なら上の 2 のとおり直す)
- [ ] 相場の数字(`src/core/estimate.ts` の `MARKET`)を、ココナラ・SKIMA・X の MIX 師の料金表を何件か見て調整
- [ ] BOOTH に「MixIrai Pro ライセンスキー」(¥800)を出品し、`index.html` の `pro-buy` のリンクを差し替え
- [ ] 知り合いの MIX 師に Pro キーを配ってフォームURLを貼ってもらう(最初の導線づくり)
- [ ] X で「MIX 依頼の相場まとめ」画像+ツールURLを投稿
- [ ] 余裕があれば: 依頼書の画像書き出し(DM に画像で貼りたい人向け)、英語版
