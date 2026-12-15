# ステージ譜 StageSheet(弾き語り用 歌詞・コード譜ビューア Android アプリ)

## 概要
歌詞・コード譜を**貼り付けるだけ**で、黒地に大きな文字の**ステージ表示**にする Android アプリ。
曲の長さ(またはテンポ)に合わせた**自動スクロール**と、**Bluetooth ページめくりペダル**・画面タップでのめくりで、ギターを弾きながら両手を離さずに最後まで歌える。セトリ順に並べて、最後のページで「次」を押せば次の曲へ。**通信なし・権限なし・アカウント不要**。

| ChordPro の曲 | 移調+2・カポ2(鳴るのは A、押さえるのは G) | 「コード行+歌詞行」のテキスト(幅 360dp) |
|---|---|---|
| ![](docs/stage-preview.png) | ![](docs/stage-preview-capo.png) | ![](docs/stage-preview-plain.png) |

(↑ アプリと同じ並べ方のロジック `core/SheetLayout` で描いたプレビュー。`scripts/render-preview.sh` で作成。実機スクショは公開前に差し替え)

- アプリ名: **ステージ譜**(ストア表記案: `ステージ譜 - 歌詞・コード譜の自動スクロール`、英名 StageSheet)
- パッケージ名: `com.shotaarakawa.stagesheet`
- 対応: Android 8.0(API 26)以上、targetSdk 35、日本語。ステージ画面は縦横どちらでも(タブレットの横置きにも)
- 権限: **なし**。依存ライブラリ: **なし**(Android フレームワークのみ、Java 11)

### 機能
| 画面 | 内容 |
|---|---|
| 曲一覧 | 「セトリ」タブ(セトリ順・合計時間)/「全曲」タブ、タップでステージ表示、長押しで 編集・セトリに追加/外す・テキスト共有・削除。ファイル読み込み(.txt/.cho/.chordpro 複数選択、UTF-8/Shift_JIS/UTF-16 自動判定)。初回は見本の曲2つ入り |
| 追加・編集 | 貼り付け欄(等幅)、`[ ]` `【見出し】` `{key}` `{tempo}` `{duration}` の挿入ボタン、書き方ヘルプ、「保存して表示」。**他アプリの「共有」からテキストを受け取って追加**(ブラウザのコード譜をそのまま) |
| ステージ | 黒地+大きな文字(14〜48sp)、コードは歌詞のその文字の真上、見出しはバッジ、サビは左に線。**自動スクロール**(曲の長さで最後まで・最初の画面はイントロ分とどめる・速さ×0.5〜2.0 を曲ごとに記憶)。**めくり**: ペダル(PageDown/PageUp・矢印・スペース/Enter)、画面の下半分タップ=次/上半分=前、音量ボタン(設定で ON)、メディアキー(再生/一時停止=自動スクロール、次/前=曲送り)。最後のページで「次」→次の曲。**移調**(♭/♯ はキーに合わせて自動)、**カポ**(鳴るキーはそのまま押さえやすいフォームを「◎かんたん」で提案)。長押しで操作バーを隠す。画面は消えない |
| セトリ | ↑↓で並べ替え・✕で外す、曲を複数選んで追加、**テキストから並べる**(Setori の共有文・YouTube チャプター・「M1 曲名」形式を読み、登録済みの曲と照合。見つからない曲は一覧で表示)、合計時間、テキストで共有、セトリの切り替え・名前変更・削除 |

### 対応する書き方
```
{title: 曲名}  {artist: アーティスト}
{key: G}  {tempo: 120}  {duration: 3:45}  {capo: 2}
【Aメロ】                 ← 見出し(「Aメロ」「サビ」「Chorus:」だけの行も見出し)
[G]窓をあけたら [D]朝の匂い   ← ChordPro: コードを歌詞の直前に [ ]
{soc} … {eoc}             ← サビ(左に線)
{c: 間奏 ×2}              ← コメント
```
または、よくある「コード行+歌詞行」のテキスト(等幅の見た目で位置を合わせて自動変換。全角1文字=半角2文字分):
```
C       G
夕焼けの帰り道        →  [C]夕焼けの[G]帰り道
```
`{key:}` は書いてあるコード(カポをつけたフォーム)のキー。なければ最初のコードから推定。

### 設計メモ
- `core/`(Android 非依存・純Java、JUnit でテスト済み)
  - `Chord`: コード名の判定(「Aメロ」「Chorus」はコードにしない)、全角・♯♭の正規化、移調(分数コードのベースも)、キーごとの ♭/♯ の選び方
  - `ChordPro`: ChordPro のディレクティブ・インラインコード・見出し行・タブ譜ブロック・コメントの読み取り。読めない書式は無視して落ちない
  - `PlainChordText`: 「コード行+歌詞行」→ ChordPro(東アジアの文字幅で列を合わせる。`TextWidth`)
  - `Display`: 移調とカポ。「鳴るキー」「押さえるフォームのキー」と見出しの1行、カポ候補
  - `SheetLayout`: 画面幅での並べ方(文字幅は `Measurer` で注入 → Android は `Paint.measureText`、テストは固定幅)。コードが歌詞より長いときは歌詞の間をあける、区切りで折り返し、長い歌詞は文字単位で折り返し(サロゲートペアを割らない)
  - `ScrollPlan`: 自動スクロールの速さ(長さ → なければ テンポ×行数で見積もり → なければ 3 分)、リードイン、倍率
  - `Pedal`: キーコード → 操作、ページ送り量(15% 重ねて前の行を残す)、最後のページ判定
  - `SetlistImport`: セトリ文から曲名を取り出し(番号・タイムスタンプ・メモ・MC 行を除く)、全角半角・大文字小文字・記号を無視して照合(部分一致は候補が1つのときだけ)
  - `TextDecode`: UTF-8 / BOM / Shift_JIS(Windows のメモ帳)判定、ファイル名 → 曲名
- `data/Db`: SQLite(songs / setlists / setlist_songs)。曲ごとに移調・カポ・文字サイズ・速さを保存。`data/Settings`: いまのセトリ・めくり設定・Pro フラグ
- `ui/`: XML レイアウトなしでコードで組み立て(`Ui` ヘルパー)。譜面は `SheetView`(Canvas に直接描画)、自動スクロールは `Choreographer` で毎フレーム
- `ui/Monetization`: 課金・広告の差し込み口(v0.1 は `BILLING_ENABLED=false` で全機能無料・広告なし。ON にすると無料版は 10 曲・セトリ1つ)

```
2026-12-16-stage-chord-viewer/
├── settings.gradle / build.gradle / gradle.properties / gradlew(Gradle 8.14.3)
├── app/build.gradle                … AGP 8.9.1, compileSdk 35, minSdk 26
├── app/src/main/java/com/shotaarakawa/stagesheet/
│   ├── core/  Chord, ChordPro, PlainChordText, TextWidth, Song, Display, SheetLayout, ScrollPlan, Pedal, SetlistImport, Durations, TextDecode, Samples
│   ├── data/  Db, SongRow, Settings
│   └── ui/    MainActivity(一覧), EditActivity(追加・編集・共有の受け取り), StageActivity(ステージ), SetlistActivity, SheetView, Songs, Ui, Monetization
├── app/src/main/res/               … テーマ、仮アイコン、バックアップ設定
├── app/src/test/java/…/core/       … JUnit テスト 49 件
├── scripts/run-core-tests.sh       … Android SDK なしで core のテストを実行
├── scripts/render-preview.sh       … core の並べ方で譜面のプレビュー PNG を作る(開発用)
└── docs/store-listing.md, docs/privacy-policy.md, docs/stage-preview*.png
```

## 想定ユーザー
- **弾き語り**(路上ライブ・カフェライブ・オープンマイク)、バンドのボーカル/ギター
- 教会・集会の奉仕(ワーシップ)、ギター/ウクレレ教室、カラオケやボイトレの練習
- 共通の困りごと: 紙の歌詞カードは曲が増えると管理できない、スマホのメモやブラウザは文字が小さい・画面が消える・演奏中にスクロールできない。既存の海外製アプリは日本語(全角)のコード位置がずれる、英語 UI

## 集客方法
- **Play ストア検索**: 「歌詞 自動スクロール」「コード譜 アプリ」「弾き語り アプリ」「譜面 ペダル」「ページめくり ペダル」「ChordPro」「カポ 計算」(掲載文は `docs/store-listing.md`)。差別化は「**日本語のコード位置が合う・貼るだけ・ペダル対応・オフライン**」
- **ペダル購入者**: 「ページめくりペダル Android」で検索する人向けに、Amazon の安価なペダルでの動作確認記事・動画(ブログ/ポートフォリオに掲載)
- **X / TikTok / YouTube Shorts**: 路上・カフェライブで「譜面台のスマホが勝手に流れる」短い動画。弾き語り勢のハッシュタグ(#弾き語り #路上ライブ)
- **相互リンク**: Setori(セトリメーカー)の共有テキストをそのまま貼れる → Setori の結果画面・README から導線。EarDrill(音感トレーナー)・VoxRange(音域チェッカー)からも紹介
- **教室・コミュニティ**: ギター/ウクレレ教室の先生に「生徒にコード譜を配る」用途で紹介(ChordPro テキストで配れる)

## 売り方と価格案
- v0.1: **無料・広告なし**で公開し、レビューとインストールを集める
- v0.2: **Pro 買い切り ¥600**(曲数無制限・セトリ複数)。無料版は **10 曲・セトリ1つまで**(弾き語りの1ステージ分は無料で足りる → 気に入った人が買う)
  - 広告は入れるとしても曲一覧だけ。**演奏中のステージ画面には絶対に出さない**(ストアでも明記)
- 運用コストは **0 円**(サーバーなし)。Play Console 登録料($25、1回のみ)だけ
- 楽曲の歌詞・コード譜はアプリに同梱しない(権利の問題を避ける。見本の曲はこのアプリ用に書いたオリジナル)

### Pro の入れ方(v0.2)
1. `app/build.gradle` に `com.android.billingclient:billing` を追加
2. `ui/Monetization.java` の `BILLING_ENABLED` を true にし、`showProDialog` に「購入する」ボタンと `BillingClient`(購入 → `settings.setPro(true)`、起動時に `queryPurchasesAsync` で復元)を実装
3. Play Console でアプリ内アイテム `pro_unlock`(¥600)を作成
4. 広告も入れる場合は AdMob + `INTERNET` 権限、データセーフティとプライバシーポリシーを更新

## デプロイ・公開手順
### ローカルでビルド(Android Studio / Windows)
1. Android Studio(Ladybug 以降)で `2026-12-16-stage-chord-viewer/` を開く(`local.properties` は自動生成)
2. エミュレータか実機で ▶ Run。見本の曲をタップ → ステージ表示 →「▶ 自動」で流れる → 下半分タップでめくる → ♯+1 / カポ → 一覧の「＋ 曲を追加」で貼り付け → セトリ編集の「テキストから並べる」、を確認
3. ブラウザでコード譜のテキストを選択 →「共有」→「ステージ譜に追加」で取り込めることを確認
4. Bluetooth ページめくりペダル(またはBluetoothキーボードの PageDown/矢印)をペアリングしてめくりを確認
5. コマンドラインなら:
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
5. 個人アカウントはクローズドテスト(12人×14日)が必須 → 弾き語り仲間・バンド仲間にテスター募集(実際のライブで使ってもらう)
6. 製品版リリース

※ Android はまだ自動デプロイ対象外(Play Console 未登録のため `deploy.json` なし)。

## 公開までのTODO
- [ ] Android Studio で開いてビルド・実機確認(この環境では未確認。下記「動作確認」参照)
- [ ] 実機で自動スクロールの滑らかさ(60fps で 1px 未満の移動が続くときのカクつき)と、手で動かした後の追従を確認
- [ ] 実際のペダル(PageDown 型・矢印型)で、二重送り・フォーカス移動が起きないかを確認
- [ ] 長い曲名がステージ画面の見出しで切れる → 文字を縮めるか2行に
- [ ] 横画面(タブレット)で2段組み表示(v0.2 候補)
- [ ] 英語対応(画面の文言を `strings.xml` に移して values-en)→ 海外の ChordPro ユーザーにも出せる
- [ ] アイコンを adaptive icon(foreground/background)+512px PNG に差し替え
- [ ] 実機スクリーンショット5枚とフィーチャーグラフィック(案は `docs/store-listing.md`)
- [ ] `docs/privacy-policy.md` を GitHub Pages で公開
- [ ] Play Console 登録 → クローズドテスター12人募集 → 14日テスト
- [ ] v0.2: Pro(曲数無制限・セトリ複数)、曲ごとのカウントイン(クリック音)、バックアップ用に全曲を .zip で書き出し

## 動作確認
- **core の単体テスト: 49件すべて成功**(JUnit 4.13.2 / JDK 21、`scripts/run-core-tests.sh`)
  - コード: 判定(sus4/add9/分数/テンション)と「Aメロ」「Chorus」などの除外、全角・♯♭の正規化、移調(ベース音も)、キーごとの ♭/♯
  - ChordPro: ディレクティブ、歌詞の前のテキスト、コードだけの行、サビ/見出し/コメント/タブ譜、空行のまとめ、全角カッコ・CRLF・閉じていない [ 、テンポ「♩=96」、キー推定、1行目が曲名のときの除去
  - コード行+歌詞行: 全角の列合わせ、英語の歌詞、歌詞より右のコード、全角文字の途中のコード、歌詞のないコード行の連続
  - 並べ方: コードが歌詞の真上、長いコードで歌詞をあける、区切りで折り返し(画面幅を超えない)、長い歌詞の文字単位の折り返し(文字が欠けない)、移調の反映、サロゲートペア
  - 移調・カポ: カポを足しても鳴るキーは同じ、譜面の {capo:} の扱い、♭表記、カポ候補(E → カポ0/2/4)、見出しの1行
  - 自動スクロール/ペダル: 長さの見積もり、速さとリードイン、倍率の刻み、キー割り当て、音量ボタン設定、ページ送りの重なりとクランプ、最後のページ判定
  - セトリ: Setori の共有文・YouTube チャプター・「M1」形式の読み取り、「1999」のような数字の曲名を壊さない、照合(全角・記号無視、あいまいな部分一致はしない)
  - 文字コード: UTF-8(BOM あり/なし)、Shift_JIS、UTF-16、ファイル名 → 曲名
- **譜面の見た目**: `scripts/render-preview.sh` で core の並べ方をそのまま Java2D(Noto Sans CJK JP)で描画し、コードの位置・折り返し・見出しを目視確認(上の画像)
- **Android アプリ全体のビルドは未実施**: この実行環境はネットワーク制限で Google Maven(AGP)と Android SDK を取得できないため。代わりに
  - 使っている Android API だけを宣言したスタブで、**全 Java ファイル(core / data / ui)を javac(`-Xlint:all`)でコンパイル**(エラー・警告なし)
  - マニフェスト・リソース XML の整形式チェック
  - 実機での画面・自動スクロール・ペダル・共有の受け取りは未確認(上の TODO)
