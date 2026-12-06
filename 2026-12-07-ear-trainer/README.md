# EarDrill(音感トレーナー Android アプリ)

## 概要
**1日10問・約5分**で「インターバル(音程)」と「コードの種類」を耳で当てる音感トレーニングアプリ。
苦手な項目ほど多く出題し、間違えたら「選んだ答えだとこう聴こえる」を同じ高さで聴き比べられる。連続日数と項目別の正答率を記録する。

- アプリ名: **EarDrill**(ストア表記案: `EarDrill - 音感トレーニング・耳コピ練習`)
- パッケージ名: `com.shotaarakawa.eardrill`
- 対応: Android 8.0(API 26)以上、targetSdk 35、縦画面、日本語/英語
- 依存ライブラリ: **なし**(Android フレームワークのみ、Java 11)。音はアプリ内で合成するので音源ファイルもなし

### 機能
| 画面 | 内容 |
|---|---|
| ホーム | 連続日数・今日の解答数(10問で1日達成)・7日間の正答率、「今日の1セット」ボタン(前回のコース)、コース一覧(コースごとの正答率、上級バッジ) |
| 出題 | ▶もう一度聴く、答えボタン(2〜3列)、正解/不正解の色表示、不正解時の「聴き比べ」、10問で結果(点数・連続日数・復習項目・シェア・もう1セット) |
| 記録と苦手 | 連続/最長連続/累計、コース別×項目別の正答率バー、最も苦手な項目に「⚠ 苦手」 |

### コース
| コース | 出題 | 鳴らし方 | 区分 |
|---|---|---|---|
| インターバル入門 | M3 / P4 / P5 / P8 | 上行 | 無料 |
| インターバル全部 | 12種類 | 上行・下行ランダム | 無料 |
| インターバル同時 | 12種類 | 2音同時 | **上級** |
| コード: メジャーかマイナーか | maj / m | 分散和音→和音 | 無料 |
| コード: 三和音 | maj / m / dim / aug / sus4 | 和音 | 無料 |
| コード: セブンス | M7 / 7 / m7 / m7(b5) / dim7 | 和音 | **上級** |

### 設計メモ
- `core/`(Android 非依存・純Java、JUnit でテスト済み)
  - `QuestionGenerator`: 重み = 1 + 3×苦手度(ラプラス補正した誤答率、未解答は0.5)。同じ項目は2問続けない。最低音を C3〜E5 の範囲でランダムに移調(絶対的な高さで当て推量できないように)
  - `ToneSynth`: ピアノ風の減衰音(倍音6本・高い倍音ほど速く減衰・5ms アタック・40ms リリース)。ピーク0.8に正規化して和音でも音割れなし、音の頭と終わりは0でプチノイズなし
  - `DrillSession`: 10問の進行、1問1回答、復習項目の抽出
  - `TrainingStats`: 10問解いた日を「達成日」として連続日数を計算(今日未達でも昨日まで続いていれば継続扱い)。正答率はコース別に保持(同じ M3 でも上行と同時で難しさが違うため)
  - `ShareText`: X 等に投稿しやすい共有文(点数・連続日数・ハッシュタグ・ストアURL)
- `audio/TonePlayer`: 合成は専用スレッド、`AudioTrack`(MODE_STATIC、端末ネイティブのサンプルレート)で再生。新しい音は前の音を止めてから
- `data/AnswerDb`: 1解答ごとに端末内 SQLite に保存(途中でやめても記録は残る)。`data/Settings`: SharedPreferences(前回コース・Pro購入済みフラグ)。どちらも Google バックアップ対象
- `ui/Monetization`: 広告・課金の差し込み口(v0.1 は `ADS_ENABLED=false` / `BILLING_ENABLED=false` で全コース無料・広告なし)

```
2026-12-07-ear-trainer/
├── settings.gradle / build.gradle / gradle.properties / gradlew(Gradle 8.14.3)
├── app/build.gradle               … AGP 8.9.1, compileSdk 35, minSdk 26
├── app/src/main/java/com/shotaarakawa/eardrill/
│   ├── core/     Interval, ChordType, Course, QuestionGenerator, ToneSynth, DrillSession, TrainingStats, ShareText …
│   ├── audio/    TonePlayer
│   ├── data/     AnswerDb, Settings
│   └── ui/       MainActivity, DrillActivity, StatsActivity, Texts, SystemBars, Monetization
├── app/src/main/res/               … レイアウト、文字列(en/ja)、仮アイコン(vector)
├── app/src/test/java/.../core/     … JUnit 4(28件)
├── scripts/run-core-tests.sh       … Android SDK なしで core のテストを実行
└── docs/store-listing.md           … Play ストア掲載文・キーワード・スクショ案
```

## 想定ユーザー
- 吹奏楽部・軽音部・合唱部の中高生/大学生(「ハモりが合わない」「音程が取れない」)
- 音大・音楽系の受験生(聴音の基礎練習)
- 耳コピしたいギタリスト・DTMer・ボカロP志望(コードの響きを聴き分けたい)

## 集客方法
- **Play ストア検索**: 「音感 トレーニング」「耳コピ 練習」「音程 練習」「聴音」を狙う(掲載文は `docs/store-listing.md`)。日本語の音感アプリは古い・広告過多のものが多いので「1日5分」「苦手を自動で多めに出題」「聴き比べ」で差別化
- **部活内の口コミ**: 結果シェア(「9/10問正解 🔥12日連続 #音感トレーニング」)で部員同士・友達同士で競える。顧問・パートリーダー向けに「毎日1セット」の使い方を紹介
- **SNS**: X / TikTok で「この音程わかる?」クイズ動画(アプリ画面の録画)→ 概要欄にストアリンク
- **相互リンク**: TempoLog(練習記録アプリ)・ChordRoll(コード進行メーカー)・ポートフォリオから紹介
- **海外**: 英語掲載も同時に出す(「ear training」は世界的に定番の検索語)

## 売り方と価格案
| 段階 | 内容 | 価格 |
|---|---|---|
| v0.1(公開直後) | 全コース無料・広告なし。レビューと利用者を先に集める | 無料 |
| v0.2〜 | AdMob バナー(ホーム下部)+ 上級コース(同時インターバル・セブンス)を購入制に | 無料+広告 |
| Pro(買い切り) | 上級コース解放+広告非表示(非消費型アイテム `pro_unlock`) | **¥480** |
| 将来の追加 | 転回形・テンション(9th/11th/13th)・コード進行の聴き取り・メロディ書き取り | Pro に含める or 追加パック ¥240 |

- 運用コスト: **0円**(サーバーなし。Google Play 登録料 $25 の一回払いのみ)

### 広告と上級コースの入れ方(v0.2)
1. `app/build.gradle` に `com.google.android.gms:play-services-ads` と `com.android.billingclient:billing` を追加
2. `AndroidManifest.xml` に AdMob アプリIDの `<meta-data android:name="com.google.android.gms.ads.APPLICATION_ID" …/>` を追加
3. `ui/Monetization.java` の `ADS_ENABLED` / `BILLING_ENABLED` を true にし、TODO 部分に AdView(アダプティブバナー)と `BillingClient`(購入確認→`settings.setPro(true)`、起動時に `queryPurchasesAsync` で復元)を実装
4. Play Console でアプリ内アイテム `pro_unlock`(¥480)を作成、データセーフティを AdMob の内容に更新
5. 中高生の利用が多い想定なので、AdMob の「子ども向け/年齢」設定とファミリーポリシーを確認する

## デプロイ・公開手順
### ローカルでビルド(Android Studio / Windows)
1. Android Studio(Ladybug 以降)で `2026-12-07-ear-trainer/` を開く(`local.properties` は自動生成)
2. 実機かエミュレータで ▶ Run。音が鳴る・答えると色が変わる・10問で結果が出る・記録画面に反映されることを確認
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
4. 個人アカウントはクローズドテスト(12人×14日)が必須 → 部活・バンド仲間にテスター募集(このアプリは毎日使う設計なので14日テストと相性が良い)
5. 製品版リリース

※ Android はまだ自動デプロイ対象外(Play Console 未登録のため `deploy.json` なし)。

## 公開までのTODO
- [ ] Android Studio で開いてビルド・実機確認(この環境では未確認。下記「動作確認」参照)
- [ ] 実機で音色・音量を確認(スマホスピーカーで低音 C3 付近が聴き取れるか。必要なら `QuestionGenerator.LOW_LIMIT` を上げる)
- [ ] アイコンを adaptive icon(foreground/background)+512px PNG に差し替え
- [ ] スクリーンショット5枚(ja/en)とフィーチャーグラフィック作成(案は `docs/store-listing.md`)
- [ ] プライバシーポリシーページ作成(GitHub Pages)
- [ ] Play Console 登録 → クローズドテスター12人募集 → 14日テスト
- [ ] v0.2: AdMob+Pro(上級コース解放)購入、シェア画像(テキストだけでなく結果カード画像)

## 動作確認
- **core の単体テスト: 28件すべて成功**(JUnit 4.13.2 / JDK 21、`scripts/run-core-tests.sh`)
  - 全コース×500問で音域(C3〜E5)・音の数・幅が正しい、同じ項目が連続しない、上行/下行が両方出る、同じシードで同じ出題
  - 苦手(正答率25%)の項目が得意な項目の1.8倍以上出題される
  - 合成音: A4=440Hz(ゼロ交差で実測)、鳴らし方ごとの長さ、ピーク正規化で音割れなし、頭/末尾/音の境目が無音でプチノイズなし
  - 10問で終了、二重回答・未回答で次へ進めない、復習項目の重複なし
  - 連続日数(10問未満の日は途切れる/今日未達でも継続)、最長連続、7日正答率、コース別スコアの分離、苦手項目の判定、共有文
- **Android アプリ全体のビルドは未実施**: この実行環境はネットワーク制限で Google Maven(AGP)と Android SDK を取得できないため。代わりに
  - 使っている Android API だけを宣言したスタブ+リソースから生成した `R` で、**全 Java ファイルを javac でコンパイル**(エラー・警告なし)
  - XML の整形式チェック、コード/XML 中の `R.*` / `@string` 等の参照とリソース定義の突き合わせ(英日の文字列キー一致・未使用文字列なし)
