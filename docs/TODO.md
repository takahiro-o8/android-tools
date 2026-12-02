# 引き継ぎメモ・残作業（2026-12-02 時点）

新しいチャット・別のAIはこのファイルから再開する。まず`AGENTS.md`（共通ルール）と`docs/BUILD.md`（ビルドの仕組み・ローカルでのビルド手順）を読む。

## 何をしているか
オーナーの指示（2026-12-02）：「外部ライブラリは使ってよい。独自ルールは極力廃止し、手間やリスクよりあるべき姿を優先」「全アプリをComposeで書き直す」「リポジトリは統合せずアプリごとに分ける」「テーマ設定は持たず端末に合わせる」。実機確認はオーナーが適宜行うため、残作業・TODOには個別の実機確認を列挙しない。
この計画（下の残作業）への着手のGOは受けている（2026-12-02「つづけて。ただしボイスメモリーは最後」）。各アプリ1本ずつ、作業用ブランチで進め、ブランチの検証ビルドが通ってからmainへ早送りで反映する（mainへのPushで正式版が公開される）。

標準構成（`AGENTS.md`の「実装」）：Compose + Material 3、単一Activity + Navigation Compose、ViewModel + StateFlow、Hilt、コルーチン、DataStore（設定）、Room（構造のあるデータ）、kotlinx.serialization、OkHttp、Coil、WorkManager、Glance（自作ウィジェット）、共通部品ライブラリ`app.simple:core`。

## 進み具合

| アプリ | 最新版 | 作業中ブランチ | 状態 | 共通ワークフローの参照 |
|---|---|---|---|---|
| G widget+ | 2.5.1 | `theme-contrast` | 移行済み（Room・DataStore・Hilt・コルーチン）。ウィジェットはADR-0042でRemoteViewsのまま（Glanceにしない）。残りはobjectのHilt化 | 8cd0c66 |
| File | 1.6.2 | `signing-unification` | 移行済み（Compose・単一Activity・Hilt・DataStore・コルーチン）。LinkAutoDLはFileに統合済み（旧リポジトリ削除済み）。拡大画像・連続PDF・編集キャンバスはAndroidView埋め込み（Compose化は file の TODO） | 1dae32d |
| Voice Memory | 2.3.1 | `signing-unification` | 新署名公開済み・要約切替修正検証中、全面標準化は未着手 | 4b07328 |
| Limitless | 4.4.0 | `theme-contrast` | 移行済み（画面・編集画面Compose・ウィジェットGlance・Hilt・DataStore・コルーチン。Material Viewsなし） | a5479e1 |
| Launcher | 4.9.0 | `compose-home` | 第1段（4.5.0）・第2段（4.6.0）済み。第3段：試作のホーム（4.7.0追加、4.7.1で設定の「試作のホームを使う」で切り替え、4.8.0で長押しの移動・削除・フォルダ作成・アプリのメニュー、4.9.0でウィジェット操作：サイズ変更の枠・透過・一覧から置く・スタック/混在フォルダ・アプリからの「ホーム画面に追加」・掃除）。**作業中（2026-12-02夜〜）：完成（第3段の4・第3段の5の旧ホーム削除・第4段のDataStore）、ブランチ`compose-home`、5.0.0予定**（launcher の docs/TODO.md、オーナー「削除まで全部進める」） | 0448237 |

共通基盤：最新コミット`b70cbcc`以降。共通部品ライブラリは1.2.1（`library/`、`maven`ブランチで公開）。

## A→ダークモード修正→C→Fの着手記録（2026-12-03）
- A：File 1.6.2（app.simple.file、versionCode 22）、Voice Memory 2.3.1（jp.local.voicememorylab、versionCode 100027）の新固定署名による正式APK公開・CI成功。File旧鍵をmainから削除（3004dc3）、旧Secret FILE_SIGNING_PASSWORDはオーナー削除済み。Voice Memory旧鍵は作業ブランチから削除済み、正式版の旧Secretはオーナーが削除可能。Git履歴は維持。
- 共通基盤のSecrets専用ワークフロー・新規鍵生成・テンプレート・回帰テストをmainへ反映（113faf3）。Fileの[新共通ワークフロー検証](https://github.com/takahiro-o8/file/actions/runs/46969307861)成功。Voice Memoryは同じ固定参照に変更し再検証する。旧bootstrap/導出スクリプトの現行参照がないことを確認し、`signing-cleanup`で削除、[回帰テスト46975602078](https://github.com/takahiro-o8/android-tools/actions/runs/46975602078)成功後mainへ反映（db6bc94）。過去の固定SHAとGit履歴は維持。
- C・Fは未着手。ダークモード修正版の公開を先行し、Voice Memoryの要約切替不具合は独立した修正として優先対応する。全作業の最新CI・ブランチを再確認してからmainへの反映を行う。Launcherは別の開発者のcompose-home作業中のため、テーマ参照更新を含め同時に編集しない。

## 追加不具合（2026-12-03・修正GO受領、作業中）
- File・共通基盤のダークモード：共通AppThemeの既定LocalContentColorを修正し、共通部品1.2.1をmain/mavenに公開（[CI](https://github.com/takahiro-o8/android-tools/actions/runs/46972562584)成功）。Launcherの壁紙透過は保持。Fileの一覧・ビューアー・PDF編集の個別配色・検索強調・回帰テストを実装（46b6350）、1.2.1を適用（71d3816）、[最新検証CI](https://github.com/takahiro-o8/file/actions/runs/46972914204)を確認（個別修正のCI46972380758は成功）。成功後mainへ反映して正式公開。Limitless・G widget+は作業競合なし、`theme-contrast`で共通部品1.2.1と共通署名ワークフロー（0e8de2d）を適用済み。[Limitless検証](https://github.com/takahiro-o8/limitless/actions/runs/46975339354)・[G widget+検証](https://github.com/takahiro-o8/g-widget/actions/runs/46975366854)が成功後mainへ反映。Launcherは`compose-datastore`作業中なので変更しない。
- Voice Memory：端末内モデルを指定してもAPIキーが残っている限りGeminiに固定される問題を修正。要約方式の明示設定、端末内指定再要約予約を優先、切替時のキュー再開、要約送信直前のモード確認、テストを実装（b92c2f4）。[初回検証](https://github.com/takahiro-o8/voice-memory/actions/runs/46971884669)は2.3.1の並行公開とversionCodeが競合して停止。新共通署名ワークフローを固定参照した3bc5c5fで[再検証46973209200](https://github.com/takahiro-o8/voice-memory/actions/runs/46973209200)成功、mainへ早送り済み。[正式CI46975039697](https://github.com/takahiro-o8/voice-memory/actions/runs/46975039697)で2.3.2を公開中（検証済みversionCode 100028）。正式Release実体の確認が残る。原音・文字・要約は保持。正式修正版公開までは旧アプリを残し、必要に応じて最新.vmemバックアップを取り直す。

## 残作業（この順に）

### 1. Launcher：Composeで書き直し（作業中、ブランチ`compose-home`）
ホームアプリ（約11,400行）。落ちると電話が使えないので最も慎重に。段の分け方・進み具合は launcher の`docs/TODO.md`、判断は ADR-0058・0059。第1段（4.5.0）・第2段（4.6.0）は済み。第3段の1〜3（4.7.0〜4.9.0）で試作のホーム（設定の「試作のホームを使う」で切り替え）と長押しの操作・ウィジェット操作まで済み。残りは第3段の4（フォルダの中の並べ替えと名前、ショートカットをメニューからドラッグ、よける動きの見本、アニメーション、初回起動、回転の制御）・第3段の5（オーナーの確認後に旧ホーム削除）と設定のDataStore化（第4段）。試作は配置を保存し、今のホームは戻ったときに読み直す（試作がオンの間は今のホームの入口が無効）。他社ウィジェットの表示（`AppWidgetHostView`）は`AndroidView`で埋め込む。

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
