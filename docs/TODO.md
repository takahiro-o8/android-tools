# 引き継ぎ・残作業（2026-12-03）

初めに共通 [AGENTS.md](../AGENTS.md)・[BUILD.md](BUILD.md) と対象アプリのAGENTS・README・SPEC・TODO・DEVLOG・DECISIONSを読む。実機確認はオーナーが適宜行うので、個別の実機確認項目を残作業に列挙しない。複数AIが同じアプリを同時編集しない。原則main直接開発・通常Pushは検証のみ・完成時に明示的に公開要求（AGENTS.md・BUILD.md）。

## オーナーの最新担当指示

2026-12-03 最新指示：個人開発で同じアプリの同時改修をしないため、原則main一本へ移行する。E・Dは完了。Limitlessの進行中 `auth-ux-overhaul` は担当AIが完了させ、統合前または次の着手前に新しいビルド方式へ移行する（他AIのコードは編集しない）。共通基盤の公開条件変更をFile・Launcher・Voice Memory・G widget+のmainに適用済み。以下は以前の担当分けの記録。

このチャットでは **C（Fileの残改善）→A（共通基盤の仕上げ）** のみ進める。B（Launcher個別不具合・改善）・D（G widget+ Hilt化）・E（Limitlessテスト修復）・F（Voice Memory全面標準化）は別チャット・別AIに引き継ぐ。Fは最後。個別開発のGOは担当ごとに最新指示を確認する。共通基盤の署名経路の修正のみVoice Memoryで実施したが、録音・画面・保存処理は未変更。

標準構成：Compose + Material 3、単一Activity + Navigation Compose、ViewModel + StateFlow、Hilt、コルーチン、DataStore、Room、kotlinx.serialization、OkHttp、Coil、WorkManager、Glance（G widget+は例外）。アプリは別々のリポジトリ。テーマは端末に追従。共通部品は app.simple:core 1.2.1（mavenブランチ公開済み）。独自ルールを極力廃止し、手間やリスクよりあるべき姿を優先する。

## 現在の正式版と作業中ブランチ

| アプリ | 正式版 | 作業中 | 状態 |
|---|---|---|---|
| [File](https://github.com/takahiro-o8/file) | [1.6.4](https://github.com/takahiro-o8/file/releases/tag/v1.6.4) | — | C完了（正式公開・文書統合済み） |
| [Voice Memory](https://github.com/takahiro-o8/voice-memory) | [3.0.1](https://github.com/takahiro-o8/voice-memory/releases/tag/v3.0.1) | — | 標準構成へ全面書き直し済み（2026-12-03）。残りは object の Hilt 化と保存 JSON の kotlinx.serialization 化（voice-memory の TODO） |
| [Launcher](https://github.com/takahiro-o8/launcher) | [5.0.2](https://github.com/takahiro-o8/launcher/releases/tag/v5.0.2) | — | 全面移行済み。残作業なし（2026-12-03、5.0.2で長押し不具合・新API置き換え・配置JSONテスト） |
| [G widget+](https://github.com/takahiro-o8/g-widget) | [2.5.3](https://github.com/takahiro-o8/g-widget/releases/tag/v2.5.3) | — | D完了：最終検証CI47108787289・正式CI47111854364成功、文書統合済み |
| [Limitless](https://github.com/takahiro-o8/limitless) | [4.4.2](https://github.com/takahiro-o8/limitless/releases/tag/v4.4.2) | auth-ux-overhaul | 2026-12-03 GO着手：Gemini(G1+G2)・Antigravity(A1+A2)・Muse認証改善と全サービス接続画面・説明の全面改修 |

共通ワークフロー247cc37（明示公開方式）をFile・Launcher・Voice Memory・G widget+に適用済み。共通検証CI47115542500・47115647850成功。各アプリの検証CIはFile 47115731166・Launcher 47115762417・Voice Memory 47115831583・G widget+ 47115861865（結果未確認）。Limitlessの進行中作業は旧0e8de2dを参照するため、担当AIに切替を引き継ぐ。FileとVoice Memoryの署名鍵変更・再インストールはオーナー承認済み。Fileの旧Secretは本人削除済み。共通テーマ1.2.1は全Compose採用アプリに公開済み。Voice Memoryの要約修正版2.3.2も正式公開済み。既存の公開APKやGit履歴をこの整理では変更しない。完了済みの詳細は各DEVLOG・DECISIONSとReleasesに残す。

## 新運用への移行（作業中）

- **作業中（担当：共通基盤・CI節約担当、起点コミット `b394163`）**：オーナーGO（2026-12-03）に基づき、GitHub Actions無料枠の節約のため、通常Pushではビルドを起動せず `[release] ` コミットと手動実行（`workflow_dispatch`）・Dependabotのみ実行する方式へ移行する（手動検証 `publish: false` は `cancel-in-progress: true`）。対象：`android-tools`（ルール・文書・テンプレート）および `file`・`g-widget`・`launcher`・`voice-memory` の `.github/workflows/build.yml`。`limitless` は別AIの `auth-ux-overhaul` 進行中のため触らず引き継ぐ。
- 直前の4アプリ検証CI（File 47115731166・Launcher 47115762417・Voice Memory 47115831583・G widget+ 47115861865）はすべて成功・新規Release未作成を確認済み。
- Limitlessは別AIのauth-ux-overhaulを維持。その担当が統合前または次の着手前にテンプレートと同じpublish入力・トリガー・通常Pushスキップ・共通SHAを適用する。既存作業の正式公開を行う場合は新方式で明示公開する。古いブランチは統合・確認後に削除する。

## C：File（完了）

2026-12-03、[1.6.4](https://github.com/takahiro-o8/file/releases/tag/v1.6.4)正式公開。検証CI47017754485・[正式CI47026726656](https://github.com/takahiro-o8/file/actions/runs/47026726656)成功。app.simple.file、versionCode 24、固定署名維持。画像・文字・連続PDF・編集キャンバス・左右スワイプのCompose化、印刷・再生のコルーチン化、起動回帰テスト、資料整理完了。IME対応EditTextと動画SurfaceViewは機能維持のため残す。文書のみの後続コミットもmainへ早送り済み（bb0fc7a）。詳細はFileのDEVLOG・DECISIONS。残作業なし。

## A：共通基盤の仕上げ（この担当）

- A01：Voice MemoryのローカルAPK署名経路。版数基準値の直読を修正し、共通採番・署名前後のAPK照合を実装。テスト鍵・架空APK・オフラインGitHub CLIで旧版拒否、実署名・証明書照合・一時領域削除を確認（[CI47011976323](https://github.com/takahiro-o8/voice-memory/actions/runs/47011976323)成功）。main b69e0e0に反映済み。正式ローカルAPKとblob、workflow_dispatchは用意できず、本番のローカル経路公開は未実施。通常署名CIは2.3.2で成功済み。新しい正式APKは公開していない。
- A02：完了（2026-12-03、オーナー確認）。Voice Memoryの旧Secret VOICE_MEMORY_SIGNING_PASSWORDは削除済み。新Secretsは保持。
- A03：完了。2026-12-03、オーナーが統合済み18ブランチを削除。全main・android-tools/maven・開発中limitless/auth-ux-overhaulのみ残存を確認。
- A04：Launcher・Fileの起動回帰テストは正式公開済み（File 1.6.4）。共通AGENTS.mdにJVM起動回帰テストを標準化。Voice Memory 3.0.0も別担当が起動テストを整備済み。Limitless 4.4.2の起動回帰テストも正式公開済み。G widget+ 2.5.3も起動回帰テストを正式公開済み。A04完了。
- A05：File正式公開後の引き継ぎ・共通表更新済み。C/Aの実装・通常CI・文書整理は完了。残るのはA01の本番ローカル経路未検証。

## 別担当への引き継ぎ（この担当では個別実装しない）

### B：Launcher
済み（2026-12-03、[5.0.2](https://github.com/takahiro-o8/launcher/releases/tag/v5.0.2)）。アイコン長押しと背景メニューの同時発火を修正（押した所に部品があればページのメニューを出さない`Edits.onItem`）、BasicTextField・Sliderのstate API化、`enableEdgeToEdge`への置き換え、配置JSONの保存・読み込みテスト（Robolectric）。Launcherの`docs/TODO.md`の残作業はなし。WallpaperServiceのCanvas、他社ウィジェットのAndroidView、QUERY_ALL_PACKAGESは既存の判断どおり維持。

### D：G widget+
完了（2026-12-03、[2.5.3](https://github.com/takahiro-o8/g-widget/releases/tag/v2.5.3)）。9クラスのHilt化・Worker/描画のDI・起動/再生成・Worker生成・進捗通知の回帰テストを整備。RemoteViews・既存ID・署名・保存形式を維持。最終検証CI47108787289・正式CI47111854364成功。文書もmainへ統合済み。実機確認はオーナー担当。

### E：Limitless
完了（2026-12-03、[4.4.2](https://github.com/takahiro-o8/limitless/releases/tag/v4.4.2)）。Cookie削除手順のJVM回帰テスト3件、起動・再生成・ウィジェット経由起動の回帰テスト、テスト変更時のCI起動を整備。検証CI47098327813・正式CI47107969279成功。文書もmainへ統合済み。旧Robolectricで実際のCookie削除が再現できない原因は未特定、実機での削除挙動は未確認。

### F：Voice Memory
済み（2026-12-03）。2.3.3 で端末内モデルの要約が閲覧中に止まる不具合を修正、[3.0.0](https://github.com/takahiro-o8/voice-memory/releases/tag/v3.0.0) で標準構成に全面書き直し（Compose・単一Activity・Navigation・ViewModel・Hilt・DataStore・Room・コルーチン・WorkManager・OkHttp・共通部品1.2.1・R8・起動テスト・DB移行テスト）。残り（object の Hilt 化、DB/バックアップ内 JSON の kotlinx.serialization 化）は voice-memory の`docs/TODO.md`。設定の写し（store/Stores・SnapshotPrefs）は Launcher と同じものなので、共通部品ライブラリへ移す候補。

## 各アプリの移行で毎回やること
- File 1.6.0・Limitless 4.2.0/4.3.0 の進め方が手本（ウィジェットのGlance化はLimitlessの`docs/DECISIONS.md`。Glanceは入れ子10段まで）：外から開かれる入口は`activity-alias`で名前を保つ、SharedPreferencesは`SharedPreferencesMigration`で同じキーのままDataStoreへ、画面を直接触るRobolectricテストはViewModelのテストへ置き換え（`SavedStateHandle(route = …)`は`navigation-testing`）、手作りのビューはまず`AndroidView`
- `.github/workflows/build.yml`：トリガーを`branches: ['**', '!dependabot/**']`、`permissions`に`id-token: write`、`uses:`を最新の共通基盤のSHAに（`tools-ref`は不要）、`publish`の明示条件と`.release-request`パスをテンプレートから反映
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

- Voice Memory旧Secretと不要ブランチ18本の削除はオーナー対応済み。新しい2つのSecretsは変更しない。
- 新署名版のVoice Memoryをまだ入れていなければ、最新の暗号化.vmemをアプリ外に保管してから旧版を削除し、2.3.2を入れて復元する。既に新署名2.3.1を利用しているなら2.3.2は上書き更新できる。
