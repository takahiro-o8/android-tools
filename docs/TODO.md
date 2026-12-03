# 引き継ぎメモ・残作業（2026-12-03 時点）

新しいチャット・別のAIはこのファイルから再開する。まず`AGENTS.md`（共通ルール）と`docs/BUILD.md`（ビルドの仕組み・ローカルでのビルド手順）を読む。

## 何をしているか
オーナーの指示（2026-12-02）：「外部ライブラリは使ってよい。独自ルールは極力廃止し、手間やリスクよりあるべき姿を優先」「全アプリをComposeで書き直す」「リポジトリは統合せずアプリごとに分ける」「テーマ設定は持たず端末に合わせる」。実機確認はオーナーが適宜行うため、残作業・TODOには個別の実機確認を列挙しない。
この計画（下の残作業）への着手のGOは受けている（2026-12-02「つづけて。ただしボイスメモリーは最後」）。各アプリ1本ずつ、作業用ブランチで進め、ブランチの検証ビルドが通ってからmainへ早送りで反映する（mainへのPushで正式版が公開される）。

標準構成（`AGENTS.md`の「実装」）：Compose + Material 3、単一Activity + Navigation Compose、ViewModel + StateFlow、Hilt、コルーチン、DataStore（設定）、Room（構造のあるデータ）、kotlinx.serialization、OkHttp、Coil、WorkManager、Glance（自作ウィジェット）、共通部品ライブラリ`app.simple:core`。

## 担当範囲（2026-12-03・最新オーナー指示）
- このチャットでは前回の推奨順序の2・3のみ：C（Fileの残改善）→A（共通基盤の仕上げ）。Fileの`compose-refinements`を引き継ぎ、検証・公開まで進める。Aは署名経路の検証、完了済みブランチの安全な整理、起動回帰テストの整備方針、TODO更新。旧Secret削除はオーナー操作。
- B（Launcher個別不具合・改善）、D（G widget+ Hilt化）、E（Limitlessテスト修復）、F（Voice Memory全面標準化）は別チャット・別AIへ引き継ぐ。このチャットでは個別開発をしない。各アプリのTODO・DEVLOG・DECISIONSを起点に再開する。Voice Memoryは最後。共通基盤の仕上げに必要な最小限の検証はAの範囲。
- File 1.6.3のダークモード修正版は正式CI46979087193成功・公開済み。Cの28516312は版数23が1.6.3と競合したため再検証（attempt 2）し成功。残存ビュー移行・起動テストを37b6ab2まで実装し、[最終CI47011158437](https://github.com/takahiro-o8/file/actions/runs/47011158437)で検証する。

## A：共通基盤の仕上げ
- A01：Voice Memoryのローカル署名は新Secrets方式・証明書照合をコード上で確認。旧version.propertiesの固定値を使っていたため、最新公開済みAPKから共通採番する修正と、テスト鍵・架空APK・オフラインのGitHub CLIで検証するCIを `sign-local-validation` の7c2bcd2に追加。[検証CI47011578820](https://github.com/takahiro-o8/voice-memory/actions/runs/47011578820)。この枝は署名のみ。Fの個別開発は引き継ぐ。正式なローカルビルドAPKとblob・workflow_dispatchが用意できないため本番経路の実行は未実施。
- A02：Voice Memoryの旧Secretは本人が削除する。新Secretsは維持。
- A03：mainとの差分で未反映コミット0を確認した削除候補（2026-12-03時点）：file/signing-unification、android-tools/signing-unification・signing-cleanup・theme-contrast、launcher/compose-home・compose-datastore・fix-home-start・theme-contrast、voice-memory/signing-unification、limitless/theme-contrast、g-widget/theme-contrast。削除権限を持つ操作が接続ツールにないため削除未実施。削除直前に各ブランチ先端の再確認が必要。現行作業中のfile/compose-refinements、voice-memory/sign-local-validation、android-tools/maven・全mainは保持。
- A04：Launcherの起動回帰テストは公開済み。Fileに通常起動・再生成・外部ビューアー起動を追加（37b6ab2）、検証中。共通AGENTS.mdに起動回帰テストを標準化。G widget+、Limitless、Voice Memoryの起動テスト実装は各個別担当に引き継ぐ（別チャットに競合させない）。
- A05：共通TODOの最新進捗と担当範囲を整理。Fileの正式公開とA01のテスト結果に合わせて最終更新する。

## 進み具合

| アプリ | 最新版 | 作業中ブランチ | 状態 | 共通ワークフローの参照 |
|---|---|---|---|---|
| G widget+ | 2.5.2 | — | 移行済み（Room・DataStore・Hilt・コルーチン）。ウィジェットはADR-0042でRemoteViewsのまま（Glanceにしない）。残りはobjectのHilt化 | 0e8de2d |
| File | 1.6.3 | `compose-refinements` | 移行済み（Compose・単一Activity・Hilt・DataStore・コルーチン）。LinkAutoDLはFileに統合済み（旧リポジトリ削除済み）。拡大画像・連続PDF・編集キャンバスはAndroidView埋め込み（Compose化は file の TODO） | 0e8de2d |
| Voice Memory | 2.3.2 | — | 新署名・要約切替修正版公開済み、全面標準化は未着手 | 0e8de2d |
| Limitless | 4.4.1 | — | 移行済み（画面・編集画面Compose・ウィジェットGlance・Hilt・DataStore・コルーチン。Material Viewsなし） | 0e8de2d |
| Launcher | 5.0.1 | — | 移行済み（5.0.0で完成：ホーム本体をCompose（旧ホームのビューは削除、入口は`HomeActivity`1つ）、設定をDataStore、Hilt・コルーチン。他社ウィジェットは`AndroidView`、動く壁紙はCanvasのまま）。オーナー指示で試作の実機確認前に置き換え。戻すときは4.9.0のAPK（先に設定ファイルを書き出す）。共通部品1.2.1適用済み。5.0.0は起動時に必ず落ちる不具合があり5.0.1で修正（起動テストをRobolectricで追加） | 0e8de2d |

共通基盤：最新コミット`b70cbcc`以降。共通部品ライブラリは1.2.1（`library/`、`maven`ブランチで公開）。

## A→ダークモード修正→C→Fの着手記録（2026-12-03）
- A：File 1.6.2（app.simple.file、versionCode 22）、Voice Memory 2.3.1（jp.local.voicememorylab、versionCode 100027）の新固定署名による正式APK公開・CI成功。File旧鍵をmainから削除（3004dc3）、旧Secret FILE_SIGNING_PASSWORDはオーナー削除済み。Voice Memory旧鍵はmainから削除済み、正式版の旧Secretはオーナーが削除可能。Git履歴は維持。
- 共通基盤のSecrets専用ワークフロー・新規鍵生成・テンプレート・回帰テストをmainへ反映（113faf3）。Fileの[新共通ワークフロー検証](https://github.com/takahiro-o8/file/actions/runs/46969307861)成功。Voice Memoryも同じ固定参照で2.3.2の検証・公開に成功。旧bootstrap/導出スクリプトの現行参照がないことを確認し、`signing-cleanup`で削除、[回帰テスト46975602078](https://github.com/takahiro-o8/android-tools/actions/runs/46975602078)成功後mainへ反映（db6bc94）。過去の固定SHAとGit履歴は維持。
- Cは `compose-refinements` で着手（先行のダークモード公開と分離）、FはC完了後。Voice MemoryのTODOに現行4画面・memory.db v6/features.db v2・暗号化バックアップ互換と移行手順の着手前調査を追記（ソース未変更）。Cでは印刷・再生のコルーチン化、画像Compose化、資料整理を実装済み（`compose-refinements`、PDF印刷CI46976960664成功、画像初回CI46978264727はJVM setter名衝突で失敗→28516312で修正、[最新検証46979468023](https://github.com/takahiro-o8/file/actions/runs/46979468023)実行中）。連続PDF・PDF編集キャンバス・文字表示・残存SwipeFrameの移行は未完了。ダークモード修正版の公開を先行し、Voice Memoryの要約切替不具合は独立した修正として優先対応する。全作業の最新CI・ブランチを再確認してからmainへの反映を行う。Launcherは5.0.0完成・main未反映コミットなしを確認したので、`theme-contrast`で共通部品更新を開始。

## 追加不具合（2026-12-03・正式公開済み）
- File・共通基盤のダークモード：共通AppThemeの既定LocalContentColorを修正し、共通部品1.2.1をmain/mavenに公開（[CI](https://github.com/takahiro-o8/android-tools/actions/runs/46972562584)成功）。Launcherの壁紙透過は保持。Fileの一覧・ビューアー・PDF編集の個別配色・検索強調・回帰テストを実装（46b6350）、1.2.1を適用（71d3816）、[最新検証CI](https://github.com/takahiro-o8/file/actions/runs/46972914204)成功、main反映済み。文書コミットのskip ciで公開未起動のため、旧IDの設定削除とテスト変更時のCI起動を追加したbc45e80の[検証CI](https://github.com/takahiro-o8/file/actions/runs/46976631054)成功、mainへ早送り済み。[正式CI46979087193](https://github.com/takahiro-o8/file/actions/runs/46979087193)成功、1.6.3正式公開済み。Limitless・G widget+は作業競合なし、`theme-contrast`で共通部品1.2.1と共通署名ワークフロー（0e8de2d）を適用済み。[Limitless検証](https://github.com/takahiro-o8/limitless/actions/runs/46975339354)・[G widget+検証](https://github.com/takahiro-o8/g-widget/actions/runs/46975366854)は成功、main反映済み。G widget+は[2.5.2](https://github.com/takahiro-o8/g-widget/releases/tag/v2.5.2)を正式公開済み（CI46977033731）。Limitlessも[4.4.1正式公開](https://github.com/takahiro-o8/limitless/releases/tag/v4.4.1)・[正式CI](https://github.com/takahiro-o8/limitless/actions/runs/46977643547)成功。Launcherの先行作業が完了したので、共通部品・共通ワークフローを `theme-contrast` のaee71e4で更新、[検証CI46979021963](https://github.com/takahiro-o8/launcher/actions/runs/46979021963)成功、5.0.1で正式公開済み。
- Voice Memory：端末内モデルを指定してもAPIキーが残っている限りGeminiに固定される問題を修正。要約方式の明示設定、端末内指定再要約予約を優先、切替時のキュー再開、要約送信直前のモード確認、テストを実装（b92c2f4）。[初回検証](https://github.com/takahiro-o8/voice-memory/actions/runs/46971884669)は2.3.1の並行公開とversionCodeが競合して停止。新共通署名ワークフローを固定参照した3bc5c5fで[再検証46973209200](https://github.com/takahiro-o8/voice-memory/actions/runs/46973209200)成功、mainへ早送り済み。[正式CI46975039697](https://github.com/takahiro-o8/voice-memory/actions/runs/46975039697)で2.3.2を公開中（検証済みversionCode 100028）。正式CI成功、[2.3.2公開](https://github.com/takahiro-o8/voice-memory/releases/tag/v2.3.2)・APK実体確認済み。原音・文字・要約は保持。旧版から新署名へ移行する場合は最新.vmemを保存して再インストール・復元する。

## Launcher 5.0.0 のホームが起動しない不具合（2026-12-03・済み）
- 原因: `HomeModel` の init が後ろで宣言した `preview` を初期化前に触り、起動のたびに NullPointerException。[5.0.1](https://github.com/takahiro-o8/launcher/releases/tag/v5.0.1)で修正し、共通部品1.2.1の適用（`theme-contrast`）と一緒に公開。起動の回帰テスト（Robolectric、`StartupTest`）を追加。各アプリでも同様の起動テストを足すと、起動時の落ちを公開前に止められる

## Launcher の不具合（2026-12-03・オーナー報告、修正はGO待ち）
- アイコンを長押しすると、何もない所を長押ししたときのメニューも出る。原因の見立てと直し方は launcher の`docs/TODO.md`

## 残作業（この順に）

### 1. Launcher：済み（5.0.0、2026-12-02）
Compose・DataStore・Hiltへの移行は完了（launcher の`docs/DEVLOG.md`、ADR-0058〜0060）。残りは小さな新APIへの置き換えだけ（launcher の`docs/TODO.md`）。

### 2. G widget+ の残り（急がない）
`Store`・`Cache`・`Net`などの状態や入出力を持つ`object`を、Hiltで受け渡すクラスに（呼び出しは約300か所。進め方は g-widget の`docs/TODO.md`）。Glance化は検証の結果見送り（ADR-0042：値表示のライト用・ダーク用の画像の組をGlanceで渡せない）。自動更新の記録のDataStore化は2.5.1で済み。

### 3. Voice Memory：Composeで書き直し（オーナー指示で最後）
録音・文字起こし・要約を端末内で行う（約9,400行）。録音データとSQLiteのDBの引き継ぎが最重要（原音を上書きしない、DBは追加型で移行、旧録音と訂正前の全文を保持）。DBはRoomへ移すが、既存の表をそのまま読めるように移行を書く。利用者との約束（外部送信なし・録音中の通知など）は`AGENTS.md`と`docs/SPEC.md`。ビルドは2通り（`build.yml`と、開発環境でビルドしたAPKを署名する`sign-local.yml`）。

### 各アプリの移行で毎回やること
- File 1.6.0・Limitless 4.2.0/4.3.0 の進め方が手本（ウィジェットのGlance化はLimitlessの`docs/DECISIONS.md`。Glanceは入れ子10段まで）：外から開かれる入口は`activity-alias`で名前を保つ、SharedPreferencesは`SharedPreferencesMigration`で同じキーのままDataStoreへ、画面を直接触るRobolectricテストはViewModelのテストへ置き換え（`SavedStateHandle(route = …)`は`navigation-testing`）、手作りのビューはまず`AndroidView`
- `.github/workflows/build.yml`：トリガーを`branches: ['**', '!dependabot/**']`、`permissions`に`id-token: write`、`uses:`を最新の共通基盤のSHAに（`tools-ref`は不要）
- `.github/dependabot.yml`と`.github/workflows/dependencies.yml`（`templates/`から）
- Kotlinの版はComposeのプラグイン2.4.21で決める。compileSdkは37.2（Compose BOM 2026.11のため）
- 共通部品：`CrashLog.install`、`AppTheme`、設定画面に`CrashLogSection`。アプリ内のテーマ設定は廃止
- 配布版はR8で縮小。`getIdentifier`など名前で探すリソースは縮小で消えるので`res/raw/keep.xml`で残し、配布版APKで残っているか確かめる（Limitlessで発生）。lintと単体テストが通ること（ローカルで`gradle :app:testDebugUnitTest :app:lintRelease :app:assembleRelease`）
- 資料の基本セット（`AGENTS.md`の「資料の基本セット」）にそろえ、`DEVLOG.md`に記録。この表も更新する

## 作業環境の注意
- `gh api`でActionsの実行結果・Releasesは読める。ブランチの検証ビルドの結果も同じく確認できる
- ローカルビルド：`bash scripts/setup-local-build.sh`（`docs/BUILD.md`の「ローカルでのビルド」）。Gradle 9.9.x と Android SDK 37.2 を入れ、Maven Centralの429はGoogleのミラーで回避、`LC_ALL=C.UTF-8`、メモリ不足なら`--no-daemon --max-workers=2`
- 最新の安定版の確認は Google Maven と Maven Central の`maven-metadata.xml`を読む

## オーナーにお願いすること
- Voice Memoryの旧Secret `VOICE_MEMORY_SIGNING_PASSWORD` は新署名2.3.1の公開成功により不要。オーナーが削除可能。新しい2つのSecretsは維持する。旧アプリのアンインストールは要約修正版公開後を推奨（最新バックアップを保存してから）。
