# android-tools

全Androidアプリ・全開発AIの共通基盤。

- [AGENTS.md](AGENTS.md)：AI向けの作業ルール（最初に読む）
- [docs/BUILD.md](docs/BUILD.md)：ビルド・署名・版数・配布、新規アプリの立ち上げ
- [docs/DESIGN.md](docs/DESIGN.md)：Material 3・フォント・ウィジェット・設定の整合性
- [docs/LINE_MESSAGING.md](docs/LINE_MESSAGING.md)：LINE「AI通知Bot」の共通設定
- [docs/DECISIONS.md](docs/DECISIONS.md)：判断の記録

## 中身
- `.github/workflows/android-app.yml`：各アプリが呼ぶ共通ワークフロー
- `actions/build/`：署名・検証・公開・整理を行う共通Action
- `scripts/`：版数の採番、公開前の検証、Releaseの整理、新規アプリの鍵の作成・設定TXTの生成
- `templates/`：新規アプリ用のワークフロー・AGENTS.md・version.properties・gitignore

アプリIDと署名鍵はアプリごとに別で、共通化しない。
