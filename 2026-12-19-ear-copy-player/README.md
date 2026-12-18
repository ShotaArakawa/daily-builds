# ミミコピ(MimiCopi)— 耳コピ・練習用プレイヤー(Android / Java)

端末の音源を **音程そのままで速度変更**・**キー変更**・**A-B ループ**・**区間ブックマーク**で再生する、耳コピとコピー練習のためのプレイヤー。オフライン・権限なし・サーバー不要。

![再生画面のプレビュー](docs/player-preview.png)

> 画像は `scripts/render-preview.sh` で描いた画面の下書き(実機スクリーンショットではありません)。

## 概要
- 音源を開く: 端末のファイル(mp3 / m4a / aac / wav / flac / ogg、mp4 等の動画の音声)を SAF で選ぶ。ファイルアプリの「アプリで開く」「共有」からも開ける。音源はコピーせず参照だけ
- **速度 25〜150%(音程そのまま)**、0.05 刻み+ 50/75/90/100% のワンタップ。原曲 BPM を入れると「♩=96」のように今の BPM も表示
- **キー ±12 半音**(速さそのまま)。原曲キーを入れると変更後のキー名(例: C → +2 で D)を表示。セント単位の微調整(Pro)
- **A-B ループ**: 再生しながら A・B を押すだけ。0.1 秒単位の微調整、ループボタン長押しで消去、ループ回数表示、頭で 1〜2 秒休む設定(楽器を構え直す時間)
- **だんだん速く**: ループ N 周ごとに速度を +n% して目標速度まで自動で上げる(例: 70% → 100%、2 周ごとに +5%)
- **区間ブックマーク**: 「サビ」「ソロ」など区間に名前を付けて保存、タップでその区間をループ。波形の上にも表示
- **波形表示**: タップ/なぞってシーク、「区間を拡大」でループ区間だけを横いっぱいに表示。波形は初回にデコードしてキャッシュ
- **大きい「◀ 5秒」ボタン**(2/3/5/10 秒を設定で選択。遅くしているときは戻す量も縮めるオプション)
- 曲ごとに速度・キー・ループ・ブックマーク・前回の位置を自動保存(Google バックアップ対象)
- Bluetooth キーボード/ページめくりペダル: スペース=再生/停止、←/PageUp=戻す、→/PageDown=進む、A/B キー、L=ループ切替。イヤホンが抜けたら停止、電話などで一時停止(オーディオフォーカス)

## 想定ユーザー
- バンドのコピー練習(ギター・ベース・ドラム)、軽音部、吹奏楽のパート練習
- 弾き語り・歌ってみたで「この部分をゆっくり・キーを下げて」聴きたい人
- ダンス練習(遅くして振りを確認、サビだけループ)

## 集客方法
- Play ストア検索: 「耳コピ アプリ」「再生速度 変更 音程そのまま」「ABリピート」「キー変更 プレイヤー」「バンド 練習 アプリ」をタイトル・説明に自然に入れる(`docs/store-listing.md`)
- 姉妹サービスからの導線: KeyTempo(BPM・キー判定 Web)で調べた BPM/キーをそのまま入れる流れ、StageSheet(コード譜ビューア)・Tunetto(チューナー)からの相互リンク
- X / TikTok で「サビだけ 70%→100% で練習」の画面録画、軽音部・吹奏楽部の口コミ

## 売り方と価格案
- v0.1: 広告なし・全機能無料で公開してレビューを集める
- v0.2: 無料版=ブックマーク 1 曲 3 個まで+曲一覧の下にバナー広告 1 枚(再生画面には出さない)
- **Pro 買い切り ¥480**(Play Billing `pro_unlock`): ブックマーク無制限・セント微調整・広告非表示
- 差し込み口: `ui/Monetization.java`(`BILLING_ENABLED` / `ADS_ENABLED`)と `core/Plan.java`(無料の上限)

## アプリ情報
- アプリ名: ミミコピ(ストア表示名案「ミミコピ - 耳コピ・速度変更・ABループ」)
- パッケージ名: `com.shotaarakawa.mimicopi`
- minSdk 26(Android 8.0)/ targetSdk 35、Java 11、依存ライブラリなし(フレームワークのみ)
- 権限: なし(INTERNET も不要)

## 構成
```
app/src/main/java/com/shotaarakawa/mimicopi/
  core/   純 Java(Android 非依存・単体テストあり)
    Tempo        速度の丸め・ピッチ倍率(2^(半音/12))・BPM 換算・表示
    KeyName      原曲キー+半音 → キー名(E♭ / F#m 等)
    Loop         A-B ループ(A/B 設定・最短長・微調整・ジャンプ判定)
    SpeedTrainer だんだん速く(周回数 → 速度)
    Seek         n 秒戻す/進む(ループ区間内に留める)
    Bookmark / SongState  区間ブックマーク・曲ごとの設定の保存形式
    Peaks        PCM → 波形ピーク(10ms ブロック → 表示ビン、量子化キャッシュ)
    Recents      最近の曲(新しい順・最大 50)
    Plan         無料/Pro の差
  audio/  Player(MediaPlayer + PlaybackParams、オーディオフォーカス)/ PeakLoader(MediaExtractor + MediaCodec で波形)
  data/   Settings / Store(SharedPreferences と波形キャッシュ)
  ui/     MainActivity(曲一覧・設定)/ PlayerActivity(再生画面)/ WaveformView / Ui / Monetization
```
- 速度・キー変更は Android 標準の `PlaybackParams`(Sonic ベースのタイムストレッチ)を使うので、ネイティブライブラリ不要で APK が小さい

## ビルド・動作確認
- Android Studio で `2026-12-19-ear-copy-player/` を開いて Run(または `./gradlew assembleDebug`)
- core の単体テスト(SDK 不要): `scripts/run-core-tests.sh` → **46 件成功**
- 画面プレビュー(SDK 不要): `scripts/render-preview.sh docs/player-preview.png`
- この環境での確認範囲:
  - core テスト 46 件成功(速度の丸め・ピッチ倍率・キー名・ループ境界・だんだん速く・保存形式の往復・波形ピーク)
  - 使っている Android API だけを宣言したスタブで **全 Java ファイル(core / audio / data / ui)を javac `-Xlint:all` でコンパイル**(警告・エラーなし)
  - マニフェスト・リソース XML の整形式チェック、画面プレビュー PNG で配置を目視確認
  - **Android SDK / Gradle プラグインは取得できない環境のため、APK ビルドと実機確認は未実施**(下の TODO)

## デプロイ・公開手順
1. Android Studio で開き、実機で Run(下の確認項目)
2. アイコンを adaptive icon に差し替え、`Build > Generate Signed App Bundle` で AAB を作る(鍵はリポジトリに入れない)
3. Play Console でアプリ作成 → `docs/store-listing.md` を貼る → スクリーンショット(実機で撮影)→ プライバシーポリシー(`docs/privacy-policy.md` を GitHub Pages 等で公開して URL を登録)
4. データ セーフティ: 「データを収集しない・共有しない」
5. 内部テスト → クローズドテスト(個人アカウントは 12 人×14 日が必要)→ 製品版
- Android は自動デプロイ対象外のため `deploy.json` は置いていない

## 公開までの TODO
- [ ] 実機で mp3 / m4a / flac / wav / 動画(mp4)を開いて再生・波形が出るか
- [ ] 速度 50% / 25% とキー ±12 の音質確認(端末差が大きいので 2 機種以上)。崩れる端末があれば下限を 0.4 に上げる
- [ ] A-B ループの戻りの正確さ(SEEK_CLOSEST が遅い端末で頭が欠けないか)。欠けるなら `JUMP_GUARD_MS`/先読みシークを調整
- [ ] 画面オフ・他アプリ表示中の再生(v0.1 はフォアグラウンド前提。v0.2 で MediaSession + フォアグラウンドサービス+通知の再生ボタン)
- [ ] Bluetooth ペダルでの操作確認
- [ ] adaptive icon・ストア用スクリーンショット・紹介画像
- [ ] v0.2: Play Billing(`pro_unlock` ¥480)と AdMob バナー(曲一覧のみ)

## 利用イベント
- Android のため Web の計測スクリプト(`svc`)は対象外。課金導入時に Play Console の統計で「インストール→Pro 購入」を見る
