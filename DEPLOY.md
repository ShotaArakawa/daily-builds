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
