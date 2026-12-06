# 引き継ぎ・残作業（全アプリ共通）

初めに共通 [AGENTS.md](../AGENTS.md)・[BUILD.md](BUILD.md) と対象アプリのAGENTS・README・SPEC・TODO・DEVLOG・DECISIONSを読む。このファイルには**未完了のことだけ**を書く（済んだことは各アプリのDEVLOG・DECISIONSとReleasesへ）。各アプリの正式版の番号は[Releases](#アプリ一覧)が正で、ここには書かない。

## 作業中

- 2026-12-06 G widget+ の網羅的不具合修正・改善（担当: Antigravity、オーナーGO「君が全部推奨で実施。開発開始」、起点 `2dddca2` → 実装 `cde879d`）：優先度 高・中・低 の全項目実装・単体テスト48件・`lintRelease`・`assembleRelease`・現行 `v2.5.3` との APK 比較（アプリID・権限・部品完全一致）までローカル検証完了。**残り：オーナーのリソース確認後に正式公開**（未公開の共通基盤整理分もまとめて公開）。
- 2026-12-06 File の網羅チェックに伴う不具合修正・品質改善・標準構成仕上げ（オーナーGO「全部推奨で、一気に全部開発開始」、起点 `ee1db49` / 実装 `ecb9ff6`）：Wave 1（公開ブロッカー・致命的不具合）〜Wave 4（標準構成仕上げ・共通部品・文書整備）まで順次ローカル検証のうえ main へ反映し、完了後にリソース確認をとって正式公開する（詳細は `file/docs/TODO.md`・`file/docs/DECISIONS.md`）。
- 2026-12-04 共通基盤の整理（オーナーGO「すすめて」）：android-tools 側は完了（共通Gradleプラグイン・`android-sdk.properties`・共通部品1.3.1・Dependabot・自動取り込みの検査・文書）。全5アプリの変更は main に入れ済み（G widget+ 61abb2b、Launcher 511f160→35c2b0c、Limitless 47c5fc9、Voice Memory bd7fef6→79e320a、File ecb9ff6）。各アプリともローカルで単体テスト・lint・配布版ビルドが通り、前の正式版とアプリID・権限・部品・同梱ファイルが同じ。G widget+ は新しい共通ワークフロー（07f60ec）での検証ビルドも成功。Voice Memory（2026-12-05）・Launcher（2026-12-06）は正式公開済み。**残り：Limitless の正式公開、および G widget+・File（それぞれ上の改善完了後にまとめて正式公開）**。公開はリソースの確認（AGENTS.md）をとってから、各アプリで `gh workflow run build.yml --ref main -f publish=true`（1本10〜12分）。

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
- Limitless：GO待ち（2026-12-05）。PayPay 利用制限の解消のため、ユーザー補助サービスおよびフロートの自動位置調整を廃止する（案A）。詳細は limitless の docs/TODO.md。
- 標準構成からの残り（JSONのkotlinx.serialization化・スレッドのコルーチン化）が Limitless・Voice Memory・File（作業中）にある（Launcher は完了）。保存の形を変えないことをテストで確かめてから1ファイルずつ。
- 各アプリの `SegmentedButton` 直書き（File（作業中）・Limitless・Voice Memory に5〜6か所ずつ。Launcher は完了）は共通部品の `ChoiceRow` と同じ見た目。画面を触るときに置き換える。

## オーナーにお願いすること

- Limitlessの `auth-ux-overhaul` ブランチの削除（中身はすべてmainに入っている。2026-12-04確認。この開発環境からはブランチを消せない）。

## 作業環境の注意
- `gh api` でActionsの実行結果・Releasesを読める。
- ローカルビルド：`bash scripts/setup-local-build.sh`（[BUILD.md](BUILD.md#ローカルでのビルドaiの開発環境)）。Maven Centralの429はGoogleのミラーで回避、`LC_ALL=C.UTF-8`、メモリ不足なら `--no-daemon --max-workers=2`。
- 最新の安定版の確認は Google Maven と Maven Central の `maven-metadata.xml` を読む。
- ブランチの削除と強制Pushはこの環境からはできない。
