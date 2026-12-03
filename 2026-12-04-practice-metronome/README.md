# TempoLog(メトロノーム+練習記録 Android アプリ)

## 概要
「メトロノームを止めたら、そのまま練習記録になる」楽器練習アプリ。
**練習スタート** でクリックとタイマーが同時に始まり、**終了して記録** で「日時・練習時間・使った最高BPM・練習項目」が保存される。
記録から 今日/7日間/連続日数(ストリーク)/項目ごとのテンポの伸び(例: 80→96 BPM +20%)を表示する。

- アプリ名: **TempoLog**(ストア表記案: `TempoLog - メトロノーム&練習記録`)
- パッケージ名: `com.shotaarakawa.tempolog`
- 対応: Android 8.0(API 26)以上、targetSdk 35、縦画面、日本語/英語
- 依存ライブラリ: **なし**(Android フレームワークのみ、Java 11)→ APK が小さく、ビルドが壊れにくい

### 機能
| 画面 | 内容 |
|---|---|
| メイン | 30–300 BPM(±1/±5・スライダー・タップテンポ)、1–12拍子、分割(4分/8分/3連/16分)、1拍目アクセント、音色(ビープ/ウッド)、音量、拍ライト、練習項目の入力(過去の項目を候補表示)、練習タイマー、今日/連続/7日間 |
| 練習記録 | 連続日数(大きく表示)、最長連続・累計、7日間の棒グラフ、項目ごとのテンポの伸び、最近の記録100件(長押しで削除)、CSV 書き出し(BOM付きでExcelでも文字化けしない) |

- 「クリックなし(タイマーのみ)」にすると、テンポを使わない練習(曲通し・基礎練)も記録できる(BPM は「–」扱い)
- 10秒未満のセッションは誤タップとみなして保存しない
- 前回の BPM・拍子・音色などを復元。記録と設定は Google バックアップ対象(機種変更で消えない)

### 設計メモ
- `core/`(Android 非依存・純Java): JUnit でテスト済み
  - `MetronomeClock`: 次クリック位置を double で持ち回し、**サンプル単位**でクリック位置を決める(137 BPM で10分鳴らしても誤差1フレーム未満、バッファサイズに依存しない)
  - `ClickRenderer` / `ClickSynth`: クリック音をコードで合成(音源ファイル不要)、バッファをまたいでも途切れない。音声スレッドでの確保なし
  - `TapTempo`: 直近6回の平均、2秒空いたらリセット
  - `PracticeStats`: 日付区切りは端末のタイムゾーン。「今日まだ練習していなくても昨日まで続いていればストリーク継続」扱い(夜練習する人のストリークが朝に0にならない)。項目名は大文字小文字・前後空白を無視して集計
- `audio/MetronomeEngine`: `AudioTrack`(MODE_STREAM, LOW_LATENCY, 端末ネイティブのサンプルレート)に256フレームずつ書き込む専用スレッド。拍ライトは**再生ヘッド位置**と照合して点灯するので、音と光がずれにくい
- `data/PracticeDb`: 端末内 SQLite(サーバー不要)。`data/Settings`: SharedPreferences
- `ui/`: `Activity` 2枚+自作 View(`BeatView`, `BarChartView`)。targetSdk 35 の edge-to-edge 強制に合わせて `SystemBars` で余白を追加
- v0.1 はバックグラウンド再生なし(アプリを離れたら記録して停止)。フォアグラウンドサービス権限が不要なのでストア審査が楽

```
2026-12-04-practice-metronome/
├── settings.gradle / build.gradle / gradle.properties / gradlew(Gradle 8.14.3)
├── app/build.gradle               … AGP 8.9.1, compileSdk 35, minSdk 26
├── app/src/main/java/com/shotaarakawa/tempolog/
│   ├── core/     MetronomeClock, ClickSynth, ClickRenderer, TapTempo, PracticeSession, PracticeStats, TimeFormat
│   ├── audio/    MetronomeEngine
│   ├── data/     PracticeDb, Settings
│   └── ui/       MainActivity, HistoryActivity, BeatView, BarChartView, SystemBars, Monetization
├── app/src/main/res/               … レイアウト、文字列(en/ja)、仮アイコン(vector)
├── app/src/test/java/.../core/     … JUnit 4(15件)
├── scripts/run-core-tests.sh       … Android SDK なしで core のテストを実行
└── docs/store-listing.md           … Play ストア掲載文・キーワード・スクショ案
```

## 想定ユーザー
- 楽器を独学・レッスンで練習している人(ギター・ピアノ・ベース・ドラム・管楽器)
- 吹奏楽部・軽音部の中高生/大学生、その指導者(「毎日何分練習したか」を見せたい)
- 「メトロノームアプリと練習記録アプリを別々に使うのが面倒」な人

## 集客方法
- **Play ストア検索**: 「メトロノーム」「練習記録」「練習時間 記録」を狙う。単体メトロノームは競合が多いので「メトロノーム 練習記録」の複合キーワードで差別化する(公開前に上位アプリの機能を確認)(掲載文・キーワードは `docs/store-listing.md`)
- **SNSで拡散しやすい仕掛け**: 連続日数・7日グラフ・テンポの伸び(80→120 BPM)をスクショしてXに上げやすい見た目にしている。#練習記録 #ギター練習 #毎日練習 で「◯日連続」投稿を促す(v0.2 で共有ボタン)
- **コミュニティ**: 吹奏楽・軽音部の顧問/先輩向けに「部員の練習時間をCSVで集める」使い方を紹介、ギター講師ブログ・YouTube 概要欄で紹介してもらう
- **海外**: 英語ストア掲載も同時に出す(「metronome practice log」は英語圏でも定番需要)
- shotaarakawa.github.io(ポートフォリオ)や TrackPage などの音楽系ツールから相互リンク

## 売り方と価格案
| 段階 | 内容 | 価格 |
|---|---|---|
| v0.1(公開直後) | 全機能無料・広告なし。レビューと利用者を先に集めてストア順位を上げる | 無料 |
| v0.2〜 | AdMob バナー(メイン画面下部の広告枠)を表示 | 無料+広告 |
| 広告非表示 | Play Billing のアプリ内購入(非消費型 `remove_ads`)で広告を消す | 買い切り ¥300〜¥480 |
| 将来の Pro 候補 | バックグラウンド再生、セットリスト/テンポ自動アップ(+2 BPM ずつ)、ウィジェット | 広告非表示とセットで ¥600 |

- 運用コスト: **0円**(サーバーなし。Google Play 登録料 $25 の一回払いのみ)
- 広告・課金の差し込み口は `ui/Monetization.java`(`ADS_ENABLED=false` の間は広告枠も購入ボタンも非表示)

### 広告と広告非表示の入れ方(v0.2)
1. `app/build.gradle` のコメントを外して `play-services-ads` と `billing` を追加
2. `AndroidManifest.xml` に AdMob アプリIDの `<meta-data android:name="com.google.android.gms.ads.APPLICATION_ID" …/>` を追加
3. `Monetization.ADS_ENABLED = true` にし、TODO 部分に AdView(アダプティブバナー)と `BillingClient`(購入確認→`settings.setPro(true)`、起動時に `queryPurchasesAsync` で復元)を実装
4. Play Console でアプリ内アイテム `remove_ads` を作成、データセーフティを AdMob の内容に更新

## デプロイ・公開手順
### ローカルでビルド(Android Studio / Windows)
1. Android Studio(Ladybug 以降)で `2026-12-04-practice-metronome/` を開く(`local.properties` は自動生成)
2. 実機かエミュレータで ▶ Run。クリックが鳴る・拍ライトが光る・記録が保存されることを確認
3. コマンドラインなら:
   ```bash
   ./gradlew test             # core の単体テスト
   ./gradlew assembleDebug    # app/build/outputs/apk/debug/app-debug.apk
   ```
   SDK なしで core だけ確認する場合: `./scripts/run-core-tests.sh`

### Google Play で公開
1. 署名鍵を作成(Android Studio → Build → Generate Signed Bundle)。鍵は**リポジトリに入れない**(.gitignore 済み)
2. `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`
3. Play Console でアプリ作成 → 掲載情報に `docs/store-listing.md` を貼る、スクショ5枚、512px アイコン、プライバシーポリシーURL(「データを収集しません」の1ページを GitHub Pages に置く)
4. 個人アカウントはクローズドテスト(12人×14日)が必須 → 楽器仲間・部活に声をかけてテスター募集、その間に v0.2 を準備
5. 製品版リリース

## 公開までのTODO
- [ ] Android Studio で開いてビルド・実機確認(この環境では未確認。下記「動作確認」参照)
- [ ] 実機でクリックのタイミングと拍ライトのずれを確認(低価格端末・Bluetooth イヤホンでも)
- [ ] アイコンを adaptive icon(foreground/background)+512px PNG に差し替え
- [ ] スクリーンショット5枚(ja/en)とフィーチャーグラフィック作成
- [ ] プライバシーポリシーページ作成(GitHub Pages)
- [ ] Play Console 登録 → クローズドテスター12人募集 → 14日テスト
- [ ] v0.2: 記録の共有画像ボタン、AdMob+広告非表示購入、テンポ自動アップ練習モード

## 動作確認
- **core の単体テスト: 15件すべて成功**(JUnit 4.13.2 / JDK 21、`scripts/run-core-tests.sh`)
  - クリック位置がサンプル単位で正確(120 BPM@48kHz で 0/24000/48000…)、137 BPM×10分でもズレ蓄積なし、バッファサイズ(64/1000)で結果が変わらない
  - 拍子・分割・アクセントのパターン、BPM の範囲制限、タップテンポ(平均・2秒リセット・6回上限)
  - クリック音の音量差(アクセント>拍>分割)・先頭/末尾がゼロ(プチノイズなし)・バッファをまたいで鳴り続ける・音量0で無音
  - 日付区切り(JST 0:00)、7日集計、ストリーク(今日未練習でも継続扱い・2日空くと0)、最長ストリーク、項目ごとの伸び、時間表示・CSV エスケープ
- **Android アプリ全体のビルドは未実施**: この実行環境はネットワーク制限で Google Maven(AGP)と Android SDK を取得できないため。代わりに全 Java ファイルの構文チェック、XML の整形式チェック、コード中の `R.string/R.id/R.color` 参照とリソース定義の突き合わせ(英日の文字列キー一致含む)を行い、問題なし
