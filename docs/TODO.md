# 引き継ぎ・残作業（全アプリ共通）

初めに共通 [AGENTS.md](../AGENTS.md)・[BUILD.md](BUILD.md) と対象アプリのAGENTS・README・SPEC・TODO・DEVLOG・DECISIONSを読む。このファイルには**未完了のことだけ**を書く（済んだことは各アプリのDEVLOG・DECISIONSとReleasesへ）。各アプリの正式版の番号は[Releases](#アプリ一覧)が正で、ここには書かない。

## 作業中

- **android-tools（共通基盤）・Launcher**（担当: Antigravity / 着手範囲: `DESIGN.md` を Material 3 Expressive・Android 17〜18 基準へ改定、`app.simple:core` `1.4.0` で Expressive テーマ・Segmented List・Connected Button Group・`SelectRow` / `SliderRow` / `CheckboxRow` / `ActionRow`・`SwitchRow` 全体タップ対応を実装し、Launcher 全設定画面へ適用＋ステータスバー重なり解消＋共通ワークフロー SHA 更新 / 起点コミット: android-tools `7281731`・launcher `caf24d7`）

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
- 残り2アプリ（File・G widget+、2026-12-06 オーナー指示）：次回の修正時に共通Gradleプラグイン（`app.simple.android-app`）および共通部品（`app.simple:core*`）を `1.3.4` 以上へ更新する（Launcher は 2026-12-14、Voice Memory は 2026-12-15、Limitless は 2026-12-18 に `1.3.4` 取り込み済み）。あわせて各アプリ固有の最新環境向け最適化（File の Play サービス版 ML Kit・旧 PDF 分岐削除・重複 `packaging` 削除、Voice Memory の AICore/Gemini Nano 及び LiteRT/NPU 検討、G widget+ の旧分岐削除・Android 15+ 動的プレビュー対応）をそれぞれの次回修正時に盛り込む。これらの件だけのために単独で公開ビルドは回さない。
- 共通基盤（`android-tools`）：Robolectric が API 37 に公式対応したタイミングで、[android-sdk.properties](../android-sdk.properties) の `MIN_SDK` を `35` → `37` へ引き上げ、共通部品・プラグインの新版を公開する（オーナーは Android 17 以上専用を了承済み）。
- 残り3アプリ（File・G widget+・Launcher、2026-12-17 オーナー指示）：次回の修正時に共通ワークフロー参照 SHA を日付ベース採番（`yy.mm.dd` / `b,c,...`）対応版へ更新する（Voice Memory は 2026-12-17 先行適用、Limitless は 2026-12-18 適用済み。この件だけのために単独公開しない）。
- 標準構成からの残り（JSONのkotlinx.serialization化・スレッドのコルーチン化・`SegmentedButton`→`ChoiceRow`置換）は Voice Memory に残る（Launcher・File・Limitless は完了）。保存の形を変えないことをテストで確かめてから1ファイルずつ。

## オーナーにお願いすること

- Limitlessの `auth-ux-overhaul` ブランチの削除（中身はすべてmainに入っている。2026-12-04確認。この開発環境からはブランチを消せない）。

## 作業環境の注意
- `gh api` でActionsの実行結果・Releasesを読める。
- ローカルビルド：`bash scripts/setup-local-build.sh`（[BUILD.md](BUILD.md#ローカルでのビルドaiの開発環境)）。Maven Centralの429はGoogleのミラーで回避、`LC_ALL=C.UTF-8`、メモリ不足なら `--no-daemon --max-workers=2`。
- 最新の安定版の確認は Google Maven と Maven Central の `maven-metadata.xml` を読む。
- ブランチの削除と強制Pushはこの環境からはできない。
