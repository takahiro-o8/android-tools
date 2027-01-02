# 判断の記録

古い順に並ぶ。後の項目が前の項目より優先する。置き換えられた部分には（→ 置き換え先）を付けてある。今の規則は [AGENTS.md](../AGENTS.md)・[BUILD.md](BUILD.md)・[DESIGN.md](DESIGN.md) が正。

## 2026-11-16 GitHub Actionsのリソース節約
- E2E/エミュレーターの実行・仕組み・手順書は全面撤去し、Git履歴以外には残さない。
- 既存アプリは現在の署名鍵を変更せず、mainのアプリ修正で署名済み正式APKだけを公開する。
- 新規アプリもE2Eテンプレートを持たず、署名・版数・APK検証の最小構成とする。

## 2026-11-03 全アプリのウィジェットと書体
ウィジェットは透明背景・システムのライト=黒文字／ダーク=縁取り付き白文字・Pixel標準フォントを共通とする。（→ 今の正本は DESIGN.md「ウィジェット」）

## 2026-11-16: 正式バージョンをx.y.zに統一

ユーザーの最新指示でビルド番号の接尾辞を廃止。公開済みAPKの検証済み履歴を元に3整数で比較し、パッチを自動更新する。内部versionCodeもGitHubの実行番号から独立させる。既存6アプリの基盤SHAを更新し、今回だけCIをスキップして次回の通常ビルドから適用。（→ 今の正本は BUILD.md「版数」）

## 2026-11-20: 全アプリで明示的GOまで開発しない

オーナーが「ゴーサインだすまで開発しないで。これはどのアプリも常に、今後も」と指示し、共通基盤へのルール整備を明示依頼。既存・新規・今後の全アプリと全AIの恒久ルールとして明文化（→ 今は AGENTS.md「開発はオーナーの明示的なGOを受けてから」）。ローカル編集もGO前は禁止し、不具合報告・改善要望・質問への回答・仕様同意から開発許可を推定しない。即時本番規則をGO後へ限定し、新規アプリ用AGENTSにも反映。今回は文書だけを更新し、アプリの開発・ビルド・配布は行わない。

## 2026-12-01 GitHubの利用方針

オーナーがGitHub利用を極力抑える一時方針を撤回。通常ビルド・固定署名・公開にActionsを利用できる。明示的GOとE2E廃止の規則を維持する。

## 2026-12-02 共通基盤の統合と保守的な記載の整理

オーナーが「共通基盤を統合し、廃止できる保守的な記載を減らす。全部推奨で」と指示。
- 文書を`AGENTS.md`・`docs/BUILD.md`・`docs/DESIGN.md`に統合し、APP_BUILD_POLICY・RELEASE_SAFETY・VERSIONING・SIGNING_BROWSER・MATERIAL_DESIGN・WIDGET_STYLE・PRINCIPLES・DEVELOPMENT_APPROVALを削除（内容は統合先へ。経緯はGit履歴）。
- 完了済みの移行メモ（Kotlin化の予告、`[skip ci]`での反映、11/16時点の実装状況・版数表）、撤回済みのGitHub利用抑制、鍵の旧経緯を削除。共通Actionが自動で守っている検査は「仕組みに任せ、回避しない」に集約。
- GOルールは維持し、次の点を整理：着手の意思があいまいなら確認する／GO前でも仕様書・TODO・判断記録・作業ログは更新してよい／実装前に未確定の仕様を質問する（launcherの記載を共通化）。
- 各アプリのワークフローを再利用ワークフロー`.github/workflows/android-app.yml`の呼び出しに統一（参照SHAも1つに）。この変更で各アプリの正式APKが1回ずつ発行されることをオーナーが了承。1-Secret方式の鍵作成はRun workflowからの明示実行だけにし、Push時のマーカーファイル経由は廃止。

## 2026-12-02 共通ワークフローの参照を1か所に／アプリID変更への対応

- 共通ワークフローがOIDCトークンの`job_workflow_sha`で自分自身のコミットを調べるようにし、各アプリは`uses:`のSHAだけを書けばよくした（呼び出し側に`id-token: write`が必要）。
- オーナーがFileのアプリIDからアカウント名を外すことを指示（旧版のデータは引き継がないことを了承）。公開済みAPKのアプリIDが違うと公開を止める検査はそのままにし、`retired-application-ids`に書いた旧IDの公開版だけを版数の比較から外せるようにした。
- 1-Secret方式の鍵作成からマーカーファイル経由の分岐を削除（Run workflowでの明示実行だけ）。

## 2026-12-02 標準構成への移行（独自ルールを極力廃止）

オーナーが「外部ライブラリは使ってよい。独自ルールは極力廃止し、手間やリスクよりあるべき姿を優先」「全アプリをComposeで書き直す」と指示。リポジトリは統合せず、アプリごとに分けたまま（AIの作業範囲・Release・Obtainiumがアプリごとに分かれ、失敗の影響も1アプリで止まるため）。
- 全アプリの標準構成：Compose + Material 3、単一Activity + Navigation、ViewModel + StateFlow、Hilt、コルーチン、DataStore、Room、kotlinx.serialization、OkHttp、Coil、WorkManager、Glance。
- 共通部品はこのリポジトリの`library/`でライブラリにし、`maven`ブランチ（raw.githubusercontent.com）から版番号付きで配る。公開リポジトリなので認証は不要。
- 公開前に単体テストとlintを必須にした。作業途中はブランチで進め、ブランチでは公開せずAPKを成果物に残す（→ ブランチの部分は 2026-12-03「原則main一本」で置き換え）。
- Release本文に前回の正式版からの変更（コミットの1行目）を載せ、CHANGELOGは持たない。
- ライブラリはDependabotが毎月まとめて更新し、検査に通れば自動で取り込む。
- テーマは常に端末に合わせ、アプリ内のテーマ設定は持たない。
- LINE通知（ビルド結果の通知）は行わない。

## 2026-12-02 引き継ぎ方針（続きに必要なことはすべてGitHubに残す）

オーナーが「今後全部、次の開発者が誰でも続きができるように、必要なことはGitHubに残すようにしよう」と指示。人・AIを問わず前の会話を知らない開発者が、GitHubだけを見て続きを進められるようにし、複数AIが入れ替わったり途中でリソース切れで止まったりしても安全に再開できるようにする。
- `AGENTS.md`に「引き継ぎ：続きに必要なことはすべてGitHubに残す」を明記。チャットや開発環境にしか無い情報は存在しないものとして扱う。
- 同じアプリを同時に複数AIで触らない。開始時は`git fetch --all`でリモートブランチを確認し、中断ブランチがあれば続きから引き継ぐ。
- （→ 作業用ブランチの部分は 2026-12-03「原則main一本」で置き換え）作業を始める前に作業用ブランチを作成・Pushし、`docs/TODO.md`に作業中ブランチと着手範囲を先に書いてPushする。
- 途中停止で成果が消えないよう、1画面・1機能など小さな区切りごとにこまめに作業用ブランチへコミット・Pushする（途中退避は`WIP:`コミット可）。
- オーナーの指示・選んだ案は日付と要旨を`docs/DECISIONS.md`に、進み具合・作業中ブランチ・残作業・確認依頼は`docs/TODO.md`に記録し、区切りごとにPushする。
- 先送り・見送りは理由と再開手順を書く。ローカルビルドの手順・準備スクリプト（`scripts/setup-local-build.sh`、`docs/BUILD.md`）もリポジトリに置く。

## 2026-12-02 LinkAutoDLのFileへの統合

オーナーの報告により、LinkAutoDLはFileに統合済みで、独立リポジトリは削除済み。以後はFileの一機能として扱い、独立アプリの進捗管理対象から外す。現存するアプリは引き続きアプリごとのリポジトリで管理する。
LINE通知は実施しない方針を維持し、残作業・引き継ぎのTODOには記載しない。

## 2026-12-02 オーナーの実機確認は残作業に含めない

オーナーの指示：実機確認は適宜行っているため、残タスクやTODOに挙げなくてよい。全アプリと共通基盤のTODOから通常のオーナー実機確認項目を除外する。未確認の機能を確認済みとみなさず、必要な開発上の検証・移行条件は維持する。Launcherの旧`compose`ブランチはオーナーが削除済み（ブランチ一覧でも確認）。

## 2026-12-02 署名方式統一：File・Voice Memoryの新規鍵

オーナーは旧署名パスワードを保管しておらず、新しい鍵への切替・再インストールを了承。Voice Memoryの暗号化バックアップ取得済みとの報告。Launcher等と同様、アプリごとに独立した鍵をBase64とパスワードのActions Secretsで管理する方式に統一する。旧鍵の復号・移行は省略し、新しい証明書指紋を固定して検証する。アプリIDは維持。新APKの公開成功までは旧設定・Secret・APKを保持し、Voice Memoryは再インストール後にバックアップから復元する。秘密鍵・パスワードはGitやログに出さず、オーナー側で直接Secretへ登録する。現時点では新Secret登録待ちで、ビルド設定・署名鍵の切替は未実施。

## 2026-12-03 旧署名方式の終了
File 1.6.2とVoice Memory 2.3.1を新規固定鍵で正式公開し、両者のSecrets署名を検証した。旧方式の現行参照がないことを確認し、bootstrap-signing.shとderive-signing-password.pyを現行ツリーから除去する。既存の固定SHAとGit履歴は保持し、他アプリの署名鍵・証明書は変更しない。

## 2026-12-03 開発担当の分離
オーナーは推奨順序の2（File残改善）・3（共通基盤仕上げ）のみをこのチャットで継続し、Launcher・G widget+・Limitless・Voice Memoryの個別開発は別のチャットまたはAIに引き継ぐと指示。Voice Memory全面標準化は最後。各担当の残作業は削除せず、既存の作業ブランチを保持する。


## 2026-12-03 原則main一本・検証と正式公開の分離
- オーナー指示：個人のための個人開発で、複数AIを使っても同一アプリを同時改修しない。従来の作業ブランチ作成・統合・削除を原則廃止し、mainへ直接コミット・Pushする。必要な例外、Dependabotの一時PR、配布専用mavenは維持。
- 通常Pushは署名付き検証のみ（→ 同日「無料枠の節約」で、通常Pushではビルドしないに変更）。完成時はmainで`[release] `件名のPushまたは`publish: true`の明示実行で全検査を経て公開する。GitHub接続で公開のみを要求する場合は`.release-request`を更新できる。Dependabotは取り込み後の検証にとどめる。新しい正式公開を伴わない移行とする。Limitlessの開発中ブランチは担当を尊重して触らず、統合前または次回着手前に切り替える。失敗時は修正またはrevert、強制Pushはしない。

## 2026-12-03 GitHub Actions無料枠の節約（通常Pushではビルドを起動しない）
- 背景：2026-12-01〜03の約2日半で非公開5アプリのActions消費が約975〜1,000分（Freeプラン月間枠$12.0＝2,000分の約50%）に達した。標準構成移行で1回あたり8〜13分に増加した状態で、開発途中のこまめなPushのたびにフルビルドが完走していたことが主因。
- オーナー指示（GO）：個人利用・複数AIによるバイブコーディング運用のため、リポジトリは非公開（Private）のまま維持し、**通常の途中PushではGitHub Actionsを起動せず、`[release] ` コミット（正式公開）と手動実行（`workflow_dispatch`）・Dependabotのみ実行する**方式へ切り替える。
- 仕組み：各アプリの`build.yml`で`on.push.branches: ['main']`とし、`jobs.apk.if`で`workflow_dispatch`またはmainの`[release] `コミットのみ実行する（条件外の通常Pushはランナーを起動せず0分消費）。`concurrency`は公開（`production-*`、`cancel-in-progress: false`）・手動検証（`verify-*`、`cancel-in-progress: true`）・通常Pushスキップ（`skip-<run_id>`、`cancel-in-progress: false`）に分離し、通常Pushが実行中の手動検証をキャンセルしないようにする。
- 適用範囲：`android-tools`のルール・文書・テンプレートおよび`file`・`g-widget`・`launcher`・`voice-memory`に適用。`limitless`は別AIの`auth-ux-overhaul`進行中のため触らず引き継ぐ。

## 2026-12-04 共通基盤の整理（ビルドの一元化・共通部品の追加・文書の掃除）
オーナーが全体の見直し（共通化と運用の課題）を依頼し、提案した①〜③を「すすめて」とGO。
- **ビルドの一元化**：全アプリの`app/build.gradle.kts`に約40行ずつコピーされ少しずつ違っていた共通部分（SDK・JDK・版数・署名・R8・テスト）を、共通Gradleプラグイン`app.simple.android-app`（`library/gradle-plugin`、共通部品と同じmavenブランチで配布）にまとめた。鍵が無いときの署名はデバッグ鍵にそろえた（アプリにより未署名だった）。
- **SDK・JDKの版を1か所に**：共通Action・自動取り込み・共通部品・ローカル準備・プラグインに散っていた版を`android-sdk.properties`に集めた。Gradleの版は各リポジトリのwrapperで決め（Dependabotが更新）、wrapperの無かったLimitless・Voice Memoryに追加。共通Actionはwrapperが無いと止まる。
- **バージョンカタログは入れない**：検討したが、各アプリの依存はDependabotが毎月まとめて最新にしているので版はそろっていく。共有のカタログを配るとDependabotが追えない形になるため見送り。構造の重複（上のプラグイン）だけを取り除く。
- **自動取り込みの検査を公開時と同じに**：`lintDebug`・`assembleDebug`で取り込んでいたため、公開時に初めてR8や`lintRelease`で失敗する恐れがあった。`lintRelease`・`assembleRelease`に変更。
- **android-tools自身のDependabot**：共通部品の依存・wrapperと、共通ワークフローが使うGitHub Actionsを毎月更新し、検査に通れば自動で取り込む（共通部品の版は上げないので公開はされない）。
- **共通部品1.3.0（署名の不具合を直した1.3.1を使う）**：Launcher・Voice Memoryで1文字も違わないコピーだった設定の写し（SnapshotPrefs・PrefsValues・Storesの中身）を`core-prefs`の`SnapshotStore`に。File・Voice Memoryで別々に書いていたダイアログを`core`に（Voice Memoryは「押したら閉じる」使い方の薄い包みだけ残す）。メニューの角丸（2026-12-04 オーナー選択の方式2b：角20dpの`AppDropdownMenu`、`shapes.extraSmall`は変えない）。LimitlessのSettingsFileは同じ役割だがAPIが違うため、置き換えはLimitlessのTODOへ。
- **未使用の経路の削除**：共通Actionの`signing-mode: env`（どのアプリも未使用、Limitlessの旧名`AI_USAGE_*`の名残）、Voice Memoryの`sign-local.yml`・`verify-local-sign.yml`（開発環境でビルドしたAPKを検査なしで公開する別経路、本番未使用）。
- **文書**：TODOは未完了だけ・版数やCI番号を書かない。CHANGELOG・RELEASE_NOTES・アプリごとの配布文書（Launcher RELEASE.md、Limitless SIGNING.md）を削除し、アプリ固有の値はAGENTS.mdへ。
- 実機確認はオーナーが行う。各アプリはローカルで単体テスト・lint・配布版ビルドを通し、公開済みAPKとアプリID・権限・部品・同梱ファイルが同じことを確かめてから正式公開する。

- 1.3.0 の共通Gradleプラグインは、CIが書く keystore.properties の絶対パスをルートとつなげてしまい、G widget+ の検証ビルドで署名に失敗した（公開はされていない）。1.3.1 で修正し、単体テストと、絶対パスの鍵での配布版ビルドで確認。

## 2026-12-05 GitHubのリソースを使う前に確認をとる
- 「公開して」を受けて5アプリの正式公開を同時に始めたところ、オーナーから「公開するとGitHubリソース食う？リソースやばいから食う前に確認してほしい」。5本とも途中で止め（公開はされていない）、オーナー指示でルールを追加。
- GOがあっても、GitHub Actionsを動かす操作（正式公開・検証ビルド・やり直し・ワークフローを起動するPush）の前に、どのリポジトリで何回・何分くらいかを示して確認をとる（→ 2026-12-26「GitHub Actions無料枠のペースメーカー自動判定を導入」で、ペースメーカー以下なら確認不要の自動実行へ改定）。2026-12-04の「GO後は公開まで一気に進める」は、この確認をはさむ形に変わる。

## 各AIの入口ファイル（2026-12-05、オーナー指示）
- オーナー「かくAIが最初に見るファイルに、そこから読みにいくべき共通のファイルを指示するように書き換えて」
- 全リポジトリ（android-tools・5アプリ）に `CLAUDE.md`・`GEMINI.md`・`.github/copilot-instructions.md` を同じ文面で置き、読む順（共通ルール `AGENTS.md` → 全アプリの引き継ぎメモ `docs/TODO.md` → そのリポジトリの `AGENTS.md`）だけを書く。各アプリの `AGENTS.md` の冒頭にも同じ読む順を書く。Codex・Cursor などは `AGENTS.md` を直接読む
- ルールの本文は `AGENTS.md` にだけ書き、入口ファイルには書き足さない（AIごとに内容がずれないように）

## 2026-12-06 配布APKの軽量化を共通Gradleプラグイン（1.3.2）へ集約
- 背景：全5アプリの配布APKサイズ（合計 85.4 MB）と圧縮方式を比較した結果、標準 `.apk` のまま内部圧縮（`jniLibs.useLegacyPackaging = true`・`dex.useLegacyPackaging = true`）と対象ABI限定（`arm64-v8a` のみ）の 3 設定を共通化することで、解凍不要・GitHub Actions 追加消費ほぼゼロのまま合計約 41.8 MB（約半減）まで削減できると確認。
- オーナー指示（GO）：3 設定すべてを共通基盤（`app.simple.android-app` 1.3.2）へ組み込み、各アプリは単独で再公開せず次回の修正時に盛り込む。
- 前提とトレードオフ：対象端末は 64bit ARM（Android 14+ の現行実機）限定とし、32bit 専用機・x86 エミュレーターは対象外。端末ストレージ消費は展開分（Voice Memory で +11 MB 程度、他アプリで +1〜3 MB 程度）増えるが、配布容量削減を優先する。
- 各アプリの反映：次回の修正時に共通 Gradle プラグイン（および共通部品）を `1.3.2` 以上へ更新し、重複する個別設定（File の `packaging`、Voice Memory の `abiFilters` / `jniLibs.excludes`）も整理する。

## 2026-12-06 最新実機・Android 17前提の最適化を共通基盤（1.3.3）と各アプリ次回修正へ反映
- オーナー指示（GO）：Android 17 以上・最新スペック／技術前提で提案した最適化（`minSdk` 引き上げ・言語リソース限定・BouncyCastle PQC 除外・File の Play サービス版日本語 OCR・旧 OS 分岐削除・Launcher 画像の AVIF/WebP 化・Voice Memory の Gemini Nano / LiteRT 検討・Android 15+ ウィジェット動的プレビュー）をすべて共通基盤および各アプリの次回修正から反映できるようにし、今このタイミングで非公開リポジトリの GitHub Actions 無料枠は消費しない。
- 共通基盤（`1.3.3`）へ先行反映した項目：`MIN_SDK=35`（`android-sdk.properties`）、`androidResources.localeFilters += listOf("ja", "en")`、`packaging.resources.excludes += setOf("org/bouncycastle/pqc/**")`。
- `MIN_SDK` をまず `35` とした理由：既存 5 アプリのコード内の OS 分岐はすべて API 35 未満向けであり `35` で全廃できる一方、単体テスト（Robolectric 4.18.1）の上限が API 36 のため、いきなり `37` にすると JVM 起動回帰テストが実行できなくなる。Robolectric が API 37 に対応したタイミングで `MIN_SDK=37` へ引き上げる。
- 各アプリの個別最適化（File の Play サービス版 ML Kit・旧 PDF 分岐削除、Launcher の画像 AVIF/WebP 化・旧分岐削除、G widget+ / Limitless の動的プレビュー・旧分岐削除、Limitless の `@Config(sdk = [34])` 更新、Voice Memory の AICore/Gemini Nano・LiteRT/NPU 検討）は、それぞれの次回修正時に盛り込むよう各 `docs/TODO.md` と共通 `docs/TODO.md` へ記録。


## 2026-12-10 Actions成果物の保存期間を7日に短縮
- 背景：成果物（検証ビルドのAPKなど）が5アプリ合計で約700MB残り、容量枠（500MB）を超えていた。オーナー指示で各リポジトリの成果物を名前ごとに最新1件だけ残して削除した。
- オーナー指示（GO）：保存期間も設定する。共通アクション `actions/build/action.yml` の `retention-days` を 14 → 7 にし、各アプリの共通ワークフロー参照SHAをこの版へ更新（文書・設定のみの [skip ci] Push で Actions は未使用）。

## 2026-12-14 共通部品 CrashLogSection を基本折りたたみ化（1.3.4）
- オーナー指示（GO）：「停止の記録は基本折りたたみ」。全アプリ共通の `app.simple.core.ui.CrashLogSection`（`1.3.4`）を初期状態折りたたみとし、見出し行タップで開閉する方式へ変更。
- 仕様：折りたたみ時は見出し行（「停止の記録」＋記録があるときは「記録あり」＋開閉矢印）の 1 行に収める。展開時は長いスタックトレースをスクロールせず操作できるよう「コピー」「消去」ボタンをログ本文の上に配置する。安全モード中のみ、折りたたみ中でも警告と「安全モードを終える」ボタンを常時表示する。
- 適用：Launcher 改修と同時に取り込み・検証。他アプリは次回の修正時に共通部品 `1.3.4` 以上へ更新して取り込む（この件だけのために単独公開しない）。

## 2026-12-17 正式バージョン表示名を日付ベース（yy.mm.dd + 同日b,c,...）へ移行
- オーナー指示（GO）：「yy.mm.ddとし、2回目3回目はb,c,...」「おすすめでビルドまで」。
- 仕様：日本時間（JST）の当日日付から `yy.mm.dd`（例：`26.12.17`）を自動採番し、同日 2 回目以降のみ `b`, `c`, ..., `z` を付与する（タグは従来統一で `v26.12.17` / `v26.12.17b`）。Android 内部番号 `versionCode` は従来どおり公開済み最大値 + 1 の連番を維持し、旧 `x.y.z` 版からの上書き更新互換と厳密な単調増加検査を保つ。
- 適用：まず Voice Memory から適用・公開し、他 4 アプリ（File・G widget+・Launcher・Limitless）は次回の修正時に共通ワークフロー参照 SHA を更新して順次追従する（この件だけのために単独公開しない）。

## 2026-12-20 デザイン方針の Material 3 Expressive（Android 17〜18 標準）刷新と共通部品 1.4.0
- 背景：Launcher 設定画面の実機スクリーンショットで、`SegmentedButton`（`ChoiceRow`）の 2 行折り返しによる高さ不揃い、`✓` 挿入による文字ズレ、均等幅 `FilterChip`（`ChipRow`）による文字見切れ、および `verticalScroll` 内側 `safeDrawingPadding` によるステータスバー重なりが発生。あわせて全 5 アプリと共通部品を点検し、旧 Material 3 のまま残っていた箇所を洗い出した。
- オーナー指示（GO）：案 A（用途別の標準部品使い分け）＋ステータスバー重なり解消を全アプリ共通の方針とし、`DESIGN.md` を Android 17〜18・Material 3 Expressive 標準へ改定したうえで、共通部品（`1.4.0`）と Launcher から先行実装する（他 4 アプリは次回修正時に取り込み）。
- 決定内容：
  - `AppTheme` を `MaterialExpressiveTheme`＋`MotionScheme.expressive()` へ移行。
  - `ChoiceRow` から非推奨の `SegmentedButton` を撤去し、Material 3 Expressive の Connected Button Group（`✓` 挿入なし・色と角丸の変化で選択を表現・高さ統一・1 行維持）へ刷新（短い 2〜3 択専用）。
  - 設定画面の共通部品として、`SettingsScaffold`（`Scaffold`＋`TopAppBar`＋スクロール連動でステータスバー非重なり）、`SettingsSection`（Pixel 設定標準の Segmented List：項目ごと独立角丸コンテナ・2dp 隙間）、`SelectRow`（現在値表示＋`ChoiceDialog`）、`SliderRow`（目盛り＋現在値バッジ）、`CheckboxRow`、`ActionRow` を追加し、`SwitchRow` を行全体タップ対応に修正、`CrashLogSection` の角丸も統一。
  - 既存の `Section`・`ChoiceRow`・`SwitchRow` のシグネチャ互換は維持し、他アプリが `1.4.0` へ上げた際に破壊的変更が起きないようにする。

## 2026-12-26 GitHub Actions無料枠のペースメーカー自動判定を導入
- 背景：2026-12-05 の「Actions 実行前に毎回オーナーへ確認する」ルールにより無料枠超過は防げていたが、GO 後に毎回確認の往復が発生していた。オーナーより「月間無料枠の消化率がペースメーカーを超えていない場合は自動でビルドまでやる仕組み」へ見直す方針提案があり、おすすめ設計で GO。
- 調査結果：AI 環境の GitHub 連携トークンでは公式 Billing API が `403 Resource not accessible by integration` で直接読めない一方、全アプリのワークフローは Ubuntu 単一ジョブ構成のため、`gh api` で所有する全非公開リポジトリの `runs` 一覧と有効 `artifacts` を並列取得するだけで、追加トークン不要・Actions 0 分消費・約 1〜3 秒・出力 4〜5 行の極小コストで高精度（1 回あたり 0〜+1 分の安全側見積もり）に集計できると確認。
- 決定内容：
  - 共通判定スクリプト `scripts/check-actions-budget.py` と単体テストを追加。
  - 判定条件（既定）：UTC 毎月 1 日リセット、ペースメーカー＝`経過日数 / 当月総日数`（日数切り上げ）、月間無料枠 2,000 分・安全上限 1,800 分（90%）・Artifacts 安全上限 400 MB（80%）、今回の予定分（1 回 12 分 × 回数）と進行中ランの見積もりを加算した予定後合計で評価。
  - `DECISION=AUTO_OK`（終了コード 0）なら GO 後の正式公開・手動検証ビルドを確認なしで自動実行し、完了報告に判定時点の消化率とペースメーカーを記載する。
  - `DECISION=CONFIRM_REQUIRED`（終了コード 1）または取得失敗・スクリプト未取得時は安全側で従来どおりオーナー確認をとる。GO 前に開発しない原則と「手元でできることは手元でやる」方針は維持する。

## 2026-12-29 全アプリ共通の GitHub Releases 連携サイレント自己更新（`app.simple:core-updater` 1.5.0）を導入
- 背景：外部アップデータに頼らず、既存 5 アプリおよび今後の新規アプリすべてで GitHub Releases の最新版を自動検知し、確認ダイアログなしで自己更新＋手動 1 タップ更新できる仕組みを導入したいというオーナー要望。
- オーナー指示（GO）：
  - 共通基盤（`android-tools/library/core-updater`）として独立モジュール化し、全アプリへ横展開・新規アプリへ標準装備する。
  - 定期更新は **15分おき・モバイル通信可（`NetworkType.CONNECTED`）・端末アイドル時（`setRequiresDeviceIdle(true)`）・低バッテリー除外**。`ETag`（`If-None-Match`）による `304 Not Modified` で API 消費と通信量を抑え、フォアグラウンド表示中およびアプリ固有ガード（`canInstallNow`）で操作中や録音中の強制再起動を防ぐ。
  - 自己更新の完了時（`ACTION_MY_PACKAGE_REPLACED`＋自己更新マーカー一致時）および確認待ちフォールバック時（バックグラウンドでの `STATUS_PENDING_USER_ACTION`）に通知を出す。
  - 既存 5 アプリは単独で修正・公開せず、次に開発するアプリから自然体で組み込む。
  - 対象 OS は引き続き Android 17 以上専用の方針（`core-updater` 本体には旧 OS 向け分岐を入れない。`MIN_SDK=37` への引き上げは Robolectric の API 37 正式安定版対応待ちを維持）。
- 設計の要点：
  - Private リポジトリ対応として、Fine-grained PAT（対象リポジトリ限定・`Contents: Read-only`）を Android Keystore（AES-256-GCM）で端末内暗号化して DataStore へ保存。APK ダウンロードは Assets API（`Accept: application/octet-stream`）の 302 リダイレクト先へ `Authorization` ヘッダーを外して取得する 2 段階方式。
  - 共通ビルドが出力する Release 本文の `Verified-APK` の `versionCode` を優先比較（フォールバックは `yy.mm.dd[b-z]`／旧 `x.y.z`）。コミット前に APK のアプリID・`longVersionCode`・署名証明書 SHA-256 を事前検証し、`PackageInstaller`（`USER_ACTION_NOT_REQUIRED`）＋明示的 `PendingIntent`（`FLAG_MUTABLE`）で適用する。
  - `UpdateCheckWorker` は DI 非依存の標準 `CoroutineWorker` とし、`HiltWorkerFactory` を使うアプリ（G widget+ 等）とも衝突せず組み込めるようにする。
  - 設定 UI は `DESIGN.md` 準拠の `AutoUpdateSection()` を 1 行で配置する構成（`CrashLog.install` / `CrashLogSection` と統一）。

## 2026-12-30 GitHub Actions 無料枠判定の 90%（1,800 分）安全上限を撤廃
- 背景：月末（28〜31 日）にペースメーカー（90.3%〜100%）を下回っている状態でも、90%（1,800 分）の安全上限で毎回 `CONFIRM_REQUIRED` となっていた。
- オーナー指示：「安全設計90%は今後不要」。
- 決定内容：`scripts/check-actions-budget.py` の既定 `safe_limit` を月間無料枠と同値（2,000 分＝100%）へ変更し、予定後合計がペースメーカー以下かつ月間無料枠（2,000 分）・Artifacts 安全上限（400 MB）以内であれば `DECISION=AUTO_OK` とする（`--safe-limit` を明示指定した場合の上書き互換は維持）。`AGENTS.md` と単体テストを更新。

## 2027-01-02 共通基盤の整備（Android 17専用化・Android 18+自動追従・完全自動アップデート・1.6.0 / v2タグ）
- 背景：Robolectric 4.18.1 以降で Android 17（API 37）に公式対応済みとなった一方、各アプリのテストに `@Config(sdk = [35/36])` が残り、共通ワークフロー参照 SHA も分裂、SDK 更新・共通部品公開も手動のままだった。さらに 2027-01-01 の Dependabot 一斉更新が全 5 アプリで失敗（Hilt `2.61` の `kotlin-metadata-jvm` 不整合、Kotlin `2.5.0` の `else` 前空白厳格化、`zip4j` API 変更）していた。
- オーナー指示（GO）：Android 17 以降専用（Android 18 正式版＋Robolectric 対応後は 18 専用へ自動移行）、依存・SDK 更新が全検査に通ったら正式 Release 公開（スマホ側 `core-updater` が自動適用）まで自動化、かつ今回はペースメーカーによらず共通基盤と全 5 アプリの追従・公開まで一括実施。
- 決定内容：
  - `android-sdk.properties` の `MIN_SDK` を `35` → `37` へ引き上げ、共通部品・プラグイン `1.6.0` を公開。
  - `AndroidAppPlugin` に `org.jetbrains.kotlin:kotlin-metadata-jvm` の自動下限整合を組み込み、Kotlin 最新化時に Hilt/Dagger のメタデータ版不足で止まらないようにした。
  - `scripts/check-android-sdk-update.py` と週次ワークフロー `.github/workflows/sdk-update.yml` を追加。Google 公式 SDK リポジトリ XML から正式安定版のみを監視し、メジャー昇格（例：Android 18 = API 38）は Build-Tools 安定版と Robolectric 対応（`android-all-instrumented`）が揃い `library/` 全検査に通った時点で `COMPILE_SDK`・`TARGET_SDK`・`MIN_SDK` を一括昇格して自動公開する。
  - `library.yml`・`dependabot-merge.yml`・`verify-scripts.yml` を拡張し、検査合格後に自動でパッチ採番・`maven` 公開・移動タグ `v2` の自動追従を行うようにした。全アプリのワークフロー参照を固定 SHA から `@v2` へ統一。
  - `dependency-update.yml` に `scripts/check-clean-for-auto-release.py` を組み込み、Dependabot PR が全検査に通った際、マージ前の `main` に未公開コード変更が無ければ自動で `build.yml (publish: true)` を起動して正式公開まで完結する（作業途中コードがある場合は誤公開防止で自動公開をスキップ。従来の重複 `publish: false` 検証ビルドは廃止）。
  - 全アプリのテストから固定の `@Config(sdk = [35/36])` を撤去し、Robolectric 既定（`targetSdk` 自動追従）へ統一。
