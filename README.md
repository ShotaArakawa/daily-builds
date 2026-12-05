# daily-builds

毎日1件、「小さく作って小さく売る」個人開発の雛形を自動で作るリポジトリです。
クラウドのスケジュール済みタスク(毎日 3:17 JST)が更新します。

- 対象: Webサービス / Androidアプリ(Java) / VSTプラグイン(JUCE)
- 優先: ユーザー獲得しやすさ > 少額でも売れること > 低い運用コスト
- 成果物: `YYYY-MM-DD-<slug>/` フォルダ(各フォルダにREADME)

| ファイル | 役割 |
|---|---|
| `services-queue.md` | 作るもののキュー(上から順に処理、空になったら自動で3件追加) |
| `REPORTS.md` | 日報一覧(毎日の実施内容へのリンク、新しい順) |
| `reports/` | 日報本体(`YYYY-MM-DD.md`) |
| `LOG.md` | 実行ログ(1実行1行) |
| `CLAUDE.md` | 自動実行時のルール |

## 自動デプロイ

`deploy.json` があるフォルダは、push すると GitHub Actions が自動で公開します(Web → Cloudflare、VST → Windows版を下書きリリース)。設定方法と最初の準備は [DEPLOY.md](DEPLOY.md) を参照。
