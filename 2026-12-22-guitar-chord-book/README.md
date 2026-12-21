# 押さえ方図鑑 OsaeChord(Android)

ギター・ウクレレのコード名を入れると、**押さえ方を自動で探して「押さえやすい順」に図で表示**するアプリ。
指番号・セーハ・試聴つき。**曲のコードからおすすめのカポ位置**を計算し、**押さえた形からコード名を逆引き**もできる。通信なし・権限なし。

- アプリ名案: 押さえ方図鑑 - ギター・ウクレレのコード表
- パッケージ名: `com.shotaarakawa.osaechord`
- 対応: Android 8.0(API 26)以上、Java 11、依存ライブラリなし

![プレビュー](docs/preview.png)

(`scripts/render-preview.sh` で描いた画面のプレビュー。実機の見た目はこれに近いが同一ではない)

## 概要
| 画面 | できること |
|---|---|
| 調べる | コード名入力(表記ゆれ対応: `Cmaj7` `C△7` `Am7-5` `Bø` `C(add9)` `D/F#` `ConE` `Ｇ７`)、ルート音/種類ボタン、半音↑↓、押さえ方を最大 8 通り(かんたん/ふつう/むずかしい)、タップで試聴、☆でお気に入り、最近調べたコード |
| 逆引き | 指板(0〜12 フレット)をタップ → コード名の候補(分数コード・ベースが構成音外のものも)。候補をタップでその押さえ方へ |
| カポ | 曲のコードを並べて入力 → カポ 0〜7 ごとの「押さえる形」とセーハの数、★おすすめ位置、各形の図 |
| お気に入り | 保存した押さえ方を楽器ごとに一覧・試聴 |

- 表示切替: 丸の中を **指番号/度数(R・3・5…)/音名**、**左利き表示**、試聴のダウン/アップストローク
- 楽器: ギター(レギュラー)、ウクレレ(GCEA)、ドロップD・オープンG(Pro 予定)
- ほかのアプリの「共有」からテキストを受け取る(コード名 1 つ → 調べる、複数 → カポ計算)

### 押さえ方の探し方(手作りの表を持たない)
`core/VoicingFinder` が 4 フレット幅の窓をずらしながら各弦の候補(×/開放/構成音のフレット)を総当たりし、
「必須の構成音がそろう」「最低音がルート(分数ならベース)」「指 4 本で届く(必要ならセーハ)」形だけを残して点数順に並べる。
点数は指の本数・セーハ・ポジション・指の開き・ミュート・省いた音など。教本の定番形(`core/KnownShapes`: C/G/D… のオープンコード、6 弦/5 弦ルートのバレー形)は上位に来るようボーナス。
24 種類 × 12 ルート × 分数コード、どの調弦でも同じ仕組みで出せる。試聴音は `core/Strum`(Karplus-Strong)で合成するので音源ファイルもない。

## 想定ユーザー
- ギター・ウクレレ初心者(「F が押さえられない」「Bm7-5 って?」)
- 弾き語り・軽音部・バンドのコピー、コード譜サイトを見ながら練習する人
- カポ位置で悩む歌い手(キーを変えたい・押さえやすくしたい)

## 集客方法
- Play ストア検索: 「ギター コード表」「コード 押さえ方」「ウクレレ コード」「カポ 計算」は検索ボリュームが大きく、競合アプリは広告が多い・古いものが多い → 軽さ・広告の少なさ・逆引き/カポで差別化
- 姉妹アプリ・サービスからの導線: ステージ譜 StageSheet(コード譜ビューア)・ミミコピ・Tunetto(チューナー)・ChordRoll(コード進行)
- X/TikTok: 「F が押さえられない人へ: 押さえやすい F 4 通り」「カポ何番が楽か一瞬でわかる」の画面録画
- 将来: Web 版のコード表ページ(検索流入)からアプリへ

## 売り方と価格案
- v0.1: 全機能無料・広告なしで公開してレビューを集める
- v0.2: 無料版はお気に入り 12 個まで+「調べる」画面の一番下にバナー広告 1 枚(図の間には出さない)
- **Pro 買い切り ¥360**: お気に入り無制限・ドロップD/オープンG など変則チューニング・広告なし
- 差し込み口は `ui/Monetization.java` と `core/Plan.java`(`BILLING_ENABLED=false` の間は全員 Pro 扱い)

## デプロイ・公開手順
1. Android Studio(Ladybug 以降)でこのフォルダを開く → Gradle 同期(AGP 8.9.1 / compileSdk 35)
2. 実機で動作確認(下の TODO)
3. `Build > Generate Signed App Bundle` で `.aab` を作成(キーストアはリポジトリに入れない)
4. Play Console でアプリ作成 → 掲載情報は `docs/store-listing.md`、プライバシーポリシーは `docs/privacy-policy.md` を GitHub Pages 等で公開した URL
5. データセーフティ: 「データを収集しない・共有しない」
6. クローズドテスト(12 人 × 14 日)→ 製品版

※ Android は自動デプロイ対象外(Play Console 未登録のため `deploy.json` なし)

## 動作確認(この環境で行ったこと)
- `scripts/run-core-tests.sh`: core(純 Java)の単体テスト **41 件 成功**
  - 定番の押さえ方が 1 番目に出る(ギター C/G/D/A/E/Am/Em/Dm/CM7/A7/E7/B7/C7/G7/Am7、バレーの F/Bm/F#m/Bb/Fm/Gm、ウクレレ C/Am/F/G/D/A7/G7/A)
  - 全 24 種類 × 12 ルート × 3 調弦で、出てくる形がすべて「必須の構成音を含む・構成音外の音がない・指 4 本以内・開き 3 フレット以内・最低音がルート」
  - 逆引き(分数コード・Am7 と C6/A の両候補・ウクレレ)、カポ(Ab Fm Db Eb → カポ 1 で G Em C D)、表記ゆれ、合成音の音程(A3=220Hz±3%)
- 使っている Android API だけを宣言したスタブで **全 Java ファイル(core / audio / data / ui)を javac `-Xlint:all` でコンパイル**(警告・エラーなし)
- `scripts/render-preview.sh` で画面プレビュー PNG を描いて配置を目視確認
- **APK ビルド・実機確認は未実施**(この環境から Android SDK・Google Maven を取得できないため)

## 公開までの TODO
- [ ] Android Studio で実機ビルド、3 画面(調べる・逆引き・カポ)の操作確認
- [ ] 試聴音の音量・音色(端末スピーカーで小さすぎないか)、連打しても落ちないか
- [ ] 押さえ方の並び順を自分の感覚でチェック(気になる形は `KnownShapes` に追加 or 点数調整)
- [ ] 小さい画面(幅 360dp)で種類ボタン・カードの文字が切れないか
- [ ] adaptive icon・実機スクリーンショット → Play Console 登録
- [ ] v0.2: Play Billing(`pro_unlock`)・AdMob バナー

## ファイル構成
```
app/src/main/java/com/shotaarakawa/osaechord/
  core/   Note, ChordType, Chord(読み取り・移調), Tuning, Voicing, VoicingFinder(押さえ方探索),
          KnownShapes(定番形), ChordNamer(逆引き), Capo, Degree, Strum(合成音), DiagramLayout(図の座標), Favorites, Plan
  audio/  StrumPlayer(AudioTrack で鳴らす)
  data/   Prefs(設定・お気に入り・最近)
  ui/     MainActivity(4 タブ), ChordDiagramView, FretboardInputView, Ui, Monetization
app/src/test/…/core/   単体テスト
scripts/  run-core-tests.sh, render-preview.sh, RenderPreview.java
docs/     store-listing.md, privacy-policy.md, preview.png
```
