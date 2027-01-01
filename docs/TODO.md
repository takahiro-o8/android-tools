# 引き継ぎ・残作業（全アプリ共通）

初めに共通 [AGENTS.md](../AGENTS.md)・[BUILD.md](BUILD.md) と対象アプリのAGENTS・README・SPEC・TODO・DEVLOG・DECISIONSを読む。このファイルには**未完了のことだけ**を書く（済んだことは各アプリのDEVLOG・DECISIONSとReleasesへ）。各アプリの正式版の番号は[Releases](#アプリ一覧)が正で、ここには書かない。

## 作業中

- File（起点 `85ea858`）・G widget+（起点 `4ed3020`）：共通部品 `1.5.0`・`core-updater`（サイレント自己更新）導入、および G widget+ の残作業一式（UI 刷新・旧分岐削除・Android 15+ 動的プレビュー・ワークフロー最新化）を実装〜正式公開（担当: AI、2027-01-01 オーナーGO済み）。
- **Limitless**（担当：Antigravity / 起点コミット：`0c21f58` / 実装・ローカル検証完了 `9f80d49`：ロック中通知のカラー丸ドット復活・使用中ライブ通知展開カードの案A刷新・AI Studioの応当日周期＆使い切り過去分除外＆RotateCookies 429対策。GitHub Actions 無料枠ペースメーカー超過につきオーナーへ正式公開の事前確認待ち）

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
- 残り2アプリ（File・G widget+、2026-12-29 オーナー指示）：次回の修正時に共通部品・共通Gradleプラグインを `1.5.0` 以上へ更新し、`app.simple:core-updater`（`AppUpdater.install`・`AutoUpdateSection`）を組み込む（Launcher は 2026-12-29、Voice Memory・Limitless は 2026-12-30 適用・公開済み。この件だけのために単独公開しない。File は転送・圧縮中ガードを付ける）。
- 残り1アプリ（G widget+、2026-12-20 オーナー指示）：次回の修正時に共通Gradleプラグイン（`app.simple.android-app`）および共通部品（`app.simple:core*`）を `1.5.0` 以上へ更新し、[DESIGN.md](DESIGN.md) の新方針（Material 3 Expressive テーマ、`SettingsScaffold`＋`TopAppBar` スクロール連動によるステータスバー非重なり、`SettingsSection` Segmented List、用途別選択 UI `SelectRow`/`SliderRow`/`CheckboxRow`/Connected Button Group 版 `ChoiceRow`）を適用する（Launcher・Limitless・Voice Memory は 2026-12-20〜21、File は 2026-12-25 適用済み。単独で公開ビルドは回さない）。あわせて G widget+ 固有の確認済み課題（`enableEdgeToEdge()`・`LargeTopAppBar` スクロール連動・`themes.xml`・`CrashLogSection`・モード切替・旧分岐削除・Android 15+ 動的プレビュー対応）も次回修正時に盛り込む。
- 共通基盤（`android-tools`）：Robolectric が API 37 に公式対応したタイミングで、[android-sdk.properties](../android-sdk.properties) の `MIN_SDK` を `35` → `37` へ引き上げ、共通部品・プラグインの新版を公開する（オーナーは Android 17 以上専用を了承済み）。
- 残り1アプリ（G widget+、2026-12-17 オーナー指示）：次回の修正時に共通ワークフロー参照 SHA を日付ベース採番（`yy.mm.dd` / `b,c,...`）対応版（`0d91c9c` 以降）へ更新する（Voice Memory は 2026-12-17、Limitless は 2026-12-18、Launcher は 2026-12-20、File は 2026-12-25 適用済み。この件だけのために単独公開しない）。
- 標準構成からの残り（JSONのkotlinx.serialization化・スレッドのコルーチン化）は Voice Memory に残る（Launcher・File・Limitless は完了）。保存の形を変えないことをテストで確かめてから1ファイルずつ。

## オーナーにお願いすること

- Limitlessの `auth-ux-overhaul` ブランチの削除（中身はすべてmainに入っている。2026-12-04確認。この開発環境からはブランチを消せない）。

## 作業環境の注意
- `gh api` や `gh run view <ID> --json status,conclusion,jobs` でActionsの実行結果・Releasesを読める。Actionsの完了監視に `gh run watch` は使わない（Fine-grainedトークンは `checks:read` 非対応で毎回 `403 Forbidden` が出るため、完了確認は `gh run view <ID> --json status,conclusion` や `gh api` を使う）。
- ローカルビルド：`bash scripts/setup-local-build.sh`（[BUILD.md](BUILD.md#ローカルでのビルドaiの開発環境)）。Maven Centralの429はGoogleのミラーで回避、`LC_ALL=C.UTF-8`、メモリ不足なら `--no-daemon --max-workers=2`。
- 最新の安定版の確認は Google Maven と Maven Central の `maven-metadata.xml` を読む。
- ブランチの削除と強制Pushはこの環境からはできない。
