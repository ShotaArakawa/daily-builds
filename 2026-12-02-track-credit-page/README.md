# TrackPage — 楽曲の配信リンク&クレジットを1ページに

新曲の Spotify / Apple Music / YouTube / ニコニコ などのリンクと、Vocal・Music・Mix・Illust などの参加クレジットを1枚のページにまとめる Web サービス。登録不要で30秒で作成、X や YouTube 概要欄に貼って使う。

## 概要
- エディタ(左)+スマホ表示のライブプレビュー(右)。URLを貼るだけでサービス名を自動判別(15種)
- **URL共有モード**(DB不要): ページ内容を URL(`/p?d=...`)に埋め込む。Supabase 未設定でもそのまま動く
- **保存モード**(Supabase): 短いURL `/s/abc1234` を発行。ログイン不要、編集用URL(編集キー)で後から更新可能。閲覧数カウント
- OGP / Xカード対応(ジャケット画像をカードに表示)、Xシェアボタン
- 無料ページには「TrackPage で無料作成」バッジ → 作られたページ自体が宣伝になる
- 入力は全てサーバー/表示側で正規化(`javascript:` 等のURLを除去、文字数・件数上限)

## 想定ユーザー
- 歌ってみた投稿者、ボカロP、インディーバンド、同人音楽サークル
- 1曲に関わる人が多く(Vo/作曲/MIX/絵師/動画師)、クレジットをまとめて見せたい層。Linkfire 等の海外サービスはクレジット表記が弱い

## 集客方法
1. **作ったページそのものが広告**: 無料バッジ経由で、ページを見たリスナー/他クリエイターが流入
2. X で「#歌ってみた」「#ボカロ」「#新曲告知」投稿に添えて使ってもらう。最初は知り合いの歌い手・ボカロPに10人ほど無料で使ってもらいスクショを流す
3. 検索流入: 「歌ってみた クレジット 書き方」「配信リンク まとめ 無料」などの解説記事(note/Zenn)からLPへ
4. ボカコレ・M3・冬コミ等のイベント前に告知(新曲が一斉に出るタイミング)

## 売り方と価格案
- Free: 無制限で作成可、バッジ表示
- **Pro: ¥300/月 または ¥2,400/年**(Stripe Payment Links で開始、固定費0)
  - バッジ非表示、閲覧数/クリック数の確認、追加テーマ、独自ドメイン(後日)
- 補助: 公開ページ下部に控えめな広告枠(Free のみ)も検討
- 運用コスト: Cloudflare Workers 無料枠 + Supabase Free(500MB)で月0円想定。1ページ数KBなので数十万ページまで無料枠内

## 技術構成
- Next.js 16(App Router)+ TypeScript、Supabase(任意)、Vitest
- `src/lib/page-data.ts` … データ型・正規化・バリデーション・URLエンコード
- `src/lib/platforms.ts` … URL → 配信サービス判別
- `src/lib/store.ts` … Supabase アクセス(サーバー専用、service_role)
- `src/app/api/pages/route.ts` … 作成(POST)/更新(PUT)/取得(GET)
- `src/app/s/[slug]` 保存ページ、`src/app/p` URL共有ページ、`src/components/` エディタと表示
- `supabase/schema.sql` … テーブル・RLS・閲覧数RPC

## ローカル実行
```bash
npm install
cp .env.example .env.local   # Supabase を使う場合のみ値を入れる
npm run dev                  # http://localhost:3000
npm test                     # ユニットテスト
npm run build
```

## デプロイ・公開手順
### 1. Supabase(保存モードを使う場合)
1. supabase.com で新規プロジェクト(Free / Tokyo リージョン)
2. SQL Editor で `supabase/schema.sql` を実行
3. Settings → API から `URL` と `service_role` キーを控える(service_role は**サーバー側の環境変数のみ**に入れる)

### 2. Cloudflare Workers(推奨・無料枠)
```bash
npm i -D @opennextjs/cloudflare wrangler
npx @opennextjs/cloudflare migrate   # wrangler.jsonc 等を生成
npx wrangler secret put SUPABASE_SERVICE_ROLE_KEY
# wrangler.jsonc の vars に SUPABASE_URL / NEXT_PUBLIC_SITE_URL を設定
npm run deploy
```
※ `node:crypto` を使うので `compatibility_flags: ["nodejs_compat"]` を有効にする(migrate で自動設定される)。
※ 代替: Vercel ならリポジトリをインポートして環境変数を入れるだけ(ただし Hobby は商用不可なので課金開始時は Pro か Cloudflare へ)。

### 3. ドメイン・計測
- 独自ドメイン(例: `trackpage.jp` / `trk.page`)を Cloudflare で取得・設定し、`NEXT_PUBLIC_SITE_URL` を更新
- Cloudflare Web Analytics(無料)を有効化

## 動作確認(2026-12-02 クラウド環境)
- `npm test` … 20件すべて成功(サービス判別、正規化/XSS対策、URLエンコード往復)
- `next build` / `tsc --noEmit` … 成功
- `next start` + Playwright で、エディタ入力 → 公開 → 生成URLを開いてページ表示・タイトル(OGP)を確認(URL共有モード)
- **未確認**: Supabase 接続時の保存/更新/閲覧数(クラウド環境に Supabase プロジェクトが無いため)、Cloudflare へのデプロイ

## 公開までのTODO
- [ ] Supabase プロジェクト作成 → 保存モードの作成/編集/閲覧数を実機確認
- [ ] Cloudflare Workers へデプロイ、独自ドメイン設定
- [ ] サービス名・ドメイン最終決定(案: TrackPage / クレジットページ)
- [ ] 利用規約・プライバシーポリシーページ、悪用ページの通報フォーム
- [ ] ジャケット画像アップロード(Supabase Storage)— 今は画像URL入力のみ
- [ ] Stripe Payment Link 作成 → `NEXT_PUBLIC_PRO_PAYMENT_LINK` 設定、決済完了 Webhook で `is_pro` を立てる
- [ ] Pro向け: リンクのクリック数計測(`/go/[slug]/[i]` リダイレクト)
- [ ] 知り合いのクリエイター10人に使ってもらい、X告知用のスクショを用意
