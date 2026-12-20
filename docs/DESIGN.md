# 画面・ウィジェット・設定の整合性（全アプリ共通）

Android 17〜18 世代の標準（Material 3 Expressive・Compose Material 3 1.5+）に従う。

## Material 3 Expressive（画面とテーマ）
- 画面は Compose の公式 Material 3 部品（`androidx.compose.material3`）で作り、全体を共通部品の `AppTheme`（`MaterialExpressiveTheme`＋`MotionScheme.expressive()`）で包む。
- 色はテーマのトークンで指定する。Dynamic Color で、ライトは白ベース、ダークは黒ベース。`AppTheme` は既定の前景色として `onSurface` を提供するが、背景は描かない（Launcher の壁紙透過を維持）。各画面の Surface、選択行、カード、半透明操作部、AndroidView の文字・検索強調は背景と対応する前景色を明示し、無効状態のコントラストも維持する。PDF・画像の原本色は変更しない。
- ライト・ダークは常に端末に合わせる。アプリ内にテーマ（ライト/ダーク/端末に合わせる）の設定は持たない。

## 画面構造・Edge-to-Edge・見切れ防止
- すべての Activity で `enableEdgeToEdge()` を明示する。
- 設定・一覧・詳細など通常の画面は、原則として共通部品の `SettingsScaffold`（または `Scaffold`＋`TopAppBar`＋スクロール連動 `scrollBehavior`）を使い、スクロール領域がステータスバー・ナビゲーションバーと重ならないようにする。`verticalScroll` の内側に `safeDrawingPadding()` を置かない（スクロール時に時計・システムアイコンと重なる原因）。
- 回転・分割画面・文字サイズ拡大でも文字が見切れない構成を原則とする。横幅を決め打ちした均等割り＋1行切り落とし（`weight(1f)`＋`maxLines = 1` による切捨て）は使わない。
- 操作できる領域は 48dp 以上。アイコンだけの操作には読み上げ名を付ける。状態（選択・押下・無効・エラー）を色だけで表さない。

## 設定・選択 UI の使い分け（Pixel 設定画面標準）
旧 `SegmentedButton` は Material 3 Expressive で非推奨のため使わない。用途ごとに標準部品を使い分ける：
- **セクションと行（Segmented List）**：設定セクションは共通部品の `SettingsSection` を使い、1 項目ごとに独立した角丸コンテナ（先頭の上角と末尾の下角を大きく丸め、項目間は 2dp 隙間）で並べる。各行は行全体のタップで反応させる。
- **独立したオン／オフ**：1 行ずつの `SwitchRow`（Pixel 風のチェック付きスイッチ、行全体タップ対応）または複数選択の `CheckboxRow`。横並びチップ（`FilterChip`）に長い設定項目を詰め込まない。
- **単一選択（長めの文言・4択以上）**：共通部品の `SelectRow`（現在値をサブテキスト表示し、タップで `ChoiceDialog` のラジオボタン一覧から選択）。
- **段階・強さ・数値の選択**：共通部品の `SliderRow`（目盛り＋現在値表示付き `Slider`）。
- **短い 2〜3 択（1行で余裕で収まるものだけ）**：共通部品の `ChoiceRow`（Material 3 Expressive の Connected Button Group。`✓` アイコンを後から差し込まず色と角丸の変化だけで選択を表し、高さ統一・文字ズレ無し）。
- **遷移・操作行**：共通部品の `ActionRow`（`ListItem`＋右端シェブロンアイコン）。
- **ダイアログ・メニュー・入力欄**：ダイアログは共通部品の `MessageDialog`・`ConfirmDialog`・`TextInputDialog`・`ChoiceDialog`・`ProgressDialog` を使う。メニューは共通部品の `AppDropdownMenu`（角 20dp、自前メニューも `MenuShape`）。入力欄は `TextFieldState` ベースの API を優先する。テーマの `shapes.extraSmall` は変えない。
- 内蔵ビューアー・権限の案内・エラー・処理中の画面も対象。同じ機能の見た目は共通のコードにまとめる。

## フォント
- Pixel の Google Sans（`google-sans`）を優先し、無い端末は標準の sans-serif（共通部品の `AppTypography`）。独自フォントは同梱しない。
- PDF・画像など、表示するコンテンツそのものの書体は変えない。

## ウィジェット
- Glance で作り、文字は共通部品 `core-widget` の `WidgetText` を使う。
- 背景は常に完全な透明。背景色や透過度の設定は設けない。
- システムのライトモードは黒文字（#000000）、ダークモードは細い暗色の縁取り付きの白文字（#FFFFFF）。壁紙の色やアプリ独自の設定で文字色を変えない。
- モードが変わったら取得済みのデータで描き直す。使用量のゲージ色など意味を持つ色は各アプリの仕様のまま。
- 例外：Launcher は他社のウィジェットを表示する側として、ウィジェットごとの「字」がオンのときだけ文字の見た目を変えてよい（白・黒・灰の文字はホーム画面の明暗に合わせ、色付きの文字は薄い影だけ。詳細は launcher の ADR-0047）。

## 設定と表示の整合性
- 画面は DataStore・Room の Flow から作り、保存した値がそのまま表示に反映されるようにする（表示の側で値を持ち続けない）。
- ウィジェット・受け手・サービス・毎フレームの描画など同期で設定を読む処理は、共通部品 `core-prefs` の `SnapshotStore`（DataStore のメモリ上の写し）を使い、アプリごとに同じ仕組みを作らない。
- 時間のかかる取得は ViewModel のコルーチンで行い、設定が変わったら前の取得を取り消す（`collectLatest`・`flatMapLatest` など）。
- ウィジェットごとの設定画面には、どのウィジェットに保存されるかを表示する。
