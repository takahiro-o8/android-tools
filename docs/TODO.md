# 引き継ぎ・残作業（2026-12-03）

初めに共通 [AGENTS.md](../AGENTS.md)・[BUILD.md](BUILD.md) と対象アプリのAGENTS・README・SPEC・TODO・DEVLOG・DECISIONSを読む。実機確認はオーナーが適宜行うので、個別の実機確認項目を残作業に列挙しない。複数AIが同じアプリを同時編集しない。CI検証成功後にmainへ早送りして正式Releaseを確認する。

## オーナーの最新担当指示

2026-12-03 最新指示「EとDの開発開始して」により、E・Dの個別開発を開始する。作業ブランチは Limitless `fix-session-tests`、G widget+ `hilt-migration`。以下は以前の担当分けの記録。

このチャットでは **C（Fileの残改善）→A（共通基盤の仕上げ）** のみ進める。B（Launcher個別不具合・改善）・D（G widget+ Hilt化）・E（Limitlessテスト修復）・F（Voice Memory全面標準化）は別チャット・別AIに引き継ぐ。Fは最後。個別開発のGOは担当ごとに最新指示を確認する。共通基盤の署名経路の修正のみVoice Memoryで実施したが、録音・画面・保存処理は未変更。

標準構成：Compose + Material 3、単一Activity + Navigation Compose、ViewModel + StateFlow、Hilt、コルーチン、DataStore、Room、kotlinx.serialization、OkHttp、Coil、WorkManager、Glance（G widget+は例外）。アプリは別々のリポジトリ。テーマは端末に追従。共通部品は app.simple:core 1.2.1（mavenブランチ公開済み）。独自ルールを極力廃止し、手間やリスクよりあるべき姿を優先する。

## 現在の正式版と作業中ブランチ

| アプリ | 正式版 | 作業中 | 状態 |
|---|---|---|---|
| [File](https://github.com/takahiro-o8/file) | [1.6.4](https://github.com/takahiro-o8/file/releases/tag/v1.6.4) | — | C完了（正式公開・文書統合済み） |
| [Voice Memory](https://github.com/takahiro-o8/voice-memory) | [3.0.0](https://github.com/takahiro-o8/voice-memory/releases/tag/v3.0.0) | — | 標準構成へ全面書き直し済み（2026-12-03）。残りは object の Hilt 化と保存 JSON の kotlinx.serialization 化（voice-memory の TODO） |
| [Launcher](https://github.com/takahiro-o8/launcher) | [5.0.2](https://github.com/takahiro-o8/launcher/releases/tag/v5.0.2) | — | 全面移行済み。残作業なし（2026-12-03、5.0.2で長押し不具合・新API置き換え・配置JSONテスト） |
| [G widget+](https://github.com/takahiro-o8/g-widget) | [2.5.2](https://github.com/takahiro-o8/g-widget/releases/tag/v2.5.2) | hilt-migration | D最終検証CI47108787289成功、2008596をmainへ早送り。正式CI47111854364実行中、公開・文書統合未確認 |
| [Limitless](https://github.com/takahiro-o8/limitless) | [4.4.2](https://github.com/takahiro-o8/limitless/releases/tag/v4.4.2) | auth-ux-overhaul | 2026-12-03 GO着手：Gemini(G1+G2)・Antigravity(A1+A2)・Muse認証改善と全サービス接続画面・説明の全面改修 |

全アプリはSecrets専用共通ワークフロー0e8de2dを参照。FileとVoice Memoryの署名鍵変更・再インストールはオーナー承認済み。Fileの旧Secretは本人削除済み。共通テーマ1.2.1は全Compose採用アプリに公開済み。Voice Memoryの要約修正版2.3.2も正式公開済み。既存の公開APKやGit履歴をこの整理では変更しない。完了済みの詳細は各DEVLOG・DECISIONSとReleasesに残す。

## C：File（完了）

2026-12-03、[1.6.4](https://github.com/takahiro-o8/file/releases/tag/v1.6.4)正式公開。検証CI47017754485・[正式CI47026726656](https://github.com/takahiro-o8/file/actions/runs/47026726656)成功。app.simple.file、versionCode 24、固定署名維持。画像・文字・連続PDF・編集キャンバス・左右スワイプのCompose化、印刷・再生のコルーチン化、起動回帰テスト、資料整理完了。IME対応EditTextと動画SurfaceViewは機能維持のため残す。文書のみの後続コミットもmainへ早送り済み（bb0fc7a）。詳細はFileのDEVLOG・DECISIONS。残作業なし。

## A：共通基盤の仕上げ（この担当）

- A01：Voice MemoryのローカルAPK署名経路。版数基準値の直読を修正し、共通採番・署名前後のAPK照合を実装。テスト鍵・架空APK・オフラインGitHub CLIで旧版拒否、実署名・証明書照合・一時領域削除を確認（[CI47011976323](https://github.com/takahiro-o8/voice-memory/actions/runs/47011976323)成功）。main b69e0e0に反映済み。正式ローカルAPKとblob、workflow_dispatchは用意できず、本番のローカル経路公開は未実施。通常署名CIは2.3.2で成功済み。新しい正式APKは公開していない。
- A02：Voice Memory旧Secret VOICE_MEMORY_SIGNING_PASSWORDは不要。オーナーが削除できる。新Secretsは保持。
- A03：2026-12-03 13時台にmainへの未反映コミットがないことを再照合。削除候補：file/compose-refinements・signing-unification、android-tools/signing-cleanup・signing-unification・theme-contrast、launcher/compose-datastore・compose-home・finish-rest・fix-home-start・theme-contrast、voice-memory/fix-local-summary・sign-local-validation・signing-unification・standard、limitless/theme-contrast、g-widget/theme-contrast。接続ツールに削除操作がなく未削除。別担当の作業再開の可能性もあるため削除直前に再照合し、全main・android-tools/mavenは保持。
- A04：Launcher・Fileの起動回帰テストは正式公開済み（File 1.6.4）。共通AGENTS.mdにJVM起動回帰テストを標準化。Voice Memory 3.0.0も別担当が起動テストを整備済み。Limitless 4.4.2の起動回帰テストも正式公開済み。G widget+は検証中。
- A05：File正式公開後の引き継ぎ・共通表更新済み。C/Aの実装・通常CI・文書整理は完了。残るのはA01の本番ローカル経路未検証とA02/A03の本人操作。

## 別担当への引き継ぎ（この担当では個別実装しない）

### B：Launcher
済み（2026-12-03、[5.0.2](https://github.com/takahiro-o8/launcher/releases/tag/v5.0.2)）。アイコン長押しと背景メニューの同時発火を修正（押した所に部品があればページのメニューを出さない`Edits.onItem`）、BasicTextField・Sliderのstate API化、`enableEdgeToEdge`への置き換え、配置JSONの保存・読み込みテスト（Robolectric）。Launcherの`docs/TODO.md`の残作業はなし。WallpaperServiceのCanvas、他社ウィジェットのAndroidView、QUERY_ALL_PACKAGESは既存の判断どおり維持。

### D：G widget+
[TODO](https://github.com/takahiro-o8/g-widget/blob/main/docs/TODO.md)。Store・Cache・Net・AutoRefresh・RefreshEngine・Refresher・Progress・Slices・ImagesをHiltの状態・I/Oクラスにする。WidgetProvider/WorkerのDI、本体約200・テスト約80か所を移行。計算のみobjectは維持。RemoteViewsのまま（ADR-0042、Glanceではライト/ダークの画像組を渡せない）。起動回帰テストも整備。

### E：Limitless
完了（2026-12-03、[4.4.2](https://github.com/takahiro-o8/limitless/releases/tag/v4.4.2)）。Cookie削除手順のJVM回帰テスト3件、起動・再生成・ウィジェット経由起動の回帰テスト、テスト変更時のCI起動を整備。検証CI47098327813・正式CI47107969279成功。文書もmainへ統合済み。旧Robolectricで実際のCookie削除が再現できない原因は未特定、実機での削除挙動は未確認。

### F：Voice Memory
済み（2026-12-03）。2.3.3 で端末内モデルの要約が閲覧中に止まる不具合を修正、[3.0.0](https://github.com/takahiro-o8/voice-memory/releases/tag/v3.0.0) で標準構成に全面書き直し（Compose・単一Activity・Navigation・ViewModel・Hilt・DataStore・Room・コルーチン・WorkManager・OkHttp・共通部品1.2.1・R8・起動テスト・DB移行テスト）。残り（object の Hilt 化、DB/バックアップ内 JSON の kotlinx.serialization 化）は voice-memory の`docs/TODO.md`。設定の写し（store/Stores・SnapshotPrefs）は Launcher と同じものなので、共通部品ライブラリへ移す候補。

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
