# 引き継ぎ・残作業（全アプリ共通）

初めに共通 [AGENTS.md](../AGENTS.md)・[BUILD.md](BUILD.md) と対象アプリのAGENTS・README・SPEC・TODO・DEVLOG・DECISIONSを読む。このファイルには**未完了のことだけ**を書く（済んだことは各アプリのDEVLOG・DECISIONSとReleasesへ）。各アプリの正式版の番号は[Releases](#アプリ一覧)が正で、ここには書かない。

## 作業中

- **File**（担当：AI、着手日：2026-12-25、起点コミット：`924efa1`）：MailGates ワンタップ保存・Gmail IMAP 同一スレッドパスワード自動取得・自動解凍＆元書庫削除・自動オープン、共通基盤 `1.4.0`・Expressive 設定画面・日付版数ワークフロー・Play サービス版 ML Kit・旧 PDF 分岐削除の実装・ローカル全検証完了、正式公開ワークフロー確認待ち
- **Voice Memory**（担当：AI、着手日：2026-12-25、起点コミット：`24199a5`）：Gemini コピー復帰時のクリップボード自動取り込み根本修正・改善（`onWindowFocusChanged(true)`＋メインスレッド読み取り、`App.kt` 一本化、通知抑制、送信状態と対象 ID 永続化、複数コードブロック・書式ブレ対応、失敗時案内）
- **Limitless**（担当：AI、着手日：2026-12-25、起点コミット：`c75b5b6`）：ウィジェット即時直接反映（`GlanceRemoteViews`＋`AppWidgetManager.updateAppWidget` 直列合流化・リサイズ/テーマ/更新間隔統一）、タスク切り替え非表示修正（`WidgetActionActivity` の `taskAffinity` 分離＋直接起動）、案Aのウィジェット選択・非表示欄UI見直し（UI-1〜3）・保存原子化と永続化保証（B-1・B-2）


## アプリ一覧

| アプリ | リポジトリ | 正式版 |
|---|---|---|
| File | [file](https://github.com/takahiro-o8/file) | [Releases](https://github.com/takahiro-o8/file/releases/latest) |
| Voice Memory | [voice-memory](https://github.com/takahiro-o8/voice-memory) | [Releases](https://github.com/takahiro-o8/voice-memory/releases/latest) |
| Launcher | [launcher](https://github.com/takahiro-o8/launcher) | [Releases](https://github.com/takahiro-o8/launcher/releases/latest) |
| G widget+ | [g-widget](https://github.com/takahiro-o8/g-widget) | [Releases](https://github.com/takahiro-o8/g-widget/releases/latest) |
| Limitless | [limitless](https://github.com/takahiro-o8/limitless) | [Releases](https://github.com/takahiro-o8/limitless/releases/latest) |

LinkAutoDLはFileに統合済みでリポジトリは無い。

## 残作業（全アプリにまたがるもの）

各アプリだけの残作業はそのアプリの `docs/TODO.md`。
- 残り2アプリ（File・G widget+、2026-12-20 オーナー指示）：次回の修正時に共通Gradleプラグイン（`app.simple.android-app`）および共通部品（`app.simple:core*`）を `1.4.0` 以上へ更新し、[DESIGN.md](DESIGN.md) の新方針（Material 3 Expressive テーマ、`SettingsScaffold`＋`TopAppBar` スクロール連動によるステータスバー非重なり、`SettingsSection` Segmented List、用途別選択 UI `SelectRow`/`SliderRow`/`CheckboxRow`/Connected Button Group 版 `ChoiceRow`）を順次適用する（Launcher・Limitless・Voice Memory は 2026-12-20〜21 適用済み。単独で公開ビルドは回さない）。あわせて各アプリ固有の確認済み課題（File の `TopAppBar` スクロール連動・`ChoiceRow` 8 か所・Play サービス版 ML Kit・旧 PDF 分岐削除・重複 `packaging` 削除、G widget+ の `enableEdgeToEdge()`・`LargeTopAppBar` スクロール連動・`themes.xml`・`CrashLogSection`・モード切替・旧分岐削除・Android 15+ 動的プレビュー対応）もそれぞれの次回修正時に盛り込む。
- 共通基盤（`android-tools`）：Robolectric が API 37 に公式対応したタイミングで、[android-sdk.properties](../android-sdk.properties) の `MIN_SDK` を `35` → `37` へ引き上げ、共通部品・プラグインの新版を公開する（オーナーは Android 17 以上専用を了承済み）。
- 残り2アプリ（File・G widget+、2026-12-17 オーナー指示）：次回の修正時に共通ワークフロー参照 SHA を日付ベース採番（`yy.mm.dd` / `b,c,...`）対応版（`0d91c9c` 以降）へ更新する（Voice Memory は 2026-12-17、Limitless は 2026-12-18、Launcher は 2026-12-20 適用済み。この件だけのために単独公開しない）。
- 標準構成からの残り（JSONのkotlinx.serialization化・スレッドのコルーチン化）は Voice Memory に残る（Launcher・File・Limitless は完了）。保存の形を変えないことをテストで確かめてから1ファイルずつ。

## オーナーにお願いすること

- Limitlessの `auth-ux-overhaul` ブランチの削除（中身はすべてmainに入っている。2026-12-04確認。この開発環境からはブランチを消せない）。

## 作業環境の注意
- `gh api` や `gh run view <ID> --json status,conclusion,jobs` でActionsの実行結果・Releasesを読める。Actionsの完了監視に `gh run watch` は使わない（Fine-grainedトークンは `checks:read` 非対応で毎回 `403 Forbidden` が出るため、完了確認は `gh run view <ID> --json status,conclusion` や `gh api` を使う）。
- ローカルビルド：`bash scripts/setup-local-build.sh`（[BUILD.md](BUILD.md#ローカルでのビルドaiの開発環境)）。Maven Centralの429はGoogleのミラーで回避、`LC_ALL=C.UTF-8`、メモリ不足なら `--no-daemon --max-workers=2`。
- 最新の安定版の確認は Google Maven と Maven Central の `maven-metadata.xml` を読む。
- ブランチの削除と強制Pushはこの環境からはできない。
