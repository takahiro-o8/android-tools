# ビルド・署名・配布（全アプリ共通）

## 流れ
GitHub Actionsの無料枠を節約するため、通常のPushではビルドを実行しない（`build.yml`のジョブ条件でスキップされランナーを起動しない）。作業中の確認はローカルビルドで行い、必要なときだけGitHub Actionsを使う。各アプリの`build.yml`が共通ワークフロー`.github/workflows/android-app.yml`を呼ぶ → `actions/build`が単体テスト（`testDebugUnitTest`）・lint（`lintRelease`）・`assembleRelease` → 既存の固定鍵で署名 → 検証 →
- **通常のPush（mainを含む）**：GitHub Actionsのビルドは起動しない（0分消費）。作業は原則mainでこまめに進め、ローカルでテスト・lint・ビルドを確かめる。
- **手動の検証ビルド（`workflow_dispatch`、`publish: false`）**：公開せずに検証済みAPKをActionsの成果物（Artifacts、14日保存）に残す。CLIなら`gh workflow run build.yml --ref main -f publish=false`。連続実行時は古い検証ビルドを自動でキャンセルする。
- **明示的な公開要求（mainのみ）**：件名が`[release] `で始まるコミットをPush（ビルド対象ファイルまたは`.release-request`に変更があること）、またはActionsのRun workflowで`publish: true`を選ぶ。CLIなら`gh workflow run build.yml --ref main -f publish=true`。全検査を実行し、成功時だけ正式Releaseへ公開、最新3件を保持する。
- コードの検証後にGitHub接続だけで公開を要求するときは、`.release-request`に対象mainの直前SHAを1行記録し、`[release] 正式公開`のコミットでPushする。これは公開の意思表示であり、版数・署名設定は変えない。MarkdownだけのPushではワークフロー自体が起動しない。通常のコミットやDependabotの取り込みは公開要求にしない。

共通Actionが自動で行うこと（どれかに失敗すると公開を止め、前の正式版はそのまま残る）：
- 単体テストとlintを通す（`quality-checks: false`で一時的に外せるが、外したままにしない）
- 署名済みAPKの実体から、アプリID・versionCode・versionName・署名証明書SHA-256を照合する
- 公開済みのすべての正式APKより、表示名と内部番号の両方が大きいことを確かめる
- 同じソースの二重ビルドを省き、古いビルドが新しいコードを上書きしないようにし、公開を直列にする
- 正式APKを最新3件だけ残し、`dev`・`ci-logs`などの補助Releaseを削除する

APKはZIPに入れずReleaseに直接添付される。失敗の原因はGitHub Actionsのログで調べる。

## 版数
- 表示名は`x.y.z`だけ。`version.properties`の`VERSION_NAME`は下限で、公開済みの最大版以下ならパッチを1つ上げる。メジャー・マイナーを上げるときは`VERSION_NAME`を書き換える。
- `versionCode`は「`VERSION_CODE`」と「公開済みの最大値+1」の大きい方。GitHubの実行番号は使わない。
- APK名は`アプリ名-x.y.z.apk`、Release名は`アプリ名 x.y.z`、タグは`vx.y.z`。

Gradle側はCIから版数を上書きできるようにしておく。

```kotlin
defaultConfig {
    applicationId = "com.example.yourapp" // 既存アプリでは変更禁止
    minSdk = 34
    versionCode = providers.environmentVariable("CI_VERSION_CODE").orNull?.toInt()
        ?: versionProps.getProperty("VERSION_CODE").toInt()
    versionName = providers.environmentVariable("CI_VERSION_NAME").orNull
        ?: versionProps.getProperty("VERSION_NAME")
}
```

リリース署名はルートの`keystore.properties`（`storeFile`/`storePassword`/`keyAlias`/`keyPassword`、Gitに入れない）を読む。

## 署名鍵
- **標準方式**：アプリごとに独立した鍵を用意し、GitHub Actions SecretsにBase64化した鍵とパスワードを登録する。PKCS12/JKSをGitに置かない。公開証明書のSHA-256とアプリIDはビルド定義に固定する。
- 既存アプリの鍵・パスワード・アプリIDは変えない。鍵紛失時などの再インストールをオーナーが明示了承した場合だけ、既存鍵を切り替え、新しい証明書を固定して検証する。デバッグ鍵の本番配布や別アプリの鍵の流用はしない。
- アプリIDを変える場合だけ `retired-application-ids` で旧IDの版を比較から外す。端末では別アプリとなる。
- Secretsの値はGitHubの画面・APIから読み出せない。推測しない。登録用ファイル・鍵・パスワードをGit・ログに出さない。

## 新規アプリの立ち上げ
1. 非公開リポジトリを作り、[templates/workflows/build.yml](../templates/workflows/build.yml)をコピーする。[templates/version.properties](../templates/version.properties)・[templates/gitignore.example](../templates/gitignore.example)・[templates/AGENTS.md](../templates/AGENTS.md)も使う。
2. Git外の開発環境で `python3 scripts/generate-new-app-signing-txt.py --repo OWNER/NEWAPP --application-id APP_ID --alias APP_ALIAS --output /安全な場所/新規ディレクトリ` を実行する（JDKのkeytoolが必要）。生成したBase64とパスワードのTXTはオーナーに安全に渡し、公開証明書SHA-256を記録する。
3. オーナーが Settings → Secrets and variables → Actions → New repository secret で、生成された2件のSecretを登録する。
4. テンプレートのAPP_NAME、APP_ALIAS、APP_APPLICATION_ID、APP_CERT_SHA256、APP_KEYSTORE_BASE64_SECRET、APP_KEYSTORE_PASSWORD_SECRETと共通ワークフローのSHAを確定する。
5. mainで署名付き検証を行い、完成時に明示的な公開要求を出す。既存アプリの鍵は新規生成しない。

## 共通部品ライブラリ
このリポジトリの`library/`。テーマ・Google Sans・設定画面の部品・停止の記録（`core`）と、ウィジェットの文字の共通仕様（`core-widget`、Glance）。mainで`library/version.properties`の版を上げると、Actions「共通部品ライブラリ」がテスト・lintのうえ`maven`ブランチへ公開する（同じ版は二度公開しない）。

アプリ側の設定：

```kotlin
// settings.gradle.kts の dependencyResolutionManagement.repositories
maven("https://raw.githubusercontent.com/takahiro-o8/android-tools/maven")

// app/build.gradle.kts
implementation("app.simple:core:1.1.0")
implementation("app.simple:core-widget:1.1.0") // 自作ウィジェットがあるアプリだけ
```

KotlinはComposeのプラグイン（`org.jetbrains.kotlin.plugin.compose` 2.4.21）で版が決まる。入れないとAGP付属の古いKotlinになり、共通部品を読めない。Compose BOM 2026.11以降は`compileSdk { version = release(37) { minorApiLevel = 2 } }`（37.2）が必要。

`Application.onCreate`の最初で`CrashLog.install(this)`を呼び、画面全体を`AppTheme { }`で包み、設定画面に`CrashLogSection()`を置く。

## ライブラリの自動更新
各アプリに`.github/dependabot.yml`と`.github/workflows/dependencies.yml`（[templates/github/dependabot.yml](../templates/github/dependabot.yml)、[templates/workflows/dependencies.yml](../templates/workflows/dependencies.yml)）を置く。Dependabotが毎月1回、共通部品を含む全ライブラリをまとめて最新版にするPRを作り、共通ワークフロー`dependency-update.yml`が単体テスト・lint・ビルドを通したら自動で取り込み、mainの検証ビルドを起動する。作業中の変更を誤公開しないため、自動取り込みだけでは正式公開しない。

## アプリ側のワークフロー
各アプリの`build.yml`は、トリガー（`branches: ['main']`と`paths`、および`workflow_dispatch`）・`permissions`（`contents: write`と`id-token: write`）・`concurrency`（正式公開は`production-${{ github.ref }}`で`cancel-in-progress: false`、手動検証は`verify-${{ github.ref }}`で`cancel-in-progress: true`、スキップ対象Pushは`skip-${{ github.run_id }}`）・ジョブ条件`if:`（`workflow_dispatch`またはmainの`[release] `コミットのみ実行）を持ち、共通ワークフローを呼ぶだけ。

| 入力 | 内容 |
|---|---|
| `app-name` / `application-id` | APK名に使う名前 / 変えないアプリID（必須） |
| `key-alias` | 鍵のエイリアス。Secretで渡すときは空にしてSecret `KEY_ALIAS` |
| `expected-certificate` | 固定した署名証明書SHA-256 |
| `signing-mode` | `properties`（標準）か`env` |
| `quality-checks` | 単体テストとlint（標準は`true`、正式公開時は必須） |
| `publish` | 明示的な公開要求（標準`false`、main以外からの公開は不可） |
| `retired-application-ids` | アプリIDを変えたときの旧ID。旧IDの公開版を版数の比較から外す |

Secrets：`KEYSTORE_BASE64`・`KEYSTORE_PASSWORD`（必須）、`KEY_PASSWORD`・`KEY_ALIAS`（既存アプリで必要な場合のみ）。

共通ワークフローは`id-token: write`で自分自身のコミットを調べ、同じコミットの`actions/`と`scripts/`を使う。共通側を変えたら、各アプリの`uses:`の`@SHA`だけを新しいSHAに更新する。更新しない限り、各アプリの動きは変わらない。新方式は呼び出し側の`publish`入力と`.release-request`パス・`workflow_dispatch`入力もテンプレートに合わせる。

## ローカルでのビルド（AIの開発環境）
Actionsを待たずに確かめたいときは、開発環境にGradleとAndroid SDKを入れてビルドできる。下の1〜3は`bash scripts/setup-local-build.sh`で一度に済む（このリポジトリを取得して実行。できた`~/android-env/g.sh`をアプリのリポジトリの中で`gradle`の代わりに使う）。
1. Gradle（`services.gradle.org`）と`commandlinetools`（`dl.google.com`）を取得し、`sdkmanager "platforms;android-37.2" "build-tools;37.0.0" "platform-tools"`。
2. Maven Centralが429を返す環境では、`~/.gradle/init.d/`の初期化スクリプトでGoogleのミラー（`https://maven-central.storage-download.googleapis.com/maven2/`）を先に使う。リポジトリには入れない。
3. 日本語のファイル名を扱うテストがあるので、ロケールはUTF-8（`LC_ALL=C.UTF-8`）にする。メモリが少ない環境では`--no-daemon --max-workers=2`。
4. CIと同じ確認：`gradle :app:testDebugUnitTest :app:lintRelease :app:assembleRelease`。配布版の確認だけなら、使い捨ての`keystore.properties`でデバッグ鍵を指す（コミットしない）。

