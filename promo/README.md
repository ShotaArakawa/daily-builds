# 毎日の紹介動画(X / TikTok / YouTube ショート用)

公開済みの Web サービス(リポジトリ直下の `deployed.json`)から毎日1つを順番に選び、紹介用の縦動画(1080×1920 MP4・15〜30秒)と投稿文を作ります。

## 流れ
1. 毎朝 6:17(日本時間)に GitHub Actions「Daily Video」(`.github/workflows/daily-video.yml`)が動く
2. GitHub Releases にプレリリース `video-YYYY-MM-DD` を作り、動画 `promo-YYYY-MM-DD.mp4`・カバー画像・`post.md`・`post.json` を添付(本文にも投稿文)
3. 7:13 に Claude の予定タスクがリリースを読み、動画URLと投稿文を Gmail に送る

## 動画の中身
- **普通のサービス**: フック(2行)→ 特徴3つ(実際の公開ページをスマホ表示で撮影し、スマホ枠の中でゆっくりスクロール)→ URL。BGM は ChordRoll のシンセで合成
- **ChordRoll**: 「今日のコード進行」動画(コードが鳴るのに合わせてカードが光る)
- 順番: 日付 ÷ サービス数 の余り。サービスが増えると自動で候補に入る(Web のみ。VST は対象外)

## 文言を整える
`services.json` にサービスごとの `hook`(2行)・`points`(特徴3つ)・`hashtags` を書くと、その文言を使います。書いていないサービスは、`deployed.json` の portfolio と公開ページの title / description から自動で作ります。`"skip": true` で対象外にできます。

## 手動で動かす
- Actions →「Daily Video」→「Run workflow」
  - `date`: 日付(空欄なら今日)、`service`: キーを指定するとそのサービスで作り直す(例 `ext-it-quiz`)
  - `service` に `all` → 全サービスぶん作ってプレリリース `video-preview` に置くプレビュー(日付のリリースやメールには影響しない)
- 手元: `cd promo && npm ci && VIDEO_DATE=2026-12-07 SERVICE=ext-it-quiz npx vite-node make.ts`(ffmpeg・Chromium・日本語フォントと、公開サイトへの接続が必要)

## ファイル
- `make.ts` 入口 / `list.ts` 候補一覧
- `src/select.ts` サービスの読み込みと選び方 / `src/copy.ts` 投稿文
- `src/site-video.ts` サイト紹介動画 / `src/chordroll-video.ts` ChordRoll 動画(`2026-12-06-chord-progression-midi/src/video/` を使う)
