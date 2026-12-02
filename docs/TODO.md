# 残作業（共通基盤と全アプリの標準構成への移行）

方針は`AGENTS.md`の「実装（全アプリ共通の標準構成）」、経緯は`DECISIONS.md`の2026-12-02。作業途中のものはアプリのブランチで進め、ブランチの検証ビルドが通ってからmainへ。

## アプリの移行
- [x] LinkAutoDL 0.4.0：標準構成・共通部品・Dependabot・表示モード設定の廃止（2026-12-02）
- [x] G widget+ 2.4.0（第1段）：共通部品・OkHttp・kotlinx.serialization・最新ライブラリ・R8・Dependabot（2026-12-02）
- [x] G widget+ 2.5.0（第2段）：設定をRoom・DataStoreへ、Hilt、描き直しと取得をコルーチンへ（2026-12-02）
- [ ] G widget+（残り）：Glance化の検証、`object`のクラス化、自動更新の予約情報をDataStoreへ（g-widget の `docs/TODO.md`）
- [x] File 1.5.1（第1段）：Kotlin 2.4.21・最新ライブラリ・共通部品・停止の記録・Dependabot、独自のビルド検査を廃止（2026-12-02）
- [ ] File（第2段）：Composeで書き直し（file の `docs/TODO.md` の順）
- [ ] Voice Memory：Composeで書き直し（録音データとDBの引き継ぎに注意）
- [ ] Limitless：Composeで書き直し、ウィジェットはGlance
- [ ] Launcher：Composeで書き直し（最後。他社ウィジェットの表示は旧方式の部品を埋め込む）

各アプリで行うこと：共通ワークフローの参照を最新に（`branches: ['**', '!dependabot/**']`、`id-token: write`）、`.github/dependabot.yml`と`dependencies.yml`、共通部品（`AppTheme`・`CrashLog`・`CrashLogSection`）、資料の基本セット、テーマ設定があれば廃止。

## オーナーにお願いすること
- 使い終わったブランチの削除（この開発環境からは削除できない）：launcher `codex/shared-widget-style`・`next`、limitless `codex/copilot-floating-adaptive`・`codex/material3-shared-policy-20261106`、file `codex/file-version-guard`・`codex/shared-widget-style`・`codex/verify-release-signing`、android-tools `codex/shared-widget-style`、link-auto-dl `standard`、g-widget `standard`、file `standard`

## 保留
- 署名方式の統一（File・Voice Memoryの1-Secret方式を従来方式へ）：鍵を開くパスワードがSecretから導出されていて、オーナーが元のSecretの値を持っていないと移せない。持っていれば移行できる
- Fileのビルド設定の`retired-application-ids`：旧IDの版がReleasesから消えたら削除
