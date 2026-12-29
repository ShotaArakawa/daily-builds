# 自動デプロイ

`main` に push すると `.github/workflows/deploy.yml` が動き、変更があったフォルダのうち `deploy.json` があるものを公開します。
Actions タブの「Deploy」→「Run workflow」から、フォルダ名を指定して手動で実行することもできます(空欄なら全部)。

## deploy.json の書き方

### Web(静的サイト → Cloudflare Pages)

```json
{ "type": "pages", "name": "chord-maker", "build": "npm run build", "output": "dist" }
```

- `name` は Cloudflare 上のプロジェクト名(英小文字・数字・ハイフン)。公開URLは `https://<name>.pages.dev`
- 初回は自動でプロジェクトを作ります

### Web(Next.js などサーバー処理あり → Cloudflare Workers)

```json
{ "type": "workers", "name": "trackpage", "build": "npx opennextjs-cloudflare build", "deploy": "npx opennextjs-cloudflare deploy" }
```

- フォルダ内に OpenNext の設定(`wrangler.jsonc` / `open-next.config.ts`)が必要
- 公開URLは `https://<name>.<サブドメイン>.workers.dev`
- 秘密の環境変数(Supabase のキーなど)は `npx wrangler secret put 名前` で Cloudflare に直接登録する

### VST(Windows 版を下書きリリースに置く)

```json
{ "type": "vst", "target": "DriftDelay", "product": "DriftDelay Free", "cmake_flags": "-DDRIFT_PRO=OFF -DDRIFT_BUILD_TESTS=OFF" }
```

- 無料版の VST3 を Windows でビルドし、zip にして **下書き(Draft)リリース** に置きます。DAW で確認してから、Releases 画面で「Publish」すると公開されます
- バージョンは `CMakeLists.txt` の `project(... VERSION x.y.z)` から取ります
- 有料版はこのリポジトリが公開のため配布しません(BOOTH などで別に販売)

## 最初に一度だけやること(Shota)

1. Cloudflare アカウントを作り、「Workers & Pages」を一度開いて workers.dev のサブドメインを決める
2. 「My Profile → API Tokens → Create Token」で **Edit Cloudflare Workers** テンプレートを選び、Account Resources を自分のアカウントにして作成(Pages の編集権限も含まれます)
3. ダッシュボード右側などに出ている **Account ID** を控える
4. GitHub の daily-builds →「Settings → Secrets and variables → Actions → New repository secret」で次の2つを登録
   - `CLOUDFLARE_API_TOKEN`(2 のトークン)
   - `CLOUDFLARE_ACCOUNT_ID`(3 の ID)
5. Actions タブ →「Deploy」→「Run workflow」(フォルダ名は空欄)で全部デプロイ

Secrets が未設定のあいだは、Web のデプロイは警告を出してスキップされます(VST のビルドは動きます)。

## 別リポジトリのツールもまとめてデプロイ

`external-repos.json` に書いたリポジトリ(daily-builds の外で作った静的ツール)も、同じ仕組みで Cloudflare Pages に公開します。

- 毎日 5:43(日本時間)に、各リポジトリの最新の main をビルドして再デプロイ
- `external-repos.json` を変更して push したときと、手動実行(フォルダ名にリポジトリ名を入れると1つだけ)でも動きます
- 追加するときは `{ "repo": "ShotaArakawa/<リポジトリ名>", "name": "<Pagesのプロジェクト名>", "build": "npm run build", "output": "dist" }` を1行足す
- Cloudflare 側で「Gitに接続」したプロジェクト(image-compress)とは名前を重ねないこと

## Google Search Console への自動登録

Web をデプロイすると、そのまま Search Console に登録してサイトマップまで送信します(Pages / Workers / 別リポジトリのツール全部)。

1. ビルド前に、所有権確認用のファイル(`google〜.html`)を `public/` に自動で置く(リポジトリにはコミットされません)
2. デプロイ後に、所有権の確認 → 自分の Google アカウントをオーナーに追加 → プロパティ追加 → `sitemap.xml` 送信
3. 結果は Actions の実行結果ページ(Summary)に「Search Console: 〜」として出ます。失敗してもデプロイ自体は止まりません

`sitemap.xml` が無いサイトは、登録だけしてサイトマップ送信はスキップします。Web を作るときは `public/robots.txt` と `public/sitemap.xml` を置いてください(Next.js は `app/robots.ts` / `app/sitemap.ts`)。

### 最初に一度だけやること(Shota・10〜15分)

**Google Cloud 側**

1. https://console.cloud.google.com/ を開き、上部のプロジェクト選択 →「新しいプロジェクト」。名前は `daily-builds-gsc` など何でもよい(請求先の設定は不要)
2. 左メニュー「API とサービス」→「ライブラリ」で次の2つを検索して、それぞれ「有効にする」
   - **Google Search Console API**
   - **Site Verification API**
3. 「IAM と管理」→「サービス アカウント」→「サービス アカウントを作成」。名前は `gsc-bot` など。ロールの付与は不要なので「完了」まで進める
4. 作ったサービスアカウントを開き「鍵」タブ →「鍵を追加」→「新しい鍵を作成」→「JSON」。JSON ファイルがダウンロードされる

**GitHub 側(daily-builds リポジトリ)**

5. 「Settings → Secrets and variables → Actions」の **Secrets** タブ →「New repository secret」
   - Name: `GOOGLE_SA_KEY` / Secret: 4 の JSON ファイルの中身を全部そのまま貼る
6. 同じ画面の **Variables** タブ →「New repository variable」
   - Name: `GSC_OWNER_EMAIL` / Value: Search Console を見る自分の Google アカウントのメールアドレス
7. 4 でダウンロードした JSON ファイルは PC から削除する(鍵は GitHub にだけ置く)
8. 動作確認: Actions →「Deploy」→「Run workflow」で、フォルダ名に1つ(例 `2026-12-06-chord-progression-midi`)を入れて実行 → Summary に「所有権の確認: OK」「サイトマップ送信: OK」が出れば完了

### 補足

- 自動登録したサイトが自分の Search Console の一覧に出てこないときは、Search Console で「プロパティを追加」→ URL プレフィックスにそのURLを入れる。オーナー登録済みなので、その場で自動確認されます
- 毎朝 5:43 の再デプロイでも同じ処理が走りますが、登録済みなら何も変わりません(サイトマップの再送信だけ)
- 鍵を作り直したときは `GOOGLE_SA_KEY` を上書きするだけでよい

## ポートフォリオへの自動掲載

- Web をデプロイすると、公開URLが `deployed.json` に記録されます(Actions が自動でコミット)
- ポートフォリオサイト(shotaarakawa.github.io)が毎朝 6:13 にこれと、公開済み(下書きでない)VST リリースを読み、一覧に自動で追加します
- 一覧に出す名前・説明・タグは、`deploy.json`(別リポジトリは `external-repos.json`)の `portfolio` に書きます

```json
"portfolio": { "slug": "chordroll", "title": "ChordRoll", "color": "amber", "icon": "ti ti-piano", "thumbLabel": "CHORDROLL", "description": "説明文", "tags": ["TypeScript", "Vite"] }
```

- `category`(一覧の絞り込み用)は web(Webサービス)/ tool(ブラウザツール)/ plugin / android / automation
- `color` は cyan / green / amber / violet / rose / blue。`icon` は Tabler Icons のクラス名(例: `ti ti-music`)

## アクセス解析(service-metrics)

公開中の Web サービスのアクセス数・利用者数と、VST のダウンロード数は、非公開リポジトリ [ShotaArakawa/service-metrics](https://github.com/ShotaArakawa/service-metrics) のダッシュボード(Cloudflare Access で Shota だけが見られる)で確認します。Cookie を使わず、IP アドレスも保存しない匿名の計測です。

- Variables に `METRICS_URL`(例: `https://svc-collect.arakawa-shota-769.workers.dev`)があるときだけ、Deploy がビルド後の `dist/**/*.html` の `</head>` の直前に `<script defer src="$METRICS_URL/m.js"></script>` を差し込みます(`type: pages` と、`external-repos.json` の別リポジトリ)。未設定なら何もしません
- Next.js(`type: workers`)はビルド時の `NEXT_PUBLIC_METRICS_URL`(Deploy が `METRICS_URL` から渡す)があればレイアウトでスクリプトを読み込みます(TrackPage の `src/app/layout.tsx` を参照)
- 計測対象のサイトは `deployed.json` から毎時自動で登録されます。載っていないサイトからのイベントは捨てられます
- **利用イベント**: アプリの「書き出した」「作成した」などの操作で次を呼ぶと、ダッシュボードの「利用者」「利用回数」に数えられます。名前は英小文字・数字・`_`(40文字まで)

```ts
// 計測スクリプトが無い環境(ローカル・未設定)では何もしない
(window as unknown as { svc?: (n: string) => void }).svc?.("midi_export");
```

| アプリ | 利用イベント |
|---|---|
| TrackPage | `page_publish`(ページ公開)/ `page_update`(更新)/ `url_copy`(公開URLのコピー) |
| ChordRoll | `midi_export`(MIDI 書き出し)/ `preview_play`(試聴) |
| Setori | `print`(印刷)/ `image_export`(画像保存)/ `chapters_copy`(チャプターのコピー) |
| KeyTempo | `analyze_done`(解析完了) |
| Kurabe | `compare_play`(2曲以上で初めて再生)/ `blind_done`(ブラインドテスト完了)/ `notes_export`(メモ書き出し) |
| Tunetto | `tuner_start`(チューナー開始)/ `all_tuned`(全弦そろった)/ `tone_play`(基準音) |
| TabKaku | `tab_export`(PNG・PDF・テキスト・MIDI の書き出し)/ `share_url`(共有URLのコピー)/ `preview_play`(試聴) |
| ノルマ電卓 | `share_url`(共有URL・まとめ文のコピー)/ `image_export`(結果画像の保存)/ `show_save`(公演の記録) |
| オトカズ | `lyrics_count`(自分の歌詞を初めて数えた)/ `share_url`(共有URLのコピー)/ `text_export`(音数つきテキストのコピー・書き出し) |

## VST の出品用素材セット

VST のフォルダには `store/` を置き、BOOTH・itch.io・KVR にコピペで出品できる素材をまとめます(書き方は CLAUDE.md)。

## 毎日の紹介動画

- 毎朝 6:17 に「Daily Video」ワークフローが、`deployed.json` の Web サービスから1つを順番に選んで紹介用の縦動画を作り、Releases にプレリリース `video-YYYY-MM-DD` として置きます(7:13 にメールで届く)
- 動画の文言は `promo/services.json` で整えられます。詳しくは [`promo/README.md`](promo/README.md)

