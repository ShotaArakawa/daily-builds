# VoxRange(声の音域チェッカー Android アプリ)

## 概要
マイクに向かって「あー」と声を出すと、**いまの音名がリアルタイムに出て、0.2秒伸ばせた音だけが最低音/最高音として記録される**音域測定アプリ。
測った音域と曲の音域(「曲名 音域」で検索すると出てくる `mid1G〜hiC` など)から、**カラオケで歌いやすいキー(-7〜+7)**を提案する。結果は SNS 用の画像カードでシェアできる。

- アプリ名: **VoxRange**(ストア表記案: `音域チェッカー VoxRange - カラオケのキー提案`)
- パッケージ名: `com.shotaarakawa.voxrange`
- 対応: Android 8.0(API 26)以上、targetSdk 35、縦画面、日本語/英語
- 権限: マイク(`RECORD_AUDIO`)のみ。**音声は端末内で解析するだけで、録音・保存・送信はしない**
- 依存ライブラリ: **なし**(Android フレームワークのみ、Java 11)

### 機能
| 画面 | 内容 |
|---|---|
| 測定 | 大きな音名(カラオケ表記 hiC 等)+国際式・Hz・セントのずれ、「伸ばし」ゲージ、C2〜C7 の鍵盤帯に音域といまの音を表示、最低音/最高音/幅(○オクターブ+○半音)/近い声種(目安)、終了すると自動保存、結果カードをシェア |
| キーを調べる | 曲の最低音・最高音を入力(`mid1G` / `G3` どちらも可、全角・♯・b も可、−/+ で半音ずつ)→ おすすめキー(必要なら「1オクターブ下で」)と、-7〜+7 全キーの「歌いやすい/ギリギリ/音域外」一覧 |
| 履歴 | 自己ベスト(全記録の最低音と最高音)、測定回数と「最初の記録から最高音 +○半音」、成長グラフ(Pro 予定)、一覧、全削除 |

### 設計メモ
- `core/`(Android 非依存・純Java、JUnit でテスト済み)
  - `PitchDetector`: YIN 法(差分関数→累積平均正規化→しきい値 0.15 の最初の谷→放物線補間)。探索は 60〜1400Hz。無音(RMS<0.01)・ノイズは「無声」。2048 サンプル窓で 1 フレーム約 0.9ms(PC)
  - `RangeTracker`: 確からしさ 0.8 以上の音が **10 フレーム(約 0.23 秒)±0.75 半音以内で続いたときだけ**採用 → 裏返りやオクターブ誤検出で記録が伸びない。ビブラート(±40 セント)は 1 音として扱う
  - `KeySuggester`: 候補 = キー -7〜+7 ×(原曲 / 1オクターブ下 / 上)。①はみ出す半音数が最小 ②上下とも端から 2 半音の余裕 ③原曲オクターブ優先 ④キー変更が小さい方、の順で選ぶ。はみ出しが避けられない曲は上下均等にはみ出す方を選ぶ
  - `Notes`: カラオケ表記(**A で段が切り替わる**: mid2G# の次が hiA=440Hz、hiC=C5)⇔ MIDI ⇔ 国際式の変換と、ゆるい入力の読み取り
  - `VoiceGuide`: 合唱の大まかな音域との重なりで「近い声種(目安)」。`ShareText`: 共有文(日/英)。`RangeRecord`: 自己ベストと伸び
- `audio/MicPitchSource`: `AudioRecord`(44.1kHz・PCM_FLOAT・`VOICE_RECOGNITION` ソース=自動音量調整が弱くピッチ検出向き)、1024 サンプルずつ読んで 2048 窓をずらし、専用スレッドで検出 → メインスレッドへ
- `data/RangeDb`: 測定結果(日時・最低音・最高音)を SQLite に保存。`data/Settings`: 直近の音域・最後に入れた曲の音域・Pro フラグ。どちらも Google バックアップ対象
- `ui/CardRenderer` + `ui/ShareImageProvider`: 1080×1080 の結果カード PNG を作り、自前の最小 ContentProvider で共有先アプリに読み取り専用で渡す(AndroidX の FileProvider を入れないため)
- `ui/Monetization`: 広告・課金の差し込み口(v0.1 は `ADS_ENABLED=false` / `BILLING_ENABLED=false` で全機能無料・広告なし)

```
2026-12-10-vocal-range/
├── settings.gradle / build.gradle / gradle.properties / gradlew(Gradle 8.14.3)
├── app/build.gradle               … AGP 8.9.1, compileSdk 35, minSdk 26
├── app/src/main/java/com/shotaarakawa/voxrange/
│   ├── core/     Notes, PitchDetector, RangeTracker, KeySuggester, VoiceGuide, RangeRecord, ShareText
│   ├── audio/    MicPitchSource
│   ├── data/     RangeDb, Settings
│   └── ui/       MainActivity, KeyActivity, HistoryActivity, RangeBarView, HistoryChartView, CardRenderer, ShareImageProvider …
├── app/src/main/res/               … レイアウト、文字列(英/日)、色、仮アイコン
├── app/src/test/java/…/core/       … JUnit テスト 36 件
├── scripts/run-core-tests.sh       … Android SDK なしで core のテストを実行
└── docs/store-listing.md, docs/privacy-policy.md
```

## 想定ユーザー
- カラオケ好き(「この曲、自分に合うキーはいくつ?」「hiC 出てる?」)
- ボイトレ中の人(最高音が伸びていく記録を残したい)
- 歌ってみた・弾き語りをする人(原曲キーから何個下げるか決めたい)
- 合唱・軽音のボーカル(自分のパート・声種の目安を知りたい)

## 集客方法
- **Play ストア検索**: 「音域 測定」「音域 チェック」「カラオケ キー」「声域」「vocal range」を狙う(掲載文は `docs/store-listing.md`)。既存の音域アプリは測るだけのものが多いので「**曲に合うキーまで出す**」「裏返りで記録が盛られない」で差別化
- **結果カードのシェア**: 「わたしの音域 mid1A – hiC」画像+ `#音域チェッカー` → X / Instagram ストーリーで「音域どれくらい?」の会話が生まれやすい。カードにアプリ名を入れて自然に流入
- **短尺動画**: 「hiC チャレンジ」「男性が女性曲を歌うならキーいくつ?」を TikTok / ショートで(画面録画+声)
- **検索記事・ブログ**: 「カラオケ キー 決め方」「mid2G とは」を解説する記事からストアへ(ポートフォリオサイトにも掲載)
- **相互リンク**: EarDrill(音感トレーナー)・TempoLog(練習記録)・Setori(セトリメーカー)から紹介

## 売り方と価格案
- v0.1: **無料・広告なし**で公開し、レビューとインストール数を先に集める
- v0.2: **バナー広告(AdMob)**+**Pro 買い切り ¥360**(広告非表示・成長グラフ)
- 運用コストは **0 円**(サーバーなし、解析は端末内)。かかるのは Play Console 登録料($25、1回のみ)

### 広告と Pro の入れ方(v0.2)
1. `app/build.gradle` に `com.google.android.gms:play-services-ads` と `com.android.billingclient:billing` を追加
2. `AndroidManifest.xml` に AdMob アプリIDの `<meta-data android:name="com.google.android.gms.ads.APPLICATION_ID" …/>` を追加
3. `ui/Monetization.java` の `ADS_ENABLED` / `BILLING_ENABLED` を true にし、TODO 部分に AdView(アダプティブバナー)と `BillingClient`(購入確認→`settings.setPro(true)`、起動時に `queryPurchasesAsync` で復元)を実装
4. Play Console でアプリ内アイテム `pro_unlock`(¥360)を作成、データセーフティを AdMob の内容に更新
5. 測定中は広告を出さない(マイク使用中に画面が動くと測定の邪魔になるため、広告は履歴・キー画面のみが無難)

## デプロイ・公開手順
### ローカルでビルド(Android Studio / Windows)
1. Android Studio(Ladybug 以降)で `2026-12-10-vocal-range/` を開く(`local.properties` は自動生成)
2. 実機で ▶ Run(エミュレータはマイク入力が不安定なので実機推奨)。マイク許可 →「測定スタート」→ 声に合わせて音名が変わる・ゲージが満ちると最低/最高が更新される・「終了して保存」で履歴に入る・キー画面で提案が出る・シェアで画像が付くことを確認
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
4. データセーフティ: 「データを収集しない」。マイク権限の用途は「声の高さをその場で解析するため(録音・保存・送信なし)」と明記
5. 個人アカウントはクローズドテスト(12人×14日)が必須 → カラオケ仲間・バンド仲間にテスター募集
6. 製品版リリース

※ Android はまだ自動デプロイ対象外(Play Console 未登録のため `deploy.json` なし)。

## 公開までのTODO
- [ ] Android Studio で開いてビルド・実機確認(この環境では未確認。下記「動作確認」参照)
- [ ] 実機で男女数人の声を測り、`RangeTracker` の確定時間(10 フレーム)と確からしさ(0.8)を調整。地声の低音域(lowG 付近)と裏声の高音域(hihiA 付近)が拾えるか
- [ ] Bluetooth イヤホンのマイク・内蔵マイクでの差を確認(必要なら「内蔵マイクで測ってください」の注意書き)
- [ ] アイコンを adaptive icon(foreground/background)+512px PNG に差し替え
- [ ] スクリーンショット5枚(ja/en)とフィーチャーグラフィック作成(案は `docs/store-listing.md`)
- [ ] `docs/privacy-policy.md` を GitHub Pages で公開
- [ ] Play Console 登録 → クローズドテスター12人募集 → 14日テスト
- [ ] v0.2: AdMob+Pro(成長グラフ・広告非表示)購入、曲の音域を履歴に保存(「マイ曲リスト」)

## 動作確認
- **core の単体テスト: 36件すべて成功**(JUnit 4.13.2 / JDK 21、`scripts/run-core-tests.sh`)
  - 音名: カラオケ表記の段の切り替わり(mid2G#→hiA)、A0〜G#7 の全音でカラオケ表記/国際式の往復変換、全角・♯・b・大文字の読み取り
  - ピッチ検出: D2〜E6 の正弦波で ±5 セント以内、倍音の多い波形でオクターブ誤りなし、30 セントのずれを ±3 セントで測定、無音・小音量・ホワイトノイズ(20 回)は無声、ノイズ混じりの声は検出
  - 音域記録: 伸ばした音は 1 回だけ確定、3〜5 フレームの裏返り/オクターブ誤検出は無視、ビブラート ±40 セントは 1 音、濁った声で途切れる、5000 フレーム伸ばしても破綻しない
  - キー提案: 収まる曲は原曲キー、高すぎる曲は下げる、男性が女性曲 → 1オクターブ下、広すぎる曲は上下均等にはみ出す、-7〜+7 の一覧
  - **通しテスト**: マイク入力と同じ 2048 窓・1024 ずらしで、倍音+遅れてかかるビブラート+ノイズ+息継ぎ入りの合成「歌声」の音階から、最低音/最高音を正しく測定(男性 mid1A〜hiE・女性 mid2A〜hihiC)、0.1 秒の裏返りは記録しない。1 フレーム約 0.9ms(ホップ間隔 23ms に対して十分速い)
- **Android アプリ全体のビルドは未実施**: この実行環境はネットワーク制限で Google Maven(AGP)と Android SDK を取得できないため。代わりに
  - 使っている Android API だけを宣言したスタブ+リソースから生成した `R` で、**全 Java ファイルを javac(`-Xlint:all`)でコンパイル**(エラー・警告なし)
  - XML の整形式チェック、コード/XML 中の `R.*` / `@string` 等の参照とリソース定義の突き合わせ(英日の文字列キー一致・書式指定子の一致・未使用文字列なし)
  - 実機でのマイク入力・画面の見た目・共有は未確認(上の TODO)
