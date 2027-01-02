# ビルド・署名・配布（全アプリ共通）

## 流れ
GitHub Actionsの無料枠を節約するため、通常のPushではビルドを実行しない（`build.yml`のジョブ条件でスキップされランナーを起動しない）。作業中の確認はローカルビルドで行い、必要なときだけGitHub Actionsを使う。各アプリの`build.yml`が共通ワークフロー`.github/workflows/android-app.yml`を呼ぶ → `actions/build`が単体テスト（`testDebugUnitTest`）・lint（`lintRelease`）・`assembleRelease` → 既存の固定鍵で署名 → 検証 →
- **通常のPush（mainを含む）**：GitHub Actionsのビルドは起動しない（0分消費）。作業は原則mainでこまめに進め、ローカルでテスト・lint・ビルドを確かめる。
- **実行前の無料枠ペースメーカー判定**：GO後に手動検証ビルドや正式公開を動かす前に、`python3 scripts/check-actions-budget.py --planned-runs <回数>`（全非公開リポジトリの `runs` / `artifacts` を `gh api` で並列集計、Actions 0分消費）を実行する。`DECISION=AUTO_OK`（予定後消化率がペースメーカー以下・月間無料枠2,000分以下・Artifacts 400MB以下）なら確認なしで自動実行し、`DECISION=CONFIRM_REQUIRED` または取得失敗時はオーナー確認をとる（詳細は[AGENTS.md](../AGENTS.md)）。
- **手動の検証ビルド（`workflow_dispatch`、`publish: false`）**：公開せずに検証済みAPKをActionsの成果物（Artifacts、7日保存）に残す。CLIなら`gh workflow run build.yml --ref main -f publish=false`。連続実行時は古い検証ビルドを自動でキャンセルする。
- **明示的な公開要求（mainのみ）**：件名が`[release] `で始まるコミットをPush（ビルド対象ファイルまたは`.release-request`に変更があること）、またはActionsのRun workflowで`publish: true`を選ぶ。CLIなら`gh workflow run build.yml --ref main -f publish=true`。全検査を実行し、成功時だけ正式Releaseへ公開、最新3件を保持する。
- コードの検証後にGitHub接続だけで公開を要求するときは、`.release-request`に対象mainの直前SHAを1行記録し、`[release] 正式公開`のコミットでPushする。これは公開の意思表示であり、版数・署名設定は変えない。MarkdownだけのPushではワークフロー自体が起動しない。通常のコミットは公開要求にしない。

共通Actionが自動で行うこと（どれかに失敗すると公開を止め、前の正式版はそのまま残る）：
- 単体テストとlintを通す（`quality-checks: false`で一時的に外せるが、外したままにしない）
- 署名済みAPKの実体から、アプリID・versionCode・versionName・署名証明書SHA-256を照合する
- 公開済みのすべての正式APKより、表示名と内部番号の両方が大きいことを確かめる
- 同じソースの二重ビルドを省き、古いビルドが新しいコードを上書きしないようにし、公開を直列にする
- 正式APKを最新3件だけ残し、`dev`・`ci-logs`などの補助Releaseを削除する

APKはZIPに入れずReleaseに直接添付される。失敗の原因はGitHub Actionsのログで調べる。

## 版数
- 表示名は日本時間（JST）の日付ベースの `yy.mm.dd`（例：`26.12.17`）。同じ日に 2 回目以降を公開するときだけ末尾に `b`, `c`, ..., `z` を付ける（例：`26.12.17b`・`26.12.17c`）。旧 `x.y.z` 版（`3.0.7` 等）の公開履歴とも互換比較でき、そのまま上書き更新できる。
- `versionCode`は「`VERSION_CODE`」と「公開済みの最大値+1」の大きい方。GitHubの実行番号は使わない。
- APK名は`アプリ名-yy.mm.dd[b-z].apk`、Release名は`アプリ名 yy.mm.dd[b-z]`、タグは`vyy.mm.dd[b-z]`（例：`v26.12.17`）。

版数の読み取り（CIの上書き・version.properties）と署名は共通Gradleプラグインが行う（下の「共通Gradleプラグイン」）。

## 共通Gradleプラグイン
全アプリのビルド設定の共通部分は、このリポジトリの`library/gradle-plugin`（プラグインID `app.simple.android-app`）にまとめてある。アプリ側にはアプリ固有の設定と依存だけを書く。
- SDK・JDKの版：リポジトリ直下の[android-sdk.properties](../android-sdk.properties)の値をプラグインに埋め込む（compileSdk・targetSdk・minSdk・buildTools・Java）。共通Action・自動取り込み・共通部品・ローカル準備も同じファイルを読む。SDKは最新安定版のAndroidのみを対象とし（現在 API 37）、週次ワークフロー（`sdk-update.yml`）が正式安定版とRobolectric対応を確認のうえ自動更新・公開する。
- Hilt互換整合（1.6.0〜）：アプリまたは共通基盤のKotlin版を下限として `org.jetbrains.kotlin:kotlin-metadata-jvm` を自動整合し、Kotlin更新時にDagger/Hiltのメタデータ版不足でビルドが止まるのを防ぐ。
- 版数：CIの`CI_VERSION_CODE`・`CI_VERSION_NAME`があればそれ、無ければ`version.properties`。
- 配布版の署名：ルートの`keystore.properties`（`storeFile`/`storePassword`/`keyAlias`/`keyPassword`。CIがSecretsから作る。Gitに入れない）。無ければデバッグ鍵（手元の確認用。CIは証明書を照合するので公開されない）。
- 配布版はR8で縮小（`proguard-android-optimize.txt`と、あれば`proguard-rules.pro`）。Compose有効。単体テストはAndroidのリソースを使え、失敗時は例外を全部表示する。
- 配布APKの軽量化（1.3.2〜1.3.3）：対象ABIを`arm64-v8a`に限定し（`defaultConfig.ndk.abiFilters`・`packaging.jniLibs.excludes`）、APK内の`.so`と`.dex`を圧縮（`jniLibs.useLegacyPackaging = true`・`dex.useLegacyPackaging = true`）、言語リソースを日本語・英語に限定（`androidResources.localeFilters`）、未使用のBouncyCastle耐量子暗号テーブル（`org/bouncycastle/pqc/**`）を除外する。
- アプリの`android { }`に書いた値はプラグインより優先される。

```kotlin
// settings.gradle.kts の pluginManagement.repositories と dependencyResolutionManagement.repositories の両方
maven("https://raw.githubusercontent.com/takahiro-o8/android-tools/maven")

// ルートの build.gradle.kts
plugins {
    id("com.android.application") version "…" apply false
    id("app.simple.android-app") version "1.6.0" apply false
}

// app/build.gradle.kts
plugins {
    id("com.android.application")
    id("app.simple.android-app")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.example.yourapp"
    defaultConfig { applicationId = "com.example.yourapp" } // 既存アプリでは変更禁止
}
```

Gradleの版は各リポジトリのGradle wrapper（`gradlew`と`gradle/wrapper/`、Dependabotが更新）で決まる。共通Actionはwrapperが無いと止まる。

## 署名鍵
- **標準方式**：アプリごとに独立した鍵を用意し、GitHub Actions SecretsにBase64化した鍵とパスワードを登録する。PKCS12/JKSをGitに置かない。公開証明書のSHA-256とアプリIDはビルド定義に固定する。
- 既存アプリの鍵・パスワード・アプリIDは変えない。鍵紛失時などの再インストールをオーナーが明示了承した場合だけ、既存鍵を切り替え、新しい証明書を固定して検証する。デバッグ鍵の本番配布や別アプリの鍵の流用はしない。
- アプリIDを変える場合だけ `retired-application-ids` で旧IDの版を比較から外す。端末では別アプリとなる。
- Secretsの値はGitHubの画面・APIから読み出せない。推測しない。登録用ファイル・鍵・パスワードをGit・ログに出さない。

## 新規アプリの立ち上げ
1. 非公開リポジトリを作り、[templates/workflows/build.yml](../templates/workflows/build.yml)をコピーする。[templates/version.properties](../templates/version.properties)・[templates/gitignore.example](../templates/gitignore.example)・[templates/AGENTS.md](../templates/AGENTS.md)・Dependabotの2ファイルも使う。Gradle wrapperを入れ、ビルド設定は上の「共通Gradleプラグイン」の形にする。
2. Git外の開発環境で `python3 scripts/generate-new-app-signing-txt.py --repo OWNER/NEWAPP --application-id APP_ID --alias APP_ALIAS --output /安全な場所/新規ディレクトリ` を実行する（JDKのkeytoolが必要）。生成したBase64とパスワードのTXTはオーナーに安全に渡し、公開証明書SHA-256を記録する。
3. オーナーが Settings → Secrets and variables → Actions → New repository secret で、生成された2件のSecretを登録する。
4. テンプレートのAPP_NAME、APP_ALIAS、APP_APPLICATION_ID、APP_CERT_SHA256、APP_KEYSTORE_BASE64_SECRET、APP_KEYSTORE_PASSWORD_SECRETを確定する（共通ワークフローは `@v2` 参照のまま）。
5. 共通部品 `app.simple:core` と `app.simple:core-updater` を入れ、`Application.onCreate` で `CrashLog.install(this)` と `AppUpdater.install(this, repo = "takahiro-o8/<repo>")` を呼び、設定画面に `AutoUpdateSection()` と `CrashLogSection()` を置く。
6. mainで署名付き検証を行い、完成時に明示的な公開要求を出す。既存アプリの鍵は新規生成しない。

## 共通部品ライブラリ
このリポジトリの`library/`。`main` で `library/` または `android-sdk.properties` が変更されると、Actions「共通部品ライブラリ」（`library.yml`）がテスト・lintのうえ`maven`ブランチへ公開し、移動タグ `v2` も最新 `main` へ追従する。`library/version.properties` の版が既に公開済みの場合は自動でパッチ版を +1 して `main` へ反映してから公開する（手動でマイナー・メジャー版を上げたときはその版を優先。同じ版は二度公開しない）。
- `core`：テーマ（`AppTheme`：Material 3 Expressive）・Google Sans・画面枠（`SettingsScaffold`）・設定画面の部品（`SettingsSection`・`Section`・`SwitchRow`・`CheckboxRow`・`SelectRow`・`SliderRow`・`ChoiceRow`・`ActionRow`・`Note`）・停止の記録（`CrashLog`・`CrashLogSection`）・ダイアログ（`MessageDialog`・`ConfirmDialog`・`TextInputDialog`・`ChoiceDialog`・`ProgressDialog`）・角の丸いメニュー（`AppDropdownMenu`・`MenuShape`）
- `core-prefs`：DataStoreをメモリ上の写しとして同期で読み書きする`SnapshotStore`（SharedPreferencesの形の`SnapshotPrefs`）。以前のSharedPreferencesを同じ名前・同じキーで移したアプリで、ウィジェット・受け手・サービスなど同期で読む処理に使う。画面は`data`のFlowから作る
- `core-updater`：GitHub Releases連携のサイレント自己更新（`AppUpdater`・`AutoUpdateSection`・`UpdateCheckWorker`・`InstallResultReceiver`・`UpdateReplacedReceiver`）。`Verified-APK` の `versionCode`（フォールバックで日付版 `yy.mm.dd[b-z]`／旧 `x.y.z`）を比較し、PrivateリポジトリのAPKをAssets APIの2段階ダウンロードで取得してアプリID・版数・署名証明書を事前検証のうえ `PackageInstaller`（`USER_ACTION_NOT_REQUIRED`）で自動適用する。定期確認はWorkManagerで15分おき・モバイル通信可・端末アイドル時・`ETag`（304節約）・フォアグラウンドおよびアプリ固有ガード（`canInstallNow`）で保護。トークン（Fine-grained PAT、`Contents: Read-only`）はAndroid Keystore（AES-256-GCM）で暗号化保存。更新完了時と確認待ち時は通知を出す
- `core-widget`：ウィジェットの文字の共通仕様（Glance）
- `gradle-plugin`：共通Gradleプラグイン（上）

```kotlin
// app/build.gradle.kts
implementation("app.simple:core:1.6.0")
implementation("app.simple:core-updater:1.6.0") // 全アプリ標準のサイレント自己更新
implementation("app.simple:core-prefs:1.6.0")   // 設定の写しを使うアプリだけ
implementation("app.simple:core-widget:1.6.0")  // 自作ウィジェットがあるアプリだけ
```

KotlinはComposeのプラグイン（`org.jetbrains.kotlin.plugin.compose`）で版が決まる。入れないとAGP付属の古いKotlinになり、共通部品を読めない。`core`はCompose BOMとMaterial 3を`api`で渡す。

`Application.onCreate`の最初で`CrashLog.install(this)`と`AppUpdater.install(this, repo = "takahiro-o8/<repo>")`を呼び、画面全体を`AppTheme { }`で包み、設定画面に`AutoUpdateSection()`と`CrashLogSection()`を置く。複数のアプリで同じ部品が要るときは、アプリに書かずにここへ足す。

## ライブラリ・SDKの自動更新
1. **SDK（Android 18+ 含む）の自動更新**：このリポジトリの `sdk-update.yml` が毎週 Google 公式 SDK リポジトリ XML と Robolectric の対応状況を確認する。正式安定版のみを対象とし、新メジャー（例：Android 18 = API 38）は Build-Tools 安定版と Robolectric 対応の両方が揃ったタイミングで `COMPILE_SDK`・`TARGET_SDK`・`MIN_SDK` を一括昇格する。`library/` の全検査に通れば `main` へ反映し、`library.yml` で自動採番・`maven` 公開・`v2` タグ更新まで完了する。
2. **共通基盤自身の依存更新**：このリポジトリの `.github/dependabot.yml` が共通部品の依存・wrapper・GitHub Actions を毎月更新する。`dependabot-merge.yml` が全検査のうえ自動マージし、`library/` に変更があれば `library.yml` で自動パッチ採番・`maven` 公開・`v2` タグ更新まで完了する。
3. **各アプリの自動更新と自動公開**：各アプリに `.github/dependabot.yml` と `.github/workflows/dependencies.yml`（[templates/github/dependabot.yml](../templates/github/dependabot.yml)、[templates/workflows/dependencies.yml](../templates/workflows/dependencies.yml)）を置く。Dependabot が毎月 1 回、共通部品・共通Gradleプラグイン・Gradle wrapper を含む全ライブラリをまとめて最新版にする PR を作り、共通ワークフロー `dependency-update.yml@v2` が正式公開と同じ検査（単体テスト・`lintRelease`・R8を含む配布版ビルド）を通したら自動で `main` へ取り込む。マージ前の `main` に前回正式公開以降の作業途中コード変更が無ければ（`scripts/check-clean-for-auto-release.py` によるクリーン判定）、そのまま自動で `build.yml (publish: true)` を起動して正式 Release を公開し、各端末の `core-updater` が自動適用する。未公開のコード変更がある場合は誤公開防止のため自動公開をスキップし、重複の検証ビルド（`publish: false`）も行わない。

## アプリ側のワークフロー
各アプリの`build.yml`は、トリガー（`branches: ['main']`と`paths`、および`workflow_dispatch`）・`permissions`（`contents: write`と`id-token: write`）・`concurrency`（正式公開は`production-${{ github.ref }}`で`cancel-in-progress: false`、手動検証は`verify-${{ github.ref }}`で`cancel-in-progress: true`、スキップ対象Pushは`skip-${{ github.run_id }}`）・ジョブ条件`if:`（`workflow_dispatch`またはmainの`[release] `コミットのみ実行）を持ち、共通ワークフローを `@v2` タグで呼ぶだけ。

| 入力 | 内容 |
|---|---|
| `app-name` / `application-id` | APK名に使う名前 / 変えないアプリID（必須） |
| `key-alias` | 鍵のエイリアス。Secretで渡すときは空にしてSecret `KEY_ALIAS` |
| `expected-certificate` | 固定した署名証明書SHA-256 |
| `quality-checks` | 単体テストとlint（標準は`true`、正式公開時は必須） |
| `publish` | 明示的な公開要求（標準`false`、main以外からの公開は不可） |
| `retired-application-ids` | アプリIDを変えたときの旧ID。旧IDの公開版を版数の比較から外す |

Secrets：`KEYSTORE_BASE64`・`KEYSTORE_PASSWORD`（必須）、`KEY_PASSWORD`・`KEY_ALIAS`（既存アプリで必要な場合のみ）。

共通ワークフローは`id-token: write`で自分自身のコミットSHAを解決し、同じコミットの`actions/`と`scripts/`を使う。`android-tools` の `main` で検査に通ると移動タグ `v2` が自動更新されるため、各アプリ側の YAML 書き換えなしで共通基盤の改善が反映される（破壊的変更のときだけ `v3` を切る）。

## ローカルでのビルド（AIの開発環境）
Actionsを待たずに確かめたいときは、開発環境にAndroid SDKを入れてビルドできる。`bash scripts/setup-local-build.sh`（このリポジトリを取得して実行）で下の1〜3が済み、`~/android-env/g.sh`をアプリのリポジトリの中で`gradlew`の代わりに使う。
1. `commandlinetools`（`dl.google.com`）を取得し、[android-sdk.properties](../android-sdk.properties)の`SDK_PACKAGES`を入れる。Gradleは各リポジトリのwrapperが取得する。
2. Maven Centralが429を返す環境では、`~/.gradle/init.d/`の初期化スクリプトでGoogleのミラー（`https://maven-central.storage-download.googleapis.com/maven2/`）を先に使う。リポジトリには入れない。
3. 日本語のファイル名を扱うテストがあるので、ロケールはUTF-8（`LC_ALL=C.UTF-8`）にする。
4. CIと同じ確認：`g.sh :app:testDebugUnitTest :app:lintRelease :app:assembleRelease`。メモリが8GB程度の環境では`--no-daemon -Pkotlin.compiler.execution.strategy=in-process`を付け、テストとビルドを分けて実行する（まとめるとGradleが落ちることがある）。`keystore.properties`が無ければデバッグ鍵で署名される。
5. 共通部品を公開前に試すときは、`library/`で`g.sh publishAllPublicationsToLocalRepository`を実行し、`~/.gradle/init.d/`に`library/build/repo`をリポジトリとして足す初期化スクリプトを置く（試し終えたら消す）。
