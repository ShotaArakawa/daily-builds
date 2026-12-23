# TabKaku — TAB譜メーカー(ギター・ベース・ウクレレ)

## 概要

ギター/ベースの TAB 譜(タブ譜)を、譜面をクリックして**数字キーでフレットを打つだけ**で作れる静的 Web ツール。

- 入力: 数字キー(1→2 で 12F)、← → で列移動(最後なら列・小節を自動で追加)、↑ ↓ で弦、Q〜T で長さ(全〜16分)、`.` 付点、H/P/スライド/チョーキング/ビブラート/ミュート、列の挿入・削除、Ctrl+Z / Ctrl+Y
- スマホ: 譜面をタップしてテンキー風のボタンで入力
- 表示: 弦の下に**リズム(符幹・旗・連桁・休符)**、奏法は H・P の弧/スライドの斜線/チョーキングの矢印/ビブラートの波で描画、拍が合わない小節は赤字で注意
- 楽器: ギター6弦(レギュラー・ドロップD・半音下げ・DADGAD・オープンG)、ベース4弦/5弦、ウクレレ(High-G/Low-G)。楽器を切り替えると同じ音程で弾ける弦へ自動で移す
- **試聴**: Web Audio の Karplus-Strong(弦をはじいた音)で再生、再生中の列をハイライト、ループ
- **書き出し**: PNG 画像(2倍解像度)、PDF・印刷、テキスト TAB(掲示板・X に貼れる)、**共有URL**(`#t=` に譜面が入るだけでサーバーに送らない)、Pro は MIDI
- 自動保存(端末の localStorage)、初回はオリジナルのサンプル譜面
- 検索流入用の読みものページ: `/kakikata/`(読み方と書き方)、`/kigou/`(記号一覧)、`/bass/`(ベースの TAB 譜)

![screenshot](docs/screenshot.png)

## 想定ユーザー

- ギター講師・ベース講師(生徒に練習フレーズを渡す)
- 弾いてみた・フレーズ投稿者(X や YouTube 概要欄に TAB 画像を貼る)
- バンドのメンバー間でリフやベースラインを共有したい人、軽音部

## 集客方法

- 検索流入: 「TAB譜 作成 無料」「タブ譜 作り方」「TAB譜 記号」「ベース TAB譜 作成」を本体+読みもの3ページで受ける
- **書き出した PNG・テキストの小さなクレジット**(無料版)→ X や LINE で TAB 画像が回るたびに知られる
- 共有URL を受け取った人がそのまま開いて試聴・編集 → 自分でも使い始める
- 姉妹サービスからの相互リンク: 押さえ方図鑑 OsaeChord / StageSheet(Android)、Tunetto(チューナー)、KeyTempo、ChordRoll

## 売り方と価格案

- 無料: 16小節(1ページ分)まで、全機能(試聴・PNG・PDF・テキスト・共有URL)、書き出しに「TabKaku で作成」クレジット
- **Pro ¥600 買い切り**(BOOTH でライセンスキー販売): 小節数の上限なし(複数ページ)、クレジット非表示、MIDI 書き出し
- ライセンスキーは `node scripts/keygen.mjs 10` で発行(`TK-XXXX-XXXX-XXXX`、端末内で形式チェックだけの簡易方式。売れ始めたら Lemon Squeezy 等の照合に差し替える)
- 将来: 読みものページ下部に広告(編集画面には置かない)

## 利用イベント(service-metrics)

| イベント | 意味 |
|---|---|
| `tab_export` | PNG・PDF/印刷・テキスト TAB コピー・MIDI の書き出し |
| `share_url` | 共有URL のコピー |
| `preview_play` | 試聴の開始 |

## 技術構成

- Vite + TypeScript(フレームワークなし)、マルチページ(`index.html` / `kakikata/` / `kigou/` / `bass/`)
- `src/core/model.ts` 譜面データと編集操作(列の追加・小節送り・2桁入力・奏法・付点・楽器変更時の弦の移し替え)
- `src/core/render.ts` SVG 描画(画面・PNG・PDF 共通。行への詰め込み、リズム、クリック位置の判定)
- `src/core/ascii.ts` テキスト TAB、`src/core/share.ts` 保存・共有URL(base64url、読み込み時に型・範囲を検証)
- `src/core/timing.ts` 再生タイミングと MIDI(SMF フォーマット0)
- `src/core/license.ts` ライセンスキー確認、`src/main.ts` 画面・キー操作・試聴・書き出し

## 動作確認

- `npm ci` / `npm run build` 成功
- `npm test`(vitest)25件成功: 弦名、フレットの範囲、2桁入力、奏法の付け外し、小節の自動追加と長さ、無料版の小節上限、列の挿入/削除、付点、ギター→ベースの弦の移し替え、テキスト TAB の整列、共有URL の往復と不正値の除去、再生タイミング、MIDI のヘッダ・テンポ・ノート数、SVG のエスケープ・クレジット有無・行の詰め方・クリック判定、ライセンスキー、robots/sitemap
- Playwright E2E(23項目): 新規作成→キー入力(5h・7・12b・x)→元に戻す/やり直し→小節の自動追加→試聴→PNG 保存(PNG 形式を確認)→共有URL を別タブで開いて同じ譜面→MIDI は Pro 案内→キーで有効化→MIDI 保存・クレジット非表示→ベースに切り替え→利用イベント3種が発火→読みもの3ページ・robots・sitemap 200→スマホ幅でテンキー入力、コンソールエラーなし
- 未確認: 実機の音(スピーカー・iPhone)、印刷の見た目。ヘッドレス Chromium では日本語の曲名だと PNG のファイル名が `download` になった(英数字は OK。通常の Chrome では日本語名が使える想定だが実機で確認する)

## デプロイ・公開手順

1. `deploy.json`(`type: pages`, `name: tabkaku`)があるので、main に push すると GitHub Actions が Cloudflare Pages に公開
2. 公開URL予定: `https://tabkaku.pages.dev`(名前が使われていて別の URL になったら、`index.html` と読みもの3ページの canonical・og、`public/robots.txt`・`public/sitemap.xml`、`src/main.ts` の `CREDIT`、`tests/core.test.ts` の URL を差し替える)
3. Search Console 登録・サイトマップ送信はデプロイ時に自動

ローカル: `npm ci && npm run dev`

## 公開までの TODO

- [ ] 公開URL の確認(`deployed.json` が `tabkaku.pages.dev` 以外なら上の 2 のとおり直す)
- [ ] PC の Chrome / iPhone Safari で入力・試聴・PNG(日本語ファイル名)・印刷を確認
- [ ] 試聴の音色(`pluck()` の減衰)をギター/ベースで耳で調整
- [ ] BOOTH に「TabKaku Pro ライセンスキー」(¥600)を出品し、`index.html` の `pro-buy` のリンクを差し替え
- [ ] 自作フレーズの TAB 画像+URL を X に投稿(「#TAB譜」「#ギター練習」)
- [ ] 押さえ方図鑑 / StageSheet / Tunetto から TabKaku へのリンクを追加
- [ ] 余裕があれば: テキスト TAB の読み込み(貼り付け→譜面化)、コード名の表示行、繰り返し記号
