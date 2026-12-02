# 引き継ぎメモ・残作業（2026-12-02 時点）

新しいチャット・別のAIはこのファイルから再開する。まず`AGENTS.md`（共通ルール）と`docs/BUILD.md`（ビルドの仕組み・ローカルでのビルド手順）を読む。

## 何をしているか
オーナーの指示（2026-12-02）：「外部ライブラリは使ってよい。独自ルールは極力廃止し、手間やリスクよりあるべき姿を優先」「全アプリをComposeで書き直す」「リポジトリは統合せずアプリごとに分ける」「LINE通知はやらない」「テーマ設定は持たず端末に合わせる」。
この計画（下の残作業）への着手のGOは受けている（2026-12-02「つづけて。ただしボイスメモリーは最後」）。各アプリ1本ずつ、作業用ブランチで進め、ブランチの検証ビルドが通ってからmainへ早送りで反映する（mainへのPushで正式版が公開される）。

標準構成（`AGENTS.md`の「実装」）：Compose + Material 3、単一Activity + Navigation Compose、ViewModel + StateFlow、Hilt、コルーチン、DataStore（設定）、Room（構造のあるデータ）、kotlinx.serialization、OkHttp、Coil、WorkManager、Glance（自作ウィジェット）、共通部品ライブラリ`app.simple:core`。

## 進み具合

| アプリ | 最新版 | 状態 | 共通ワークフローの参照 |
|---|---|---|---|
| LinkAutoDL | 0.4.0 | 標準構成に移行済み | ac8b802 |
| G widget+ | 2.5.0 | 移行済み（Room・DataStore・Hilt・コルーチン）。残りは下 | 8cd0c66 |
| File | 1.6.0 | 移行済み（Compose・単一Activity・Hilt・DataStore・コルーチン）。拡大画像・連続PDF・編集キャンバスはAndroidView埋め込み（Compose化は file の TODO） | 1dae32d |
| Voice Memory | 2.3.0 | 未着手 | 69e3d4a（旧） |
| Limitless | 4.1.0 | 第1段のみ（最新ライブラリ・停止の記録・R8・keystore.properties署名）。画面はViews、ウィジェットはRemoteViews | a5479e1 |
| Launcher | 4.4.1 | 未着手 | 69e3d4a（旧） |

共通基盤：最新コミット`b70cbcc`以降。共通部品ライブラリは1.2.0（`library/`、`maven`ブランチで公開）。

## 残作業（この順に）

### 1. Limitless：Composeで書き直し（第2段）
AIサービス・通信量などの利用枠をウィジェットに出す（約7,500行、テスト60本）。第1段（4.1.0）は済み。残りと一時的に外したテスト6件は limitless の`docs/TODO.md`。第2段＝画面のCompose化、第3段＝ウィジェットのGlance化（オーナーのGOあり「第二段実施。完了後に3弾実施」）。進め方の具体案（行き先・残す入口・DataStoreへ移す設定と移さない設定・テストの置き換え）は limitless の`docs/TODO.md`に書いてある。ウィジェットはGlance＋共通部品`core-widget`の`WidgetText`。認証情報は端末内で暗号化、未取得と0を区別、異なる利用枠を合算しない。署名は4.1.0から共通の`keystore.properties`方式（鍵・Secretは従来どおり）。

### 2. Launcher：Composeで書き直し
ホームアプリ（約11,400行）。落ちると電話が使えないので最も慎重に。「外部ライブラリを使わない」ルールはオーナー指示で廃止済み。他社ウィジェットの表示（`AppWidgetHostView`）は`AndroidView`で埋め込む。停止の記録と安全モードは共通部品の`CrashLog`へ置き換える。注意事項は launcher の`AGENTS.md`。

### 3. G widget+ の残り（急がない）
g-widget の`docs/TODO.md`：Glance化の検証（ADR-0039の画像方式を保てるか確かめてから）、`Store`・`Cache`・`Net`などの`object`をHiltで受け渡すクラスに、自動更新の予約情報をDataStoreへ。

### 4. Voice Memory：Composeで書き直し（オーナー指示で最後）
録音・文字起こし・要約を端末内で行う（約9,400行）。録音データとSQLiteのDBの引き継ぎが最重要（原音を上書きしない、DBは追加型で移行、旧録音と訂正前の全文を保持）。DBはRoomへ移すが、既存の表をそのまま読めるように移行を書く。利用者との約束（外部送信なし・録音中の通知など）は`AGENTS.md`と`docs/SPEC.md`。ビルドは2通り（`build.yml`と、開発環境でビルドしたAPKを署名する`sign-local.yml`）。

### 各アプリの移行で毎回やること
- File 1.6.0 の進め方が手本：外から開かれる入口は`activity-alias`で名前を保つ、SharedPreferencesは`SharedPreferencesMigration`で同じキーのままDataStoreへ、画面を直接触るRobolectricテストはViewModelのテストへ置き換え（`SavedStateHandle(route = …)`は`navigation-testing`）、手作りのビューはまず`AndroidView`
- `.github/workflows/build.yml`：トリガーを`branches: ['**', '!dependabot/**']`、`permissions`に`id-token: write`、`uses:`を最新の共通基盤のSHAに（`tools-ref`は不要）
- `.github/dependabot.yml`と`.github/workflows/dependencies.yml`（`templates/`から）
- Kotlinの版はComposeのプラグイン2.4.21で決める。compileSdkは37.2（Compose BOM 2026.11のため）
- 共通部品：`CrashLog.install`、`AppTheme`、設定画面に`CrashLogSection`。アプリ内のテーマ設定は廃止
- 配布版はR8で縮小。`getIdentifier`など名前で探すリソースは縮小で消えるので`res/raw/keep.xml`で残し、配布版APKで残っているか確かめる（Limitlessで発生）。lintと単体テストが通ること（ローカルで`gradle :app:testDebugUnitTest :app:lintRelease :app:assembleRelease`）
- 資料の基本セット（`AGENTS.md`の「資料の基本セット」）にそろえ、`DEVLOG.md`に記録。この表も更新する

## 作業環境の注意（Claude のクラウド環境）
- リポジトリは`add_repo`（書き込みが要るときは`access: push`）で追加し、`git clone --depth 1`。Pushは`git -c push.negotiate=true push`
- この環境からは**ブランチの削除ができない**（gitもAPIも拒否される）。使い終わったブランチはオーナーに削除を頼む
- `gh api`でActionsの実行結果・Releasesは読める。ブランチの検証ビルドの結果も同じく確認できる
- ローカルビルド：`docs/BUILD.md`の「ローカルでのビルド」。Gradle 9.9.x と Android SDK 37.2 を入れ、Maven Centralの429はGoogleのミラーで回避、`LC_ALL=C.UTF-8`、メモリ不足なら`--no-daemon --max-workers=2`
- 最新の安定版の確認は Google Maven と Maven Central の`maven-metadata.xml`を読む

## オーナーにお願いすること
- 使い終わったブランチの削除：launcher `codex/shared-widget-style`・`next`、limitless `codex/copilot-floating-adaptive`・`codex/material3-shared-policy-20261106`・`standard1`、file `codex/file-version-guard`・`codex/shared-widget-style`・`codex/verify-release-signing`・`standard`・`compose`、g-widget `standard`、link-auto-dl `standard`、android-tools `codex/shared-widget-style`
- （任意）File・Voice Memory の署名を標準の方式へそろえる場合：最初に登録したSecret（`FILE_SIGNING_PASSWORD`・`VOICE_MEMORY_SIGNING_PASSWORD`）の値が必要。無ければ今の方式のまま
