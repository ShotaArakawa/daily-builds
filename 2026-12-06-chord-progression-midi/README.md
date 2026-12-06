# ChordRoll — コード進行メーカー&MIDI書き出し

キー・ジャンル・雰囲気を選ぶとコード進行を提案し、ブラウザで試聴して MIDI でダウンロードできる Web ツール。完全クライアント側(サーバー・API 不要)なので Cloudflare Pages の無料枠だけで動く。

公開予定URL: https://chordroll.pages.dev

## 概要
- 生成: キー12種 × ジャンル(無料5 / Pro 5)× 雰囲気(明るい/切ない/クール)× スパイス(0-3)
  - ジャンルごとの定番テンプレート+置き換えルール(7th付加、セカンダリードミナント III7/VI7、サブドミナントマイナー IVm、ループ末尾の V7sus4→V7)
- 表示: コード名(例 FM7)と度数(IVM7)を併記。🎲 で1コードだけ同じ機能(T/SD/D)の別コードに差し替え
- 試聴: Web Audio のシンセ(パッド+ベース)。前のコードから最短移動の転回形を自動で選ぶボイスリーディング
- MIDI: SMF Format 1(テンポ/コード/ベースの3トラック)、白玉・4分刻み・アルペジオ(Pro)、2周ぶん
- 共有: URL の `#` に進行を埋め込み(サーバー不要)/X 投稿ボタン/シェア画像 PNG(1200×630)を canvas で生成
- 検索流入用ページ: 「王道進行」「小室進行」「丸サ進行」など8種の解説ページ(全12キーのコード表つき)と sitemap.xml をビルド時に静的生成(`/progressions/…`)
- Pro: 追加ジャンル(シティポップ/ジャズ/R&B/EDM/アニソン)、8小節、アルペジオ書き出し、進行の保存、広告非表示

## 想定ユーザー
- DTM 初心者・ボカロP志望・弾き語りで作曲を始めた人
- 「コードが思いつかない」「定番進行を自分のキーで試したい」「DAWに打ち込むのが面倒」な人

## 集客方法
1. **検索流入**: `/progressions/<進行名>/` の解説ページで「王道進行」「丸サ進行 キーG」「コード進行 作り方」「コード進行 MIDI 無料」を狙う。解説ページの CTA からツールへ
2. **X(旧Twitter)**: シェア画像+リンクを #コード進行 #DTM #ボカロP で投稿してもらう。共有リンクを開くとその進行がそのまま鳴る
3. **自分の発信**: 「今日のコード進行」を毎日1枚 X / TikTok に投稿(画像ボタンで量産できる)
4. DTM系 Discord・ボカロP コミュニティ、Qiita/Zenn/note で「依存なしで MIDI を書き出す」技術記事

## 売り方と価格案
- 無料: 5ジャンル・4小節・白玉/4分刻みの MIDI・共有。広告枠(AdSense 審査後)
- **Pro 買い切り ¥980**(BOOTH / Gumroad / Lemon Squeezy)。購入者にライセンスキー `CR-XXXX-XXXX-XXXX` を渡す
  - キー発行: `node scripts/keygen.mjs 10`
  - v0.1 は端末内の形式チェックだけの簡易方式(静的サイトのため)。売れ始めたら Lemon Squeezy の License API 等での照合に変える
- 運用コスト: Cloudflare Pages 無料枠のみ(¥0/月)

## 技術構成
- Vite 7 + TypeScript(フレームワークなし、JS 約25KB)/ Vitest
- `src/theory.ts` 度数表記パーサ・コード名・ボイシング
- `src/generator.ts` ジャンル定義・生成・差し替え
- `src/midi.ts` 依存なしの SMF 書き出し
- `src/audio.ts` Web Audio 試聴
- `src/state.ts` URL 共有、`src/shareImage.ts` シェア画像、`src/pro.ts` ライセンス
- `src/data/famous.ts` 定番進行(アプリ内一覧と解説ページで共用)
- `vite.config.ts` 解説ページ・sitemap.xml の静的生成プラグイン

## ローカル実行
```bash
npm ci
npm run dev     # http://localhost:5173
npm test        # 29 テスト
npm run build   # dist/ に出力
```

## デプロイ・公開手順
- `deploy.json`(`type: pages`, name `chordroll`)があるので、main に push すると GitHub Actions が Cloudflare Pages に公開する(Secrets `CLOUDFLARE_API_TOKEN` / `CLOUDFLARE_ACCOUNT_ID` が必要。手順はリポジトリ直下の DEPLOY.md)
- 手動なら: `npm run build && npx wrangler pages deploy dist --project-name chordroll`
- `chordroll` が取られていた場合は deploy.json の name と、`index.html` / `vite.config.ts` / `src/main.ts` / `public/robots.txt` の URL を合わせて変える

## 動作確認(2026-12-06)
- `npm ci` → `npm run build` 成功、Vitest 29件成功
- Playwright(Chromium)で E2E: 生成・キー変更・🎲差し替え・再生ハイライト・MIDI ダウンロード(MThd 確認)・Pro ゲート→キーで解除・8小節・定番進行の読み込み・シェア画像・共有URLの再現・解説ページ(12キー表/CTA)・スマホ幅で横はみ出しなし、コンソールエラー0
- 音の聴感チェックと、実際の DAW への MIDI 読み込みは未確認(クラウド環境のため)

## 毎日のショート動画(X / TikTok / YouTube ショート用)
- `.github/workflows/daily-video.yml` が毎朝 6:17(日本時間)に「今日のコード進行」縦動画(1080×1920 MP4・約15〜30秒)を作り、GitHub Releases にプレリリース `video-YYYY-MM-DD` として置く
- 添付: 動画 `chordroll-YYYY-MM-DD.mp4`、カバー画像、投稿文 `post.md` / `post.json`(X・TikTok・YouTube のタイトルと説明)。リリース本文にも投稿文が入る
- 内容は日付から決まる(3日に1回は定番進行の紹介、それ以外はジャンル×雰囲気を順番に生成)。投稿文の URL を開くとその進行がそのまま鳴る
- 仕組み: `src/video/plan.ts`(内容と投稿文)、`src/video/synth.ts`(音声をWAVで合成)、`src/video/frame.ts`(画面のHTML)、`scripts/make-video.ts`(Playwrightでコマ画像→ffmpegでMP4)
- 手元で作る: `VIDEO_DATE=2026-12-07 OUT_DIR=video-out npx vite-node scripts/make-video.ts`(ffmpeg と Chromium が必要)
- 手動で作り直す: Actions →「Daily Video」→「Run workflow」に日付を入れる
- メール: Claude の予定タスクが毎朝 7 時台にリリースを読み、URL と投稿文を Gmail に送る

## 公開までのTODO
- [ ] Cloudflare の Secrets 登録 → Deploy 実行、`https://chordroll.pages.dev` を確認
- [ ] 実際に耳で試聴し、シンセ音量・ジャンルのテンプレートを調整
- [ ] MIDI を Cubase / Studio One / GarageBand 等に読み込んで確認
- [ ] BOOTH(または Gumroad)で Pro 商品を作り、`src/main.ts` の `BUY_URL` を差し替え
- [ ] Google Search Console に sitemap.xml を登録
- [ ] AdSense 申請 → 審査後に `#ad` 枠へ広告コード
- [ ] 解説ページを増やす(クリシェ・ツーファイブ応用・Just The Two of Us・ボカロ定番 など)
