# ビルド・署名・配布（全アプリ共通）

## 流れ
Push（アプリ本体・ビルド設定が変わったときだけ。Markdownだけの変更では走らない）→ 各アプリの`build.yml`が共通ワークフロー`.github/workflows/android-app.yml`を呼ぶ → `actions/build`が単体テスト（`testDebugUnitTest`）・lint（`lintRelease`）・`assembleRelease` → 既存の固定鍵で署名 → 検証 →
- **main**：正式Releaseに公開し、最新3件より古いReleaseを削除する。本文には前回の正式版からのコミットの1行目が「変更内容」として載る。
- **main以外のブランチ**：公開しない。検証済みのAPKがその実行の成果物（Artifacts、14日保存）に残る。書き直しなど作業途中のものはブランチで進める。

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
- **従来方式**（Launcher・Limitless・G widget+・LinkAutoDL）：既存の鍵をSecrets（Base64とパスワード）で渡す。証明書SHA-256をワークフローに固定している。
- **1-Secret方式**（File・Voice Memory・新規アプリ）：パスワードで暗号化したPKCS12を非公開Gitの`signing/`に置き、パスワードだけをSecretにする。非公開リポジトリと強いパスワードが前提。
- アプリIDを変えるときは、旧IDを`retired-application-ids`に書く（旧IDの公開版は別アプリとして扱われ、3件保持の整理で順に消える）。端末では別アプリになるので、旧アプリのデータは引き継がれない。
- 鍵を失うと既存アプリへ上書き更新できない。オーナーは再インストールを許容しているので、鍵のバックアップは作らない。新しい鍵を作るのはオーナーが明示したときだけ。デバッグ鍵の本番配布や、別アプリの鍵の流用はしない。
- Secretsの値はGitHubの画面からもAPIからも読み出せない。推測しない。

## 新規アプリの立ち上げ
1. 非公開リポジトリを作り、[templates/workflows/build.yml](../templates/workflows/build.yml)を`.github/workflows/build.yml`にコピーして`APP_*`を置き換える。[templates/version.properties](../templates/version.properties)・[templates/gitignore.example](../templates/gitignore.example)・[templates/AGENTS.md](../templates/AGENTS.md)も使う。
2. AIが`scripts/generate-new-app-signing-txt.py --repo OWNER/NEWAPP --application-id APP_ID --output <リポジトリ外>/newapp-signing-setup.txt`で、Secretの名前・値（48文字）・登録手順を書いたTXTを作り、ファイルとしてオーナーに渡す。Gitやログには残さない。オーナーにパスワードを考えさせない。
3. オーナーがリポジトリの Settings → Secrets and variables → Actions に1件登録する。
4. Actions → Build APK → Run workflow で`initialize_new_key`を初回だけオンにする。鍵と証明書の指紋がコミットされ、最初のAPKが公開される。
5. 以後はmainへのPushだけで更新される。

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
各アプリに`.github/dependabot.yml`と`.github/workflows/dependencies.yml`（[templates/github/dependabot.yml](../templates/github/dependabot.yml)、[templates/workflows/dependencies.yml](../templates/workflows/dependencies.yml)）を置く。Dependabotが毎月1回、共通部品を含む全ライブラリをまとめて最新版にするPRを作り、共通ワークフロー`dependency-update.yml`が単体テスト・lint・ビルドを通したら自動で取り込み、正式ビルドを起動する。

## アプリ側のワークフロー
各アプリの`build.yml`は、トリガー（`branches: ['**', '!dependabot/**']`と`paths`）・`permissions`（`contents: write`と`id-token: write`）・`concurrency: production-${{ github.ref }}`（`cancel-in-progress: false`）を持ち、共通ワークフローを呼ぶだけ。

| 入力 | 内容 |
|---|---|
| `app-name` / `application-id` | APK名に使う名前 / 変えないアプリID（必須） |
| `key-alias` | 鍵のエイリアス。Secretで渡すときは空にしてSecret `KEY_ALIAS` |
| `expected-certificate` / `expected-certificate-file` | 証明書SHA-256（従来方式は値、1-Secret方式はファイル） |
| `keystore-file` | 1-Secret方式の鍵ファイル |
| `signing-mode` | `properties`（標準）か`env` |
| `initialize-new-key` | 1-Secret方式の鍵を初回だけ作る |
| `quality-checks` | 単体テストとlint（標準は`true`） |
| `retired-application-ids` | アプリIDを変えたときの旧ID。旧IDの公開版を版数の比較から外す |

Secrets：`KEYSTORE_PASSWORD`（必須）、`KEYSTORE_BASE64`・`KEY_PASSWORD`・`KEY_ALIAS`（必要なアプリだけ）。

共通ワークフローは`id-token: write`で自分自身のコミットを調べ、同じコミットの`actions/`と`scripts/`を使う。共通側を変えたら、各アプリの`uses:`の`@SHA`だけを新しいSHAに更新する。更新しない限り、各アプリの動きは変わらない。

## ローカルでのビルド（AIの開発環境）
Actionsを待たずに確かめたいときは、開発環境にGradleとAndroid SDKを入れてビルドできる。下の1〜3は`bash scripts/setup-local-build.sh`で一度に済む（このリポジトリを取得して実行。できた`~/android-env/g.sh`をアプリのリポジトリの中で`gradle`の代わりに使う）。
1. Gradle（`services.gradle.org`）と`commandlinetools`（`dl.google.com`）を取得し、`sdkmanager "platforms;android-37.2" "build-tools;37.0.0" "platform-tools"`。
2. Maven Centralが429を返す環境では、`~/.gradle/init.d/`の初期化スクリプトでGoogleのミラー（`https://maven-central.storage-download.googleapis.com/maven2/`）を先に使う。リポジトリには入れない。
3. 日本語のファイル名を扱うテストがあるので、ロケールはUTF-8（`LC_ALL=C.UTF-8`）にする。メモリが少ない環境では`--no-daemon --max-workers=2`。
4. CIと同じ確認：`gradle :app:testDebugUnitTest :app:lintRelease :app:assembleRelease`。配布版の確認だけなら、使い捨ての`keystore.properties`でデバッグ鍵を指す（コミットしない）。

