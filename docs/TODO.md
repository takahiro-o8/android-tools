# 引き継ぎ・残作業（2026-12-03）

初めに共通 [AGENTS.md](../AGENTS.md)・[BUILD.md](BUILD.md) と対象アプリのAGENTS・README・SPEC・TODO・DEVLOG・DECISIONSを読む。実機確認はオーナーが適宜行うので、個別の実機確認項目を残作業に列挙しない。複数AIが同じアプリを同時編集しない。CI検証成功後にmainへ早送りして正式Releaseを確認する。

## オーナーの最新担当指示

このチャットでは **C（Fileの残改善）→A（共通基盤の仕上げ）** のみ進める。B（Launcher個別不具合・改善）・D（G widget+ Hilt化）・E（Limitlessテスト修復）・F（Voice Memory全面標準化）は別チャット・別AIに引き継ぐ。Fは最後。個別開発のGOは担当ごとに最新指示を確認する。共通基盤の署名経路の修正のみVoice Memoryで実施したが、録音・画面・保存処理は未変更。

標準構成：Compose + Material 3、単一Activity + Navigation Compose、ViewModel + StateFlow、Hilt、コルーチン、DataStore、Room、kotlinx.serialization、OkHttp、Coil、WorkManager、Glance（G widget+は例外）。アプリは別々のリポジトリ。テーマは端末に追従。共通部品は app.simple:core 1.2.1（mavenブランチ公開済み）。独自ルールを極力廃止し、手間やリスクよりあるべき姿を優先する。

## 現在の正式版と作業中ブランチ

| アプリ | 正式版 | 作業中 | 状態 |
|---|---|---|---|
| [File](https://github.com/takahiro-o8/file) | [1.6.3](https://github.com/takahiro-o8/file/releases/tag/v1.6.3) | compose-refinements | Cの最終CI成功・main反映済み・正式ビルド中 |
| [Voice Memory](https://github.com/takahiro-o8/voice-memory) | [2.3.2](https://github.com/takahiro-o8/voice-memory/releases/tag/v2.3.2) | `fix-local-summary`・`standard` | F作業中（2026-12-03、別チャット）。端末内モデルで要約が進まない不具合の修正を先に公開し、全面書き直しを1つの版で公開 |
| [Launcher](https://github.com/takahiro-o8/launcher) | [5.0.2](https://github.com/takahiro-o8/launcher/releases/tag/v5.0.2) | — | 全面移行済み。残作業なし（2026-12-03、5.0.2で長押し不具合・新API置き換え・配置JSONテスト） |
| [G widget+](https://github.com/takahiro-o8/g-widget) | [2.5.2](https://github.com/takahiro-o8/g-widget/releases/tag/v2.5.2) | — | Hilt残改善を別担当へ |
| [Limitless](https://github.com/takahiro-o8/limitless) | [4.4.1](https://github.com/takahiro-o8/limitless/releases/tag/v4.4.1) | — | ClaudeWebSessionTestを別担当へ |

全アプリはSecrets専用共通ワークフロー0e8de2dを参照。FileとVoice Memoryの署名鍵変更・再インストールはオーナー承認済み。Fileの旧Secretは本人削除済み。共通テーマ1.2.1は全Compose採用アプリに公開済み。Voice Memoryの要約修正版2.3.2も正式公開済み。既存の公開APKやGit履歴をこの整理では変更しない。完了済みの詳細は各DEVLOG・DECISIONSとReleasesに残す。

## C：File（この担当・優先）

[作業ブランチのTODO](https://github.com/takahiro-o8/file/blob/compose-refinements/docs/TODO.md)。先行の28516312で画像・印刷・再生・資料整理の検証CI46979468023 attempt 2成功。文字表示・連続PDF・PDF編集Canvas・左右スワイプのCompose化を追加し、旧Viewを撤去。動画SurfaceViewとPDF注釈のグリッド・IME対応EditTextは既存機能のためAndroidViewのまま。起動テストも追加。

- CI47011158437は99件中98件成功。詳細CI47012278685でStartupTestの再生成時にRobolectricの共有ストレージ未登録によりEnvironment.isExternalStorageManager()で配列参照例外が発生すると特定。テスト環境にストレージを登録（d6d1bd8）、権限判定と再生成テストは維持。[CI47017754485](https://github.com/takahiro-o8/file/actions/runs/47017754485)は単体テスト・lint・署名・版数照合まで成功（app.simple.file、versionCode 24、versionName 1.6.4）。検証済みd6d1bd8をmainへ早送りし、[正式CI47026726656](https://github.com/takahiro-o8/file/actions/runs/47026726656)を起動。正式公開を確認してから文書のみの後続コミットを反映する。
- 検証済みコードをmainに早送りし、正式APKの署名・アプリID・版数を照合。文書のみのskip ciコミットを先端にすると公開CIが起動しないため、検証済みコードのコミットで公開を起動し、正式公開後に記録を反映する。
- 完了後はFileのTODOから済んだ項目を除き、DEVLOG・共通表を更新。Cは正式公開まで未完了。

## A：共通基盤の仕上げ（この担当）

- A01：Voice MemoryのローカルAPK署名経路。版数基準値の直読を修正し、共通採番・署名前後のAPK照合を実装。テスト鍵・架空APK・オフラインGitHub CLIで旧版拒否、実署名・証明書照合・一時領域削除を確認（[CI47011976323](https://github.com/takahiro-o8/voice-memory/actions/runs/47011976323)成功）。main b69e0e0に反映済み。正式ローカルAPKとblob、workflow_dispatchは用意できず、本番のローカル経路公開は未実施。通常署名CIは2.3.2で成功済み。新しい正式APKは公開していない。
- A02：Voice Memory旧Secret VOICE_MEMORY_SIGNING_PASSWORDは不要。オーナーが削除できる。新Secretsは保持。
- A03：mainへの未反映コミットが0のブランチを照合した。削除候補：file/signing-unification、android-tools/signing-unification・signing-cleanup・theme-contrast、launcher/compose-home・compose-datastore・fix-home-start・theme-contrast、voice-memory/signing-unification・sign-local-validation、limitless/theme-contrast、g-widget/theme-contrast。接続ツールにブランチ削除操作がないので未削除。削除直前に再照合する。全main、android-tools/maven、file/compose-refinementsは保持。
- A04：Launcherの起動テストは5.0.1で公開済み。File起動・再生成・外部ビューアー起動の回帰テスト追加、上記Cの最終CI成功・main反映済み。共通AGENTS.mdにJVM起動回帰テストを標準化。G widget+・Limitless・Voice Memoryの起動テストは各別担当が実装する。
- A05：この引き継ぎを最新状況に整理済み。File公開後に最終更新する。

## 別担当への引き継ぎ（この担当では個別実装しない）

### B：Launcher
済み（2026-12-03、[5.0.2](https://github.com/takahiro-o8/launcher/releases/tag/v5.0.2)）。アイコン長押しと背景メニューの同時発火を修正（押した所に部品があればページのメニューを出さない`Edits.onItem`）、BasicTextField・Sliderのstate API化、`enableEdgeToEdge`への置き換え、配置JSONの保存・読み込みテスト（Robolectric）。Launcherの`docs/TODO.md`の残作業はなし。WallpaperServiceのCanvas、他社ウィジェットのAndroidView、QUERY_ALL_PACKAGESは既存の判断どおり維持。

### D：G widget+
[TODO](https://github.com/takahiro-o8/g-widget/blob/main/docs/TODO.md)。Store・Cache・Net・AutoRefresh・RefreshEngine・Refresher・Progress・Slices・ImagesをHiltの状態・I/Oクラスにする。WidgetProvider/WorkerのDI、本体約200・テスト約80か所を移行。計算のみobjectは維持。RemoteViewsのまま（ADR-0042、Glanceではライト/ダークの画像組を渡せない）。起動回帰テストも整備。

### E：Limitless
[TODO](https://github.com/takahiro-o8/limitless/blob/main/docs/TODO.md)。RobolectricでCookieの削除を確認できないため一時除外したClaudeWebSessionTestの原因調査・修復・再有効化。起動回帰テストも整備。

### F：Voice Memory（最後）
**作業中（2026-12-03・GO受領「ボイスメモリー一度に全部やろう。なおあるべき姿に変えるところは全部直して」「内部モデルに切り替えても進まない件も直して」）。不具合修正は`fix-local-summary`、全面書き直しは`standard`。**
[TODO](https://github.com/takahiro-o8/voice-memory/blob/main/docs/TODO.md)。準備調査済み、個別コード未着手。4 Activityを単一Activity＋Navigation Compose、Compose/Material3、ViewModel/StateFlow、Hilt、コルーチン、DataStore（既存キー・型・同期スナップショット）、memory.db v6とfeatures.db v2の別DBのままRoom追加型移行。原音・元の文字起こし・要約・暗号化.vmemバックアップ形式・通知・明示的停止・外部送信制約を維持。通常CIとローカル署名の両方を維持。既存テスト、追加の起動回帰・移行互換テスト、共通部品・依存管理・文書の標準化、[旧Issue #1](https://github.com/takahiro-o8/voice-memory/issues/1)の現状照合。外部モデルを必要とする3組のローカル検証も維持。DB・録音を破壊的に作り直さない。

## 各アプリの移行で毎回やること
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

- Voice Memory旧Secretの削除が未確認。新しい2つのSecretsは変更しない。必要ならGitHubのブランチ画面で上記削除候補を再確認して削除。
- 新署名版のVoice Memoryをまだ入れていなければ、最新の暗号化.vmemをアプリ外に保管してから旧版を削除し、2.3.2を入れて復元する。既に新署名2.3.1を利用しているなら2.3.2は上書き更新できる。
