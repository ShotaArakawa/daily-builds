# LOG

| 日付 | 種別 | 作ったもの | 状態 | 次にやること |
|---|---|---|---|---|
| 2026-11-29 | - | リポジトリ初期化(README / キュー / ルール) | 完了 | 翌3:17から自動実行開始 |
| 2026-12-01 | VST | DriftDelay テープ/ピンポン・ディレイ(`2026-12-01-tape-delay/`) | Linuxでビルド・DSPテスト成功 | Windowsビルド&DAW試聴、次回はWeb「楽曲クレジット&リンクページ」 |
| 2026-12-02 | Web | TrackPage 楽曲クレジット&リンクページ(`2026-12-02-track-credit-page/`) | ビルド・テスト20件・E2E(URL共有モード)成功 | Supabase接続確認&Cloudflareデプロイ、次回はVST「ボーカル向けディエッサー」 |
| 2026-12-03 | VST | SilkEss ボーカル向けディエッサー(`2026-12-03-vocal-deesser/`) | Linuxでビルド(Pro/Free)・DSPテスト18件・UI表示確認 | Windowsビルド&歌声で調整、次回はAndroid「練習用メトロノーム+練習記録」 |
| 2026-12-04 | Android | TempoLog メトロノーム+練習記録(`2026-12-04-practice-metronome/`) | coreテスト15件成功、Androidビルドは未実施(SDK取得不可) | Android Studioでビルド&実機確認、次回はVST「軽量ウェーブテーブル・シンセ」 |
| 2026-12-05 | VST | PocketWave 軽量ウェーブテーブル・シンセ(`2026-12-05-wavetable-synth/`) | Linuxでビルド(Pro/Free)・DSPテスト20件・UI表示確認、8音×ユニゾン4でCPU約2% | Windowsビルド&DAWで演奏・プリセット調整、次回はWeb「コード進行ジェネレーター」 |
| 2026-12-06 | Web | ChordRoll コード進行メーカー&MIDI書き出し(`2026-12-06-chord-progression-midi/`) | npm ci・ビルド・テスト29件・Playwright E2E成功、deploy.json(pages: chordroll)配置 | Cloudflare Secrets登録で公開&試聴調整、次回はAndroid「音感トレーナー」 |
| 2026-12-07 | Android | EarDrill 音感トレーナー(`2026-12-07-ear-trainer/`)+DriftDelay の出品素材 `store/listing.md` | coreテスト28件成功、スタブでの全Javaコンパイル確認、Androidビルドは未実施(SDK取得不可) | Android Studioでビルド&実機で音色確認、次回はVST「ワンノブLo-fiエフェクト」 |
| 2026-12-08 | VST | HazeFi ワンノブLo-fiエフェクト(`2026-12-08-lofi-one-knob/`)+SilkEss の出品素材 `store/listing.md` | Linuxでビルド(Pro/Free)・DSPテスト22件・UI表示確認 | Windowsビルド&DAWで聴感調整、次回はキューに新案3件を追加(Web/Android) |
| 2026-12-09 | Web | Setori セトリメーカー(`2026-12-09-setlist-maker/`)+キューに新案3件(Web/Android/VST) | npm ci・ビルド・テスト31件・Playwright E2E成功、deploy.json(pages: setori)配置 | 公開確認&実機で足元セトリ印刷、次回はAndroid「声の音域チェッカー」 |
| 2026-12-10 | Android | VoxRange 声の音域チェッカー(`2026-12-10-vocal-range/`) | coreテスト36件成功(合成歌声の通しテスト含む)、スタブでの全Javaコンパイル確認、Androidビルドは未実施(SDK取得不可) | Android Studioで実機ビルド&男女の声で検出調整、次回はVST「ボーカル用ワンノブ・コンプ」 |
| 2026-12-11 | VST | MaeVox ボーカル用ワンノブ・コンプ(`2026-12-11-vocal-one-knob-comp/`)+PocketWave の出品素材 `store/listing.md` | Linuxでビルド(Pro/Free)・DSPテスト23件・UI表示確認 | Windowsビルド&歌声で PUSH カーブ調整、次回はキューに新案3件を追加(Web/Android から) |
| 2026-12-12 | Web | KeyTempo 曲の BPM・キー判定(`2026-12-12-bpm-key-finder/`)+キューに新案3件(Web/Android/VST) | npm ci・ビルド・テスト42件(24キー判定・BPM精度)・Playwright E2E成功、deploy.json(pages: keytempo)配置 | 実曲での精度確認&公開確認、次回はAndroid「ライブ物販レジ」 |
| 2026-12-13 | Android | 物販レジ MerchRegi ライブ・イベント物販のオフラインレジ(`2026-12-13-merch-register/`) | coreテスト27件成功、スタブでの全Javaコンパイル確認、Androidビルドは未実施(SDK取得不可) | Android Studioで実機ビルド&実際の物販で試用、次回はVST「配信向けラウドネスメーター」 |
| 2026-12-14 | VST | LoudNavi 配信向けラウドネスメーター(`2026-12-14-loudness-meter/`) | Linuxでビルド(Pro/Free)・計測テスト26件(EBU 3341/3342)・UI描画確認 | Windowsビルド&DAWで実曲確認、次回はキューに新案3件を追加(Web/Android から) |
| 2026-12-14 | 基盤 | アクセス解析の組み込み(計測スクリプトの自動差し込み、TrackPage・ChordRoll・Setori・KeyTempo に利用イベント。ダッシュボードは非公開リポジトリ service-metrics) | 4アプリのビルド・テスト成功、KeyTempo は今回の push で初回デプロイ予定 | Variables に METRICS_URL を登録して Deploy を手動実行 |
| 2026-12-15 | Web | Kurabe MIX聴き比べ(`2026-12-15-mix-ab-compare/`)+キューに新案3件(Web/Android/VST) | npm ci・ビルド・テスト25件(EBU 3341 基準のLUFS・頭合わせ)・Playwright E2E成功、deploy.json(pages: kurabe)配置 | 実曲で聴き比べ&公開確認、次回はAndroid「弾き語り用 歌詞・コード譜ビューア」 |
| 2026-12-16 | Android | ステージ譜 StageSheet 弾き語り用 歌詞・コード譜ビューア(`2026-12-16-stage-chord-viewer/`) | coreテスト49件成功、スタブでの全Javaコンパイル確認、譜面プレビューPNGで位置合わせを目視確認、Androidビルドは未実施(SDK取得不可) | Android Studioで実機ビルド&ペダル・自動スクロール確認、次回はVST「ボーカル用ダブラー(ADT)」 |
| 2026-12-17 | VST | WingVox ボーカル用ワンノブ・ダブラー(`2026-12-17-vocal-doubler/`) | Linuxでビルド(Pro/Free)・DSPテスト29件(モノ互換・ピッチ揺れ・SHIFT)・UI描画確認、store/ 作成 | Windowsビルド&歌声で WIDTH カーブ調整、次回はキューに新案3件を追加(Web/Android から) |
| 2026-12-18 | Web | Tunetto オンラインチューナー(`2026-12-18-online-tuner/`)+キューに新案4件(1件目を作成、残りAndroid/VST/Web) | npm ci・ビルド(楽器別5ページ生成)・テスト40件(ピッチ検出精度・Low-B・基準音)・Playwright E2E成功、deploy.json(pages: tunetto)配置 | 実物の楽器・iPhoneで検出確認&公開URL確認、次回はAndroid「耳コピ用プレイヤー」 |
| 2026-12-19 | Android | ミミコピ MimiCopi 耳コピ・練習用プレイヤー(`2026-12-19-ear-copy-player/`) | coreテスト46件成功、スタブでの全Javaコンパイル確認(警告なし)、画面プレビューPNGで配置確認、Androidビルドは未実施(SDK取得不可) | Android Studioで実機ビルド&速度/キー変更の音質・ループ精度確認、次回はVST「ボーカル用ワンノブ・リバーブ」 |
| 2026-12-20 | VST | HaloVox ボーカル用ワンノブ・リバーブ(`2026-12-20-vocal-reverb/`) | Linuxでビルド(Pro/Free)・DSPテスト27件(RT60・プリディレイ・ダッキング・安定性)・UI描画確認、store/ 作成 | Windowsビルド&歌声で SPACE カーブ・ダッキング調整、次回はWeb「MIX 依頼 見積もり&依頼書メーカー」 |
| 2026-12-21 | Web | MixIrai MIX依頼 見積もり&依頼書メーカー(`2026-12-21-mix-request/`) | npm ci・ビルド・テスト22件・Playwright E2E成功、deploy.json(pages: mixirai)配置 | 公開URL確認&相場の数字を実際の料金で調整、次回はキューが空なので新案3件を追加(Android から) |
| 2026-12-22 | Android | 押さえ方図鑑 OsaeChord ギター・ウクレレのコード押さえ方(`2026-12-22-guitar-chord-book/`)+キューに新案3件(Android/VST/Web、1件目を作成) | coreテスト41件成功(定番形の順位・全24種×12ルート×3調弦の妥当性・逆引き・カポ)、スタブでの全Javaコンパイル確認(警告なし)、画面プレビューPNGで確認、Androidビルドは未実施(SDK取得不可) | Android Studioで実機ビルド&試聴音・並び順確認、次回はVST「ワンノブ・ポンプ」 |
| 2026-12-23 | VST | NoriPump ワンノブ・ポンプ(サイドチェイン風ダッキング)(`2026-12-23-one-knob-pump/`) | Linuxでビルド(Pro/Free)・DSPテスト31件(拍同期・ループ追従・段差なし・LOW ONLY の帯域分割)・UI描画確認、store/ 作成 | Windowsビルド&DAWで拍同期・カーブを耳で確認、次回はWeb「TAB譜メーカー」 |
| 2026-12-24 | Web | TabKaku TAB譜メーカー(`2026-12-24-tab-maker/`) | npm ci・ビルド・テスト25件(入力操作・共有URL・MIDI・描画)・Playwright E2E 23項目成功、deploy.json(pages: tabkaku)配置 | 公開URL確認&実機で試聴・PNG・印刷確認、次回はキューが空なので新案3件を追加(Android から) |
| 2026-12-25 | Android | 練習ロクオン RokuOn ワンタップ練習録音(`2026-12-25-practice-recorder/`)+キューに新案3件(Android/VST/Web、1件目を作成) | coreテスト28件成功(WAV読み書き・落ちたファイルの救出・メーター・無音カット・番号/連続日数)、スタブでの全Javaコンパイル確認(警告なし)、画面プレビューPNGで確認、Androidビルドは未実施(SDK取得不可) | Android Studioで実機ビルド&録音レベル・無音カットのしきい値確認、次回はVST「ドラム用ワンノブ・トランジェントシェイパー」 |
| 2026-12-26 | VST | Hajiki ドラム用ワンノブ・トランジェントシェイパー(`2026-12-26-drum-transient-shaper/`) | Linuxでビルド(Pro/Free)・DSPテスト32件(レベル非依存・アタック±14dB・一定音は触らない・FOCUS分離・切替で段差なし)・UI描画確認、store/ 作成 | Windowsビルド&実際のドラムでPUNCHのかかり方確認、次回はWeb「ノルマ電卓」 |
| 2026-12-27 | Web | ノルマ電卓 NormaCalc ライブのノルマ・収支計算(`2026-12-27-live-norma-calc/`) | npm ci・ビルド・テスト27件・Playwright E2E 36項目成功、deploy.json(pages: normacalc)配置 | 公開URL確認&実機で画像保存・共有URL確認、次回はキューが空なので新案3件を追加(Android から) |
| 2026-12-28 | Android | 音程ドリル OnteiDrill 歌の音程練習(`2026-12-28-pitch-practice/`)+キューに新案3件(Android/VST/Web、1件目を作成) | coreテスト34件成功(合成した声で検出→採点まで通す: ぴったり/50¢低い/20¢高い/オクターブ違い/無音/ぶら下がり)、スタブでの全Javaコンパイル確認(警告なし)、画面プレビューPNGで確認、Androidビルドは未実施(SDK取得不可) | Android Studioで実機ビルド&実際の歌声で判定の厳しさ・タイミング補正を確認、次回はVST「ワンノブ・ローエンド」 |
| 2026-12-29 | VST | Zuun ワンノブ・ローエンド(倍音+サブで低音を足す)(`2026-12-29-one-knob-low-end/`) | Linuxでビルド(Pro/Free)・DSPテスト36件(原音ビット一致・レベル非依存の倍音・サブ1オクターブ下・リミッター天井・低域モノ化・PHONE)・UI描画確認、store/ 作成 | Windowsビルド&実際のベース/808とスマホ実機で聴感確認、次回はWeb「作詞の音数カウント&韻チェッカー」 |
| 2026-12-30 | Web | オトカズ Otokazu 歌詞の音数カウント&韻チェッカー(`2026-12-30-lyric-mora-counter/`) | npm ci・ビルド・テスト26件(モーラ/音節・辞書での読み・韻・共有URL)・Playwright E2E 48項目成功、deploy.json(pages: otokazu)配置 | 公開URLとスマホでの辞書読み込みを確認、次回はキューが空なので新案3件を追加(Android から) |
| 2026-12-31 | Android | リズム感ドリル Tatan リズム感トレーナー(`2026-12-31-rhythm-tap-trainer/`)+キューに新案3件(Android/VST/Web、1件目を作成) | coreテスト32件成功(合成した叩き方で採点〜アドバイス: 走る/もたる/裏の遅れ/クリックが消えると走る/ばらつき/余分・ミス、全16リズム×3BPMで満点、タイミング調整の推定)、スタブでの全Javaコンパイル確認(警告なし)、画面プレビューPNGで確認、Androidビルドは未実施(SDK取得不可) | Android Studioで実機ビルド&タップの時刻精度・タイミング調整・ペダル入力を確認、次回はVST「ワンノブ・マキシマイザー」 |
| 2027-01-01 | VST | Atsu ワンノブ・マキシマイザー(配信向け音圧)(`2027-01-01-one-knob-maximizer/`) | Linuxでビルド(Pro/Free)・DSPテスト32件(トゥルーピーク天井 +0.074dB 以内・LUFS 単調・MATCH・AUTO TARGET)・AUTO TARGET の通し確認・UI描画確認、store/ 作成 | Windowsビルド&実際の曲で SMOOTH/LOUD の歪み・LUFS 表示を確認、次回はWeb「ライブ告知画像メーカー」 |
| 2027-01-02 | Web | 告知メーカー Kokuchi ライブ告知画像メーカー(`2027-01-02-live-flyer-maker/`) | npm ci・ビルド・テスト29件(出演者/告知文/X文字数/ツアー解析/ZIP/禁則)・Playwright E2E 44項目成功、5テンプレ×4サイズを目視確認、deploy.json(pages: kokuchi)配置 | 公開URLとスマホ実機の保存・共有を確認、次回はキューが空なので新案3件を追加(Android から) |
