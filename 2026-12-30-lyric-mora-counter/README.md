# オトカズ Otokazu — 歌詞の音数カウント&韻チェッカー

歌詞を貼るだけで、**行ごとの音数(モーラ)**を数えるブラウザツール。漢字の読みは辞書(kuromoji.js + IPADIC)で自動判定し、**メロの音数との差**、**母音の色分け**で韻を見える化、行末の韻がそろう**言葉の候補**も出す。完全クライアント側(サーバー・DB なし、歌詞は送信しない)。

![画面](docs/screenshot.png)

## 概要

- **音数カウント**: モーラ(「きゃ」=1、「ー」「ん」「っ」も1)と、音節(ん・っ・ー を前とまとめる)を切り替え。`[Aメロ]` `【サビ】` `# メモ` の行は見出しとして数えない
- **漢字の読み**: 歌詞に漢字があると辞書(約18MB・初回のみ、以後はブラウザのキャッシュ)を読み込んで自動で読む。読みはルビで表示し、言葉をタップすると直せる(歌詞に `駅{えき}` の形で入る)。`|見つめ合う{みつめあう}`・`漢字《よみ》` の書き方にも対応。辞書が読めないときは漢字を「?」にして手入力をうながす
- **英語・数字**: 英語は母音のまとまりからのおおよその音節数(「約」表示)。数字は読みの手入力(`2026{にせんにじゅうろく}年` → 年 は「ねん」と読む)
- **メロの音数と比べる**: 1行に1つ数字(`7`・`5+7`・`8音`)か、元の歌詞・仮歌詞をそのまま貼る → 行ごとに `✓` / `+1` / `-2`、「メロと一致 6/8」
- **韻**: モーラを母音ごとに色分け(a/i/u/e/o/ん/っ)、行末の母音2つが同じ行に A・B… の記号。行をタップすると、その行末にそろう言葉(内蔵の約290語、3つそろうものから順に)を表示・タップでコピー
- **共有URL**(`#s=` に圧縮して入れるだけ・サーバーに送らない)、**音数つきテキストのコピー**、下書きの自動保存、保存(無料3曲)
- 読みもの(検索流入用): `/mora/`(音数の数え方: 拗音・長音・撥音・促音、モーラと音節)、`/rhyme/`(母音で韻を見つける方法)

## 想定ユーザー

- ボカロP・作詞家志望・シンガーソングライター(メロ先の作詞で音数をはめたい)
- 替え歌・歌ってみたの歌詞づくり、ラッパー(母音で韻を探す)
- 作詞の授業・ワークショップの先生(共有URLで添削)

## 集客方法

- 検索: 「作詞 文字数 数え方」「歌詞 音数 カウント」「モーラ 数え方」「韻 チェック」「韻 母音」を本体+読みもの2ページで受ける(title・description・canonical・構造化データ・sitemap)
- 共有URLとコピーしたテキスト(末尾に `otokazu.pages.dev`)が作詞仲間・MIX 依頼・共作相手に渡る
- ChordRoll(コード進行)・TabKaku(TAB譜)・MixIrai(MIX依頼)から相互リンク、X の「#作詞」「#ボカロP」「#作詞家志望」で「メロに音数をはめるのが一瞬」の画面録画を投稿

## 売り方と価格案

- 無料: 音数カウント・漢字の自動読み・メロとの比較・母音の色分け・韻の候補・共有URL・テキストコピー、保存3曲まで
- **Pro 買い切り ¥500**(BOOTH でライセンスキー販売): 保存無制限+ファイル書き出し(音数つき .txt と、よみ・音数・差・行末の母音の .csv)
- キュー案では「漢字の読み自動変換」を Pro にしていたが、**検索から来た人が最初の1回で価値を感じられることを優先して無料にした**(ユーザー獲得 > 課金)。Pro は保存・書き出しで回す
- キー発行: `node scripts/keygen.mjs 10`(`OK-XXXX-XXXX-XXXX`。端末内で形式だけ確認する簡易方式。売れ始めたら Lemon Squeezy 等の License API に差し替え)

## 利用イベント(アクセス解析)

| イベント | 意味 |
|---|---|
| `lyrics_count` | 自分の歌詞(サンプル以外・2行10音以上)を初めて数えた |
| `share_url` | 共有URLのコピー |
| `text_export` | 音数つきテキストのコピー/ファイル書き出し |

## 技術構成

- Vite + TypeScript(フレームワークなし)、Cloudflare Pages(`deploy.json`: pages / otokazu)
- `src/core/kana.ts`: かな → モーラ・母音、英語の音節数の目安
- `src/core/analyze.ts`: 行の分割(手入力の読み `{}` `《》` `|`)、辞書での読み、音数・差・韻のグループ、読みの差し込み
- `src/core/tokenizer.ts` / `src/dict.ts`: kuromoji の辞書ローダーだけ差し替え(ブラウザは fetch + `DecompressionStream`、テストは fs)。`path.join` は `src/shims/path.ts` に置き換え
- `scripts/copy-dict.mjs`: ビルド時に `node_modules/kuromoji/dict/*.dat.gz` を `public/dict/*.dat.bin` にコピー(拡張子 .gz のままだと配信側に `Content-Encoding: gzip` を付けられて二重展開になることがあるため)。`public/_headers` で1年キャッシュ。`public/dict` はコミットしない
- `src/core/words.ts`: 韻の候補の単語リスト(手で選んだ約290語)
- `src/core/share.ts`: 共有URL(deflate-raw + base64url)、`saves.ts`(localStorage)、`export.ts`(txt / BOM 付き CSV)、`license.ts`

## 開発・確認

```bash
npm ci
npm run dev          # 辞書をコピーしてから起動
npm test             # vitest(実際の辞書で読みも確認)
npm run build        # dist/ に出力(辞書込みで約18MB)
npx vite preview --port 4173 & node scripts/e2e.mjs   # Playwright での通し確認(docs/ にスクリーンショット)
```

## デプロイ・公開手順

1. main に push すると GitHub Actions が `deploy.json` を見て Cloudflare Pages(プロジェクト名 `otokazu`)に公開 → `https://otokazu-dzs.pages.dev`(`otokazu.pages.dev` は使用済みだったため Cloudflare が `-dzs` を付けた。URL 差し替え済み)
2. Search Console への登録とサイトマップ送信も Deploy が自動で行う
3. 公開URLが違う名前になった場合は、`index.html`・`mora/` `rhyme/` の canonical / og:url、`public/robots.txt`・`public/sitemap.xml`、`src/core/export.ts` の URL を差し替える

## 公開までのTODO

- [ ] 公開URLで、辞書の読み込み(`/dict/*.bin` が 200 で返り、2回目はキャッシュから)と漢字の読みを確認
- [ ] iPhone Safari / Android Chrome で辞書の読み込み時間・メモリ使用量を確認。重ければ「漢字を読む」ボタンで読み込む形に変える
- [ ] 自分の歌詞で、読み間違いが多い語(人名・当て字・「今日(きょう/こんにち)」など)を確認し、読みものに「直し方」を追記
- [ ] BOOTH に Pro ライセンスキー(¥500)を出品し、`index.html` の購入リンク(`#buy-link`)を差し替え
- [ ] ChordRoll・TabKaku・MixIrai からリンクを追加、X に画面録画を投稿
- [ ] 韻の候補の単語リストを増やす(ジャンル別: ラブソング・応援ソング・ラップ)
