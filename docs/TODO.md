# 引き継ぎ・残作業（全アプリ共通）

初めに共通 [AGENTS.md](../AGENTS.md)・[BUILD.md](BUILD.md) と対象アプリのAGENTS・README・SPEC・TODO・DEVLOG・DECISIONSを読む。このファイルには**未完了のことだけ**を書く（済んだことは各アプリのDEVLOG・DECISIONSとReleasesへ）。各アプリの正式版の番号は[Releases](#アプリ一覧)が正で、ここには書かない。

## 作業中

- **Voice Memory**（AI担当、2026-12-15 着手、起点 `4f0b851`）：ローカル全検査（単体テスト 93 件・lintRelease・assembleRelease・APK 検査）完了、正式公開ワークフロー実行のオーナー確認待ち。通知の1時間/明日まで停止（通知非表示）・共有受け取り強化・全バー24時間固定＆区切り時刻変更・記録しない時間帯（0〜6時 4B）・録音停止と裏処理の分離・手動要約後の自動再試行残り修正・Gemini Embedding意味検索（7A）・別途DLモデル削除（8C）・期間サマリカード（週/月/四半期/年）・スター・ソート・フィルタ・共通基盤1.3.4更新。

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
- 残り2アプリ（File・G widget+、2026-12-06 オーナー指示）：次回の修正時に共通Gradleプラグイン（`app.simple.android-app`）および共通部品（`app.simple:core*`）を `1.3.4` 以上へ更新する（Limitless は 2026-12-07 に `1.3.3`、Launcher は 2026-12-14 に `1.3.4` 取り込み済み、Voice Memory は 2026-12-15 に `1.3.4` 取り込み済み・公開待ち）。あわせて各アプリ固有の最新環境向け最適化（File の Play サービス版 ML Kit・旧 PDF 分岐削除・重複 `packaging` 削除、Voice Memory の AICore/Gemini Nano 及び LiteRT/NPU 検討、G widget+ の旧分岐削除・Android 15+ 動的プレビュー対応）をそれぞれの次回修正時に盛り込む。これらの件だけのために単独で公開ビルドは回さない。
- 共通基盤（`android-tools`）：Robolectric が API 37 に公式対応したタイミングで、[android-sdk.properties](../android-sdk.properties) の `MIN_SDK` を `35` → `37` へ引き上げ、共通部品・プラグインの新版を公開する（オーナーは Android 17 以上専用を了承済み）。
- 標準構成からの残り（JSONのkotlinx.serialization化・スレッドのコルーチン化・`SegmentedButton`→`ChoiceRow`置換）は Voice Memory に残る（Launcher・File・Limitless は完了）。保存の形を変えないことをテストで確かめてから1ファイルずつ。

## オーナーにお願いすること

- Limitlessの `auth-ux-overhaul` ブランチの削除（中身はすべてmainに入っている。2026-12-04確認。この開発環境からはブランチを消せない）。

## 作業環境の注意
- `gh api` でActionsの実行結果・Releasesを読める。
- ローカルビルド：`bash scripts/setup-local-build.sh`（[BUILD.md](BUILD.md#ローカルでのビルドaiの開発環境)）。Maven Centralの429はGoogleのミラーで回避、`LC_ALL=C.UTF-8`、メモリ不足なら `--no-daemon --max-workers=2`。
- 最新の安定版の確認は Google Maven と Maven Central の `maven-metadata.xml` を読む。
- ブランチの削除と強制Pushはこの環境からはできない。
