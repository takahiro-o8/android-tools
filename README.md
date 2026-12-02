# android-tools

全Androidアプリ・全開発AIの共通基盤。

## アプリ一覧

| アプリ | 内容 | 最新版 |
|---|---|---|
| Launcher | ホームアプリ | [Releases](https://github.com/takahiro-o8/launcher/releases/latest) |
| Limitless | AIサービス・通信量などの利用枠をウィジェットに出す | [Releases](https://github.com/takahiro-o8/limitless/releases/latest) |
| G widget+ | スプレッドシート・ドキュメント・PDF・画像・ウェブページをウィジェットに出す | [Releases](https://github.com/takahiro-o8/g-widget/releases/latest) |
| File | ファイル管理・ビューアー | [Releases](https://github.com/takahiro-o8/file/releases/latest) |
| LinkAutoDL | 共有したリンクのファイルを自動でダウンロード | [Releases](https://github.com/takahiro-o8/link-auto-dl/releases/latest) |
| Voice Memory | 録音と文字起こし・要約（端末内で処理） | [Releases](https://github.com/takahiro-o8/voice-memory/releases/latest) |

アプリのリポジトリは非公開なので、リンクを開くにはGitHubにログインしておく。

## Obtainiumで全アプリを自動更新する
1. GitHubで個人アクセストークン（Fine-grained）を作る。対象リポジトリは上の6つ、権限は「Contents: Read-only」だけ。
2. Obtainiumの設定 →「GitHub」の「Personal Access Token」に貼る。
3. Obtainiumで「アプリを追加」→ 上の各リポジトリのURL（例：`https://github.com/takahiro-o8/launcher`）を入れて追加する。
4. 以後、正式版が公開されるとObtainiumが通知し、そのまま更新できる。

## 中身
- [AGENTS.md](AGENTS.md)：AI向けの作業ルール（最初に読む）
- [docs/BUILD.md](docs/BUILD.md)：ビルド・署名・版数・配布、共通部品ライブラリ、ライブラリの自動更新、新規アプリの立ち上げ
- [docs/DESIGN.md](docs/DESIGN.md)：Material 3・フォント・ウィジェット・設定と表示の整合性
- [docs/LINE_MESSAGING.md](docs/LINE_MESSAGING.md)：LINE「AI通知Bot」の共通設定
- [docs/DECISIONS.md](docs/DECISIONS.md)：判断の記録
- [docs/TODO.md](docs/TODO.md)：残作業（標準構成への移行の進み具合）
- `.github/workflows/android-app.yml`：各アプリが呼ぶビルド・公開の共通ワークフロー
- `.github/workflows/dependency-update.yml`：Dependabotの更新を検査して取り込む共通ワークフロー
- `.github/workflows/library.yml`：共通部品ライブラリのビルドと公開
- `actions/build/`：署名・検証・公開・整理を行う共通Action
- `library/`：共通部品ライブラリ（`app.simple:core`・`app.simple:core-widget`）
- `scripts/`：版数の採番、公開前の検証、Releaseの整理と変更内容、新規アプリの鍵の作成・設定TXTの生成
- `templates/`：新規アプリ用のワークフロー・Dependabot設定・AGENTS.md・version.properties・gitignore

アプリIDと署名鍵はアプリごとに別で、共通化しない。
