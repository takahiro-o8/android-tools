# 引き継ぎ・残作業（全アプリ共通）

初めに共通 [AGENTS.md](../AGENTS.md)・[BUILD.md](BUILD.md) と対象アプリのAGENTS・README・SPEC・TODO・DEVLOG・DECISIONSを読む。このファイルには**未完了のことだけ**を書く（済んだことは各アプリのDEVLOG・DECISIONSとReleasesへ）。各アプリの正式版の番号は[Releases](#アプリ一覧)が正で、ここには書かない。

## 作業中

- 2026-12-04 共通基盤の整理（オーナーGO「すすめて」）：android-tools 側は完了（共通Gradleプラグイン・`android-sdk.properties`・共通部品1.3.1・Dependabot・自動取り込みの検査・文書）。全5アプリの変更は main に入れ済み（G widget+ 61abb2b、Launcher 511f160、Limitless 47c5fc9、Voice Memory bd7fef6→8c0b55b、File ecb9ff6）。各アプリともローカルで単体テスト・lint・配布版ビルドが通り、前の正式版とアプリID・権限・部品・同梱ファイルが同じ。G widget+ は新しい共通ワークフロー（07f60ec）での検証ビルドも成功。Voice Memory は 2026-12-05 に正式公開済み。**残り：4アプリ（G widget+・Launcher・Limitless・File）の正式公開**。公開はリソースの確認（AGENTS.md）をとってから、各アプリで `gh workflow run build.yml --ref main -f publish=true`（1本10〜12分）。
- 2026-12-05 Voice Memory 要約の速度・精度両立＆3モード化・モデル3択厳選・会話区切り改善・再要約強化・運用改善（オーナーGO「開発開始」、起点 `6f1a96d`）：実装・ローカル全検査（単体テスト45件・lintRelease・assembleRelease・APK確認）完了、mainへPush済み。残り：オーナーのリソース確認後に正式公開（`publish=true`）。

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
- Launcher：GO待ち（2026-12-05）。検索バーのマイクが動かない件の直し方の案と、全体点検で見つかった不具合・変な動作の候補19件。詳細は launcher の docs/TODO.md。
- 標準構成からの残り（JSONのkotlinx.serialization化・スレッドのコルーチン化）が Launcher・Limitless・Voice Memory にある。保存の形を変えないことをテストで確かめてから1ファイルずつ。
- 各アプリの `SegmentedButton` 直書き（File・Limitless・Launcher・Voice Memory に5〜6か所ずつ）は共通部品の `ChoiceRow` と同じ見た目。画面を触るときに置き換える。

## オーナーにお願いすること

- Limitlessの `auth-ux-overhaul` ブランチの削除（中身はすべてmainに入っている。2026-12-04確認。この開発環境からはブランチを消せない）。

## 作業環境の注意
- `gh api` でActionsの実行結果・Releasesを読める。
- ローカルビルド：`bash scripts/setup-local-build.sh`（[BUILD.md](BUILD.md#ローカルでのビルドaiの開発環境)）。Maven Centralの429はGoogleのミラーで回避、`LC_ALL=C.UTF-8`、メモリ不足なら `--no-daemon --max-workers=2`。
- 最新の安定版の確認は Google Maven と Maven Central の `maven-metadata.xml` を読む。
- ブランチの削除と強制Pushはこの環境からはできない。
