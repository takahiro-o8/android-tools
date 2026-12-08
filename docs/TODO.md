# 引き継ぎ・残作業（全アプリ共通）

初めに共通 [AGENTS.md](../AGENTS.md)・[BUILD.md](BUILD.md) と対象アプリのAGENTS・README・SPEC・TODO・DEVLOG・DECISIONSを読む。このファイルには**未完了のことだけ**を書く（済んだことは各アプリのDEVLOG・DECISIONSとReleasesへ）。各アプリの正式版の番号は[Releases](#アプリ一覧)が正で、ここには書かない。

## 作業中

- **Limitless**（担当：Antigravity AI、起点コミット：`0efb433`）：ウィジェット表記刷新・EWMA ペース予測・Android 16+ Live Updates ステータスバー通知の実装およびローカル検証（テスト 302 件・`lintRelease`・`assembleRelease`）完了。正式公開（GitHub Actions 1回）の事前リソース確認待ち。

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
- 残り4アプリ（File・Voice Memory・Launcher・G widget+、2026-12-06 オーナー指示）：次回の修正時に共通Gradleプラグイン（`app.simple.android-app`）および共通部品（`app.simple:core*`）を `1.3.3` 以上へ更新する（Limitless は 2026-12-07 に取り込み済み）。あわせて各アプリ固有の最新環境向け最適化（File の Play サービス版 ML Kit・旧 PDF 分岐削除・重複 `packaging` 削除、Voice Memory の重複 ABI 記述削除・AICore/Gemini Nano 及び LiteRT/NPU 検討、Launcher の旧分岐削除・画像 AVIF/WebP 化、G widget+ の旧分岐削除・Android 15+ 動的プレビュー対応）をそれぞれの次回修正時に盛り込む。これらの件だけのために単独で公開ビルドは回さない。
- 共通基盤（`android-tools`）：Robolectric が API 37 に公式対応したタイミングで、[android-sdk.properties](../android-sdk.properties) の `MIN_SDK` を `35` → `37` へ引き上げ、共通部品・プラグインの新版を公開する（オーナーは Android 17 以上専用を了承済み）。
- Voice Memory：設計確定済み・別AI実装待ち（2026-12-05）。外部 AI との往復連携（指示プロンプト＋行番号付き全文のコピー／共有、貼り付け＆Android共有からの取り込み、JSON＋自由文フォールバック、メニュー整理）と Gemini API 枯渇まわりの改善（429詳細理由表示、実在モデル優先3択、枯渇時の日付画面カード導線）。詳細設計は `voice-memory` の `docs/TODO.md`・`docs/DECISIONS.md`。
- 標準構成からの残り（JSONのkotlinx.serialization化・スレッドのコルーチン化・`SegmentedButton`→`ChoiceRow`置換）は Voice Memory に残る（Launcher・File・Limitless は完了）。保存の形を変えないことをテストで確かめてから1ファイルずつ。

## オーナーにお願いすること

- Limitlessの `auth-ux-overhaul` ブランチの削除（中身はすべてmainに入っている。2026-12-04確認。この開発環境からはブランチを消せない）。

## 作業環境の注意
- `gh api` でActionsの実行結果・Releasesを読める。
- ローカルビルド：`bash scripts/setup-local-build.sh`（[BUILD.md](BUILD.md#ローカルでのビルドaiの開発環境)）。Maven Centralの429はGoogleのミラーで回避、`LC_ALL=C.UTF-8`、メモリ不足なら `--no-daemon --max-workers=2`。
- 最新の安定版の確認は Google Maven と Maven Central の `maven-metadata.xml` を読む。
- ブランチの削除と強制Pushはこの環境からはできない。
