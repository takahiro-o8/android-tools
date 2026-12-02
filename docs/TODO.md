# 引き継ぎメモ・残作業（2026-12-02 時点）

新しいチャット・別のAIはこのファイルから再開する。まず`AGENTS.md`（共通ルール）と`docs/BUILD.md`（ビルドの仕組み・ローカルでのビルド手順）を読む。

## 何をしているか
オーナーの指示（2026-12-02）：「外部ライブラリは使ってよい。独自ルールは極力廃止し、手間やリスクよりあるべき姿を優先」「全アプリをComposeで書き直す」「リポジトリは統合せずアプリごとに分ける」「テーマ設定は持たず端末に合わせる」。実機確認はオーナーが適宜行うため、残作業・TODOには個別の実機確認を列挙しない。
この計画（下の残作業）への着手のGOは受けている（2026-12-02「つづけて。ただしボイスメモリーは最後」）。各アプリ1本ずつ、作業用ブランチで進め、ブランチの検証ビルドが通ってからmainへ早送りで反映する（mainへのPushで正式版が公開される）。

標準構成（`AGENTS.md`の「実装」）：Compose + Material 3、単一Activity + Navigation Compose、ViewModel + StateFlow、Hilt、コルーチン、DataStore（設定）、Room（構造のあるデータ）、kotlinx.serialization、OkHttp、Coil、WorkManager、Glance（自作ウィジェット）、共通部品ライブラリ`app.simple:core`。

## 進み具合

| アプリ | 最新版 | 作業中ブランチ | 状態 | 共通ワークフローの参照 |
|---|---|---|---|---|
| G widget+ | 2.5.1 | — | 移行済み（Room・DataStore・Hilt・コルーチン）。ウィジェットはADR-0042でRemoteViewsのまま（Glanceにしない）。残りはobjectのHilt化 | 8cd0c66 |
| File | 1.6.2 | — | 移行済み（Compose・単一Activity・Hilt・DataStore・コルーチン）。LinkAutoDLはFileに統合済み（旧リポジトリ削除済み）。拡大画像・連続PDF・編集キャンバスはAndroidView埋め込み（Compose化は file の TODO） | 1dae32d |
| Voice Memory | 2.3.0 | `signing-unification` | 未着手 | 69e3d4a（旧） |
| Limitless | 4.4.0 | — | 移行済み（画面・編集画面Compose・ウィジェットGlance・Hilt・DataStore・コルーチン。Material Viewsなし） | a5479e1 |
| Launcher | 4.9.0 | `compose-home` | 第1段（4.5.0）・第2段（4.6.0）済み。第3段：試作のホーム（4.7.0追加、4.7.1で設定の「試作のホームを使う」で切り替え、4.8.0で長押しの移動・削除・フォルダ作成・アプリのメニュー、4.9.0でウィジェット操作：サイズ変更の枠・透過・一覧から置く・スタック/混在フォルダ・アプリからの「ホーム画面に追加」・掃除）。**作業中（2026-12-02夜〜）：完成（第3段の4・第3段の5の旧ホーム削除・第4段のDataStore）、ブランチ`compose-home`、5.0.0予定**（launcher の docs/TODO.md、オーナー「削除まで全部進める」） | 0448237 |

共通基盤：最新コミット`b70cbcc`以降。共通部品ライブラリは1.2.0（`library/`、`maven`ブランチで公開）。

## A→C→Fの着手記録（2026-12-03）
- A：File・Voice Memory・android-toolsの作業ブランチは `signing-unification`。共通ActionのSecrets専用化・新規鍵生成・テンプレート・回帰テストを実装し、[共通テスト](https://github.com/takahiro-o8/android-tools/actions/runs/46966694167) 成功。FileとVoice Memoryの通常署名およびVoice Memoryのローカル署名を変更済み。
- Fileの[新署名検証](https://github.com/takahiro-o8/file/actions/runs/46965573337) は成功、署名済みのブランチAPK生成済み。検証済みコード `1fd64bf` をmainへ早送りし、[正式ビルド 46967556188](https://github.com/takahiro-o8/file/actions/runs/46967556188) 成功、[1.6.2](https://github.com/takahiro-o8/file/releases/tag/v1.6.2) 公開済み。旧署名ファイルは現行ツリーから削除、記録もmainに反映（`3004dc3`）。旧Secret `FILE_SIGNING_PASSWORD` はオーナーが削除済み（本人報告）。Fileの `signing-unification` で新しい共通Action（`0e8de2d`）を参照する追加の[検証ビルド46969307861](https://github.com/takahiro-o8/file/actions/runs/46969307861)を起動、確認時点で実行中。Voice Memoryの[初回検証](https://github.com/takahiro-o8/voice-memory/actions/runs/46966202254) は新鍵証明書の照合後、既存テスト未検出で停止。JUnitラッパーとテスト依存を追加し[再検証](https://github.com/takahiro-o8/voice-memory/actions/runs/46967169360) はJUnit実行成功、マイク権限のlintで失敗。録音入力の生成直前に権限確認を追加（`bbd7662`）、[再検証46968750723](https://github.com/takahiro-o8/voice-memory/actions/runs/46968750723) 実行中。検査は無効化しない。
- 再開：上記CIの結果・最新ブランチを確認し、失敗は修正。共通基盤の作業ブランチにはmainの後続文書変更を取り込み済み（`0e8de2d`）。各アプリは既存の共通ワークフローのBase64対応で新署名を先に検証・公開する。共通の旧署名方式削除は両アプリの新署名APK公開後に行い、C/Fのビルド時に新しい共通ワークフローを参照して検証する。新APK公開後に旧署名関連ファイル・設定・Secretsを整理。C（Fileの残改善）、F（Voice Memory全面標準化）はAの完了後に着手する。

## 追加不具合（2026-12-03・修正GO受領・作業中、`theme-contrast`）
- Fileでダークモードの文字が読めないとの報告。共通AppThemeはMaterialThemeだけでLocalContentColorを供給せず、Fileの一覧・ビューアー・PDF編集は背景だけ設定している。通常文字・アイコンのonSurface色、強調背景と前景色、半透明SurfaceのcontentColor、検索Spanの対になる文字色を見直す。Launcher設定・Limitlessにも同様の構造がある。共通テーマ修正時はLauncherの壁紙透過を維持する。G widget+はScaffold中心、Voice MemoryはCompose移行時に対策。実機での発生範囲は未特定。詳細はFileの作業ブランチ`signing-unification`のTODO。Fileの修正と共通ライブラリの修正に着手する。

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
- File・Voice Memoryの署名方式統一：旧Secretの元の値は手元になく、オーナーは再インストールを了承済み。Voice Memoryの暗号化バックアップも取得済みとの報告。独立した新しいPKCS12鍵をアプリごとに生成し、Base64とパスワードをActions Secretsに登録する。本人は新Secret4件を登録済み（2026-12-03のGO）。作業順はA（署名統一）→C（File残改善）→F（Voice Memory標準化）。File・Voice Memory・共通基盤の `signing-unification` で着手（アプリごとに独立した署名検証）。各ワークフロー（Voice Memoryのローカル署名も含む）・証明書固定値・共通テンプレート・文書を更新し、検証ビルドを通して公開する。新APK公開前は旧Secret・旧鍵・既存APKを消さない。
