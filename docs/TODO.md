# 引き継ぎ・残作業（全アプリ共通）

初めに共通 [AGENTS.md](../AGENTS.md)・[BUILD.md](BUILD.md) と対象アプリのAGENTS・README・SPEC・TODO・DEVLOG・DECISIONSを読む。このファイルには**未完了のことだけ**を書く（済んだことは各アプリのDEVLOG・DECISIONSとReleasesへ）。各アプリの正式版の番号は[Releases](#アプリ一覧)が正で、ここには書かない。

## 作業中

- 2026-12-04 共通基盤の整理（オーナーGO「すすめて」）：android-tools 側は完了（共通Gradleプラグイン・`android-sdk.properties`・共通部品1.3.1・Dependabot・自動取り込みの検査・文書）。全5アプリの変更は main に入れ済み（G widget+ 61abb2b、Launcher 511f160、Limitless 47c5fc9、Voice Memory bd7fef6→79e320a、File ecb9ff6）。各アプリともローカルで単体テスト・lint・配布版ビルドが通り、前の正式版とアプリID・権限・部品・同梱ファイルが同じ。G widget+ は新しい共通ワークフロー（07f60ec）での検証ビルドも成功。Voice Memory は 2026-12-05 に正式公開済み。**残り：4アプリ（G widget+・Launcher・Limitless・File）の正式公開**。公開はリソースの確認（AGENTS.md）をとってから、各アプリで `gh workflow run build.yml --ref main -f publish=true`（1本10〜12分）。
- 2026-12-05 Launcher 不具合修正・標準構成仕上げ（担当 Antigravity、オーナーGO、起点 `6d849eb`→`35c2b0c`）：不具合 0・1〜10・12〜16・18〜37、SearchSuggest コルーチン化、JSON の kotlinx.serialization 化、`SegmentedButton` の `ChoiceRow` 化を `main` へ反映し、ローカルで単体テスト 110 件・`lintRelease`・`assembleRelease`・APK 比較を通過（対象外：11・17）。**残り：オーナーのリソース確認後に正式公開（`publish: true`、1回10〜12分目安）。**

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
- Voice Memory：設計確定済み・別AI実装待ち（2026-12-05）。外部 AI との往復連携（指示プロンプト＋行番号付き全文のコピー／共有、貼り付け＆Android共有からの取り込み、JSON＋自由文フォールバック、メニュー整理）と Gemini API 枯渇まわりの改善（429詳細理由表示、実在モデル優先3択、枯渇時の日付画面カード導線）。詳細設計は `voice-memory` の `docs/TODO.md`・`docs/DECISIONS.md`。
- Launcher：不具合修正・標準構成仕上げは `main` 反映・ローカル検証済み（正式公開の確認待ち）。対象外の 11・17 のみ残作業（詳細は launcher の `docs/TODO.md`）。
- Limitless：GO待ち（2026-12-05）。PayPay 利用制限の解消のため、ユーザー補助サービスおよびフロートの自動位置調整を廃止する（案A）。詳細は limitless の docs/TODO.md。
- 標準構成からの残り（JSONのkotlinx.serialization化・スレッドのコルーチン化）が Limitless・Voice Memory にある（Launcher は完了）。保存の形を変えないことをテストで確かめてから1ファイルずつ。
- 各アプリの `SegmentedButton` 直書き（File・Limitless・Voice Memory に5〜6か所ずつ。Launcher は完了）は共通部品の `ChoiceRow` と同じ見た目。画面を触るときに置き換える。

## オーナーにお願いすること

- Limitlessの `auth-ux-overhaul` ブランチの削除（中身はすべてmainに入っている。2026-12-04確認。この開発環境からはブランチを消せない）。

## 作業環境の注意
- `gh api` でActionsの実行結果・Releasesを読める。
- ローカルビルド：`bash scripts/setup-local-build.sh`（[BUILD.md](BUILD.md#ローカルでのビルドaiの開発環境)）。Maven Centralの429はGoogleのミラーで回避、`LC_ALL=C.UTF-8`、メモリ不足なら `--no-daemon --max-workers=2`。
- 最新の安定版の確認は Google Maven と Maven Central の `maven-metadata.xml` を読む。
- ブランチの削除と強制Pushはこの環境からはできない。
