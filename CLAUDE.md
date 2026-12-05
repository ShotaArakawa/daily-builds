# daily-builds 自動実行ルール

- 1回の実行で作るのは1件だけ。`services-queue.md` の先頭の未完了項目から作る。
- テーマは「小さく作って小さく売る」。後でそのままデプロイ・公開できること。
- 種別は Web / Android(Java) / VST(JUCE + CMake) のみ。同じ種別が続きすぎないようにする。
- 優先順位: ユーザー獲得しやすさ > 少額でも売れること > 低い運用コスト(無料枠・買い切り)。
- ShotaArakawa の既存リポジトリと重複するものは作らない。
- 作成先: `YYYY-MM-DD-<短い英語スラッグ>/`。READMEに 概要/想定ユーザー/集客方法/売り方と価格案/デプロイ・公開手順/公開までのTODO を書く。
- 自動デプロイ: Web と VST のフォルダには必ず `deploy.json` を置く(書き方は `DEPLOY.md`)。push すると GitHub Actions が公開する。
  - Web: 静的に作れるものは Vite 等で `dist/` に出力し `type: pages`。サーバー処理が要る Next.js は OpenNext で `type: workers`。
  - VST: `type: vst`。無料版(Free)だけをビルドし、下書きリリースに置く。有料版は公開しない。
  - Web は `npm ci` とビルドが通ることを確認してから push する。
- 可能ならビルド・テストで確認。できない場合はREADMEにその旨を書く。
- 終わったら日報 `reports/YYYY-MM-DD.md` を `reports/TEMPLATE.md` の形式で書き、`REPORTS.md` の目印コメントのすぐ下にリンクを1行追加する(新しい順)。
- `services-queue.md` と `LOG.md` も更新し、まとめて main に直接 push。
- 既存フォルダの削除・force push はしない。
