# 引き継ぎ・残作業（全アプリ共通）

初めに共通 [AGENTS.md](../AGENTS.md)・[BUILD.md](BUILD.md) と対象アプリのAGENTS・README・SPEC・TODO・DEVLOG・DECISIONSを読む。このファイルには**未完了のことだけ**を書く（済んだことは各アプリのDEVLOG・DECISIONSとReleasesへ）。各アプリの正式版の番号は[Releases](#アプリ一覧)が正で、ここには書かない。

## 作業中

- 2026-12-04 共通基盤の整理（オーナーGO「すすめて」）：android-tools 側は完了（共通Gradleプラグイン・`android-sdk.properties`・共通部品1.3.1・Dependabot・自動取り込みの検査・文書）。全5アプリの変更は main に入れ済み（G widget+ 61abb2b、Launcher 511f160→35c2b0c、Limitless 47c5fc9、Voice Memory bd7fef6→79e320a、File ecb9ff6→22af88d）。各アプリともローカルで単体テスト・lint・配布版ビルドが通り、前の正式版とアプリID・権限・部品・同梱ファイルが同じ。Voice Memory（2026-12-05）・Launcher（2026-12-06）・G widget+（2026-12-06、網羅的不具合修正・改善と合わせて公開）・File（2026-12-06、網羅的不具合修正・改善・標準構成仕上げと合わせて公開）は正式公開済み。**残り：Limitless の正式公開**（下記の全面改修と合わせて1回で公開予定）。
- 2026-12-07 Limitless 全面改修・不具合修正・リファクタリング（担当: AI・オーナーGO「全部一気に開発開始」・起点 `804033f`・`main`直接開発）：ユーザー補助廃止（案A）・ウィジェット文字サイズ統一（案1+2）・共通基盤1.3.3最適化・点検不具合4件修正・OkHttp統一・コルーチン化・`core-prefs`移行・`kotlinx.serialization`化・巨大ファイル分割・`docs/SPEC.md`整備を実施中。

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
- 全5アプリ（2026-12-06 オーナー指示）：次回の修正時に共通Gradleプラグイン（`app.simple.android-app`）および共通部品（`app.simple:core*`）を `1.3.3` 以上へ更新する（配布APKの内部圧縮 `jniLibs`/`dex` の `useLegacyPackaging = true`・`arm64-v8a` 限定・`minSdk = 35`・`localeFilters` 日本語/英語限定・`org/bouncycastle/pqc/**` 除外が自動適用される）。あわせて各アプリ固有の最新環境向け最適化（File の Play サービス版 ML Kit・旧 PDF 分岐削除・重複 `packaging` 削除、Voice Memory の重複 ABI 記述削除・AICore/Gemini Nano 及び LiteRT/NPU 検討、Launcher の旧分岐削除・画像 AVIF/WebP 化、G widget+ / Limitless の旧分岐削除・Android 15+ 動的プレビュー対応、Limitless の `@Config(sdk = [34])`→`[35]` 更新）をそれぞれの次回修正時に盛り込む。これらの件だけのために単独で公開ビルドは回さない。
- 共通基盤（`android-tools`）：Robolectric が API 37 に公式対応したタイミングで、[android-sdk.properties](../android-sdk.properties) の `MIN_SDK` を `35` → `37` へ引き上げ、共通部品・プラグインの新版を公開する（オーナーは Android 17 以上専用を了承済み）。
- Voice Memory：設計確定済み・別AI実装待ち（2026-12-05）。外部 AI との往復連携（指示プロンプト＋行番号付き全文のコピー／共有、貼り付け＆Android共有からの取り込み、JSON＋自由文フォールバック、メニュー整理）と Gemini API 枯渇まわりの改善（429詳細理由表示、実在モデル優先3択、枯渇時の日付画面カード導線）。詳細設計は `voice-memory` の `docs/TODO.md`・`docs/DECISIONS.md`。
- Limitless：GO待ち（2026-12-05）。PayPay 利用制限の解消のため、ユーザー補助サービスおよびフロートの自動位置調整を廃止する（案A）。詳細は limitless の docs/TODO.md。
- 標準構成からの残り（JSONのkotlinx.serialization化・スレッドのコルーチン化）が Limitless・Voice Memory にある（Launcher・File は完了）。保存の形を変えないことをテストで確かめてから1ファイルずつ。
- 各アプリの `SegmentedButton` 直書き（Limitless・Voice Memory に5〜6か所ずつ。Launcher・File は完了）は共通部品の `ChoiceRow` と同じ見た目。画面を触るときに置き換える。

## オーナーにお願いすること

- Limitlessの `auth-ux-overhaul` ブランチの削除（中身はすべてmainに入っている。2026-12-04確認。この開発環境からはブランチを消せない）。

## 作業環境の注意
- `gh api` でActionsの実行結果・Releasesを読める。
- ローカルビルド：`bash scripts/setup-local-build.sh`（[BUILD.md](BUILD.md#ローカルでのビルドaiの開発環境)）。Maven Centralの429はGoogleのミラーで回避、`LC_ALL=C.UTF-8`、メモリ不足なら `--no-daemon --max-workers=2`。
- 最新の安定版の確認は Google Maven と Maven Central の `maven-metadata.xml` を読む。
- ブランチの削除と強制Pushはこの環境からはできない。
