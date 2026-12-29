# アプリ名

最初に全アプリ共通ルール https://github.com/takahiro-o8/android-tools/blob/main/AGENTS.md を読む（取得できなければそう報告する）。

## このアプリ固有の事項
- アプリID：`APP_APPLICATION_ID`（変更しない）
- 署名鍵のエイリアス：`APP_ALIAS`、Secrets：`APP_KEYSTORE_BASE64_SECRET`・`APP_KEYSTORE_PASSWORD_SECRET`、証明書SHA-256：`APP_CERT_SHA256`。鍵はGitに置かない。
- 自動更新：共通部品 `app.simple:core-updater` を入れ、`Application.onCreate` で `AppUpdater.install(this, repo = "takahiro-o8/<repo>")`、設定画面に `AutoUpdateSection()` を置く。
- （アプリ固有の制約・注意をここに書く）
