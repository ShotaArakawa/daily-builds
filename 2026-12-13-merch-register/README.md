# 物販レジ MerchRegi(ライブ・イベント物販のオフラインレジ Android アプリ)

## 概要
ライブハウスの物販卓・同人誌即売会・フリマで使う、**商品ボタンをタップするだけの物販専用レジ**。
合計 → 受取額(「ちょうど」「¥5,000」などのボタン)→ **おつりと内訳(千円札×3 500円玉×1)** → 確定、で記録。売れた分だけ在庫が減り、イベントごとの売上を集計して LINE 共有・CSV 保存できる。**通信なし・権限なし・アカウント不要**なので地下のライブハウスでも動く。

![レジ画面のイメージ](docs/mock-register.png)
(↑ HTML で作った画面イメージ。実機のスクショは公開前に差し替え)

- アプリ名: **物販レジ**(ストア表記案: `物販レジ - ライブ・イベント物販のかんたんレジ`、英名 MerchRegi)
- パッケージ名: `com.shotaarakawa.merchregi`
- 対応: Android 8.0(API 26)以上、targetSdk 35、縦画面、日本語
- 権限: **なし**。依存ライブラリ: **なし**(Android フレームワークのみ、Java 11)

### 機能
| 画面 | 内容 |
|---|---|
| レジ | 商品ボタン(3列・色分け・残数表示、残りわずかは黄色、完売は薄く)、タップで追加/長押しで1つ減らす、かご(−ボタン)、値引き(セット割)、現金/キャッシュレス、会計ダイアログ(受取候補ボタン・おつり・内訳)、直前の会計の「取り消す」、会計中は画面を消さない |
| 商品 | 追加・編集(名前・価格・在庫・色)、在庫空欄=数えない、並べ替え(↑↓)、削除(売上記録は残す) |
| イベント | ライブ/即売会ごとに作成・切り替え・名前変更、各イベントの売上合計、全イベント合計(Pro 予定) |
| 売上 | 合計・会計数・点数・客単価・ピーク時間帯、現金/キャッシュレス内訳と現金の数え合わせメモ、商品別(途中で値段を変えた分は別行)、在庫一覧、会計一覧(長押しで取消→在庫が戻る)、LINE 等へテキスト共有、CSV 保存(明細 / 商品別集計、UTF-8 BOM 付きで Excel でも文字化けなし) |

### 設計メモ
- `core/`(Android 非依存・純Java、JUnit でテスト済み)
  - `Cart`: タップ順のかご。在庫を超えて入れられない、値引きは小計を超えない、商品の編集・削除に追従(`refresh`)
  - `Change`: おつり、受取候補(ちょうど / 千円・5千円・1万円単位で切り上げ、最大4つ)、お札・硬貨の内訳
  - `Sale`: 会計。**商品名と単価を会計時点で写して保存**(後で値段を変えても過去の売上は変わらない)。現金の受取不足は確定できない
  - `Inventory`: 会計で在庫を減らし、取消で戻す(0未満にならない)
  - `Summary`: 取消を除いた集計、商品×単価ごとの行、時間帯別の会計数
  - `Csv`: 明細/集計 CSV(カンマ・改行・引用符のエスケープ、`=` `+` `-` `@` 始まりの数式インジェクション対策)、共有テキスト
  - `Yen`: `¥1,234` 表記と、`1,500円` `１５００` などゆるい入力の読み取り
- `data/Db`: SQLite(items / events / sales / sale_lines)。会計の記録と在庫の更新は1トランザクション。取消は記録を消さず `voided` 印。`data/Settings`: いまのイベント・Pro フラグ
- `ui/`: XML レイアウトを使わずコードで画面を組み立て(`Ui` ヘルパー)。暗い物販卓向けのダーク画面+大きな文字。ダイアログは明るいテーマ
- `ui/Monetization`: 広告・課金の差し込み口(v0.1 は `ADS_ENABLED=false` / `BILLING_ENABLED=false` で全機能無料・広告なし)

```
2026-12-13-merch-register/
├── settings.gradle / build.gradle / gradle.properties / gradlew(Gradle 8.14.3)
├── app/build.gradle                … AGP 8.9.1, compileSdk 35, minSdk 26
├── app/src/main/java/com/shotaarakawa/merchregi/
│   ├── core/  Yen, Item, Cart, Change, Sale, Inventory, Summary, EventInfo, Csv
│   ├── data/  Db, Settings
│   └── ui/    MainActivity(レジ), ItemsActivity, EventsActivity, SummaryActivity, Ui, Monetization
├── app/src/main/res/               … テーマ、仮アイコン、バックアップ設定
├── app/src/test/java/…/core/       … JUnit テスト 27 件
├── scripts/run-core-tests.sh       … Android SDK なしで core のテストを実行
└── docs/store-listing.md, docs/privacy-policy.md, docs/mock-register.png
```

## 想定ユーザー
- インディーバンド・弾き語り・地下アイドルの**物販担当**(メンバーや友人が交代で物販に立つ → 誰でも使える簡単さが必要)
- 同人サークル(コミケ・コミティア・文フリ)、ハンドメイド作家(デザフェス・minne のイベント)
- フリマ・マルシェ出店者、学園祭の模擬店
- 共通の困りごと: 電卓とメモで会計 → おつり間違い・在庫の数え間違い・終演後の精算が面倒。本格 POS(Airレジ等)は登録や周辺機器が大げさ、電波が弱い会場もある

## 集客方法
- **Play ストア検索**: 「物販 レジ」「イベント レジ アプリ」「即売会 レジ」「フリマ レジ」「簡易レジ」「おつり 計算」(掲載文は `docs/store-listing.md`)。差別化は「**物販専用・オフライン・登録不要・在庫つき**」
- **ライブハウス/即売会の口コミ**: 対バン相手の物販卓で見られる → 「それ何てアプリ?」。共有テキストの末尾にアプリ名を入れる案(v0.2)
- **X / TikTok**: 「物販卓あるある」「即売会のレジ、これにした」系の短い画面録画。コミケ・コミティア開催前(準備ツイートが増える時期)に投稿
- **ブログ記事**: 「バンド物販の準備リスト」「同人誌即売会 お釣りの準備」記事からストアへ(ポートフォリオにも掲載)
- **相互リンク**: Setori(セトリメーカー)・TrackPage(楽曲リンクページ)からバンド向けツールとして紹介

## 売り方と価格案
- v0.1: **無料・広告なし**で公開し、レビューとインストールを集める(物販は年に数回〜毎週なので、まず使ってもらう)
- v0.2: **バナー広告(AdMob。レジ画面には出さず、イベント一覧・売上画面のみ)**+**Pro 買い切り ¥480**
  - Pro: 広告非表示、全イベント合計・期間集計(月別・年別)、全期間の CSV、商品の写真ボタン(予定)
- 運用コストは **0 円**(サーバーなし)。Play Console 登録料($25、1回のみ)だけ

### 広告と Pro の入れ方(v0.2)
1. `app/build.gradle` に `com.google.android.gms:play-services-ads` と `com.android.billingclient:billing` を追加
2. `AndroidManifest.xml` に AdMob アプリIDの `<meta-data>` と `INTERNET` 権限を追加
3. `ui/Monetization.java` の `ADS_ENABLED` / `BILLING_ENABLED` を true にし、TODO 部分に AdView と `BillingClient`(購入→`settings.setPro(true)`、起動時に復元)を実装
4. Play Console でアプリ内アイテム `pro_unlock`(¥480)を作成、データセーフティを AdMob の内容に更新

## デプロイ・公開手順
### ローカルでビルド(Android Studio / Windows)
1. Android Studio(Ladybug 以降)で `2026-12-13-merch-register/` を開く(`local.properties` は自動生成)
2. エミュレータか実機で ▶ Run。「商品を登録する」→ 3〜4個登録 → タップで会計 → 「ちょうど」/「¥5,000」でおつり → 確定 → 在庫が減る → 「売上」で集計・共有・CSV 保存 → 会計を長押しで取消 → 在庫が戻る、を確認
3. コマンドラインなら:
   ```bash
   ./gradlew test             # core の単体テスト
   ./gradlew assembleDebug    # app/build/outputs/apk/debug/app-debug.apk
   ```
   SDK なしで core だけ確認する場合: `./scripts/run-core-tests.sh`

### Google Play で公開
1. 署名鍵を作成(Android Studio → Build → Generate Signed Bundle)。鍵は**リポジトリに入れない**(.gitignore 済み)
2. `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`
3. Play Console でアプリ作成 → 掲載情報に `docs/store-listing.md` を貼る、スクショ5枚、512px アイコン、プライバシーポリシーURL(`docs/privacy-policy.md` を GitHub Pages に置く)
4. データセーフティ: 「データを収集しない」「権限なし」
5. 個人アカウントはクローズドテスト(12人×14日)が必須 → バンド仲間・サークル仲間にテスター募集(実際の物販で使ってもらうのが一番のテスト)
6. 製品版リリース

※ Android はまだ自動デプロイ対象外(Play Console 未登録のため `deploy.json` なし)。

## 公開までのTODO
- [ ] Android Studio で開いてビルド・実機確認(この環境では未確認。下記「動作確認」参照)
- [ ] 実機で会計の流れを通し、ダイアログの見た目(明るいテーマ上のボタン色)、キーボードで「会計する」が隠れないかを確認
- [ ] 商品が多いとき(15個以上)のボタンの大きさ・文字の折り返し、長い商品名の表示
- [ ] 英語対応(画面の文言を `strings.xml` に移して values-en を追加)→ 海外の即売会・merch table 向けにも出せる
- [ ] アイコンを adaptive icon(foreground/background)+512px PNG に差し替え
- [ ] 実機スクリーンショット5枚とフィーチャーグラフィック(案は `docs/store-listing.md`)
- [ ] `docs/privacy-policy.md` を GitHub Pages で公開
- [ ] Play Console 登録 → クローズドテスター12人募集 → 14日テスト
- [ ] v0.2: AdMob+Pro(全イベント合計・期間集計)、サイズ違い(S/M/L)をまとめた商品ボタン、商品の写真

## 動作確認
- **core の単体テスト: 27件すべて成功**(JUnit 4.13.2 / JDK 21、`scripts/run-core-tests.sh`)
  - 金額: `¥1,234` 表記、`¥1,500` `1,500円` `１５００` の読み取り、負数・小数・桁あふれの拒否
  - かご: 合計・点数・タップ順、在庫超過/完売の拒否、在庫なし商品は 500 個でも OK、値引きが小計を超えない(商品を減らしても追従)、商品の値下げ・在庫修正・削除への追従
  - おつり: 不足額、受取候補(¥2,500 → ちょうど/¥3,000/¥5,000/¥10,000 など)、内訳の枚数最小化と合計一致(0〜30,000円)
  - 会計: 受取不足・空のかごは確定できない、キャッシュレスは受取=合計、会計後に商品を編集しても売上は不変、在庫の減少と取消での復元、在庫が負にならない
  - 集計/CSV: 取消を除外、現金/キャッシュレス、値下げ前後を別行、時間帯、「商品別の合計 − 値引き = 総売上」、BOM・ヘッダー・明細行、CSV エスケープと数式インジェクション対策、共有テキスト
- **Android アプリ全体のビルドは未実施**: この実行環境はネットワーク制限で Google Maven(AGP)と Android SDK を取得できないため。代わりに
  - 使っている Android API だけを宣言したスタブで、**全 Java ファイル(core / data / ui)を javac(`-Xlint:all`)でコンパイル**(エラー・警告なし)
  - リソース XML の整形式チェック
  - 実機での画面・ダイアログ・CSV 保存・共有は未確認(上の TODO)
