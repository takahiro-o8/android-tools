package app.simple.core.updater

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.simple.core.ui.ActionRow
import app.simple.core.ui.ConfirmDialog
import app.simple.core.ui.MessageDialog
import app.simple.core.ui.Note
import app.simple.core.ui.ProgressDialog
import app.simple.core.ui.SettingsSection
import app.simple.core.ui.SwitchRow
import app.simple.core.ui.TextInputDialog
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 設定画面に 1 行で配置できる「アプリの自動更新」セクション（Material 3 Expressive 準拠）。
 * `AppUpdater.install(...)` が未呼び出しの場合は何も描画しない。
 */
@Composable
fun AutoUpdateSection(modifier: Modifier = Modifier) {
    val config = remember { AppUpdater.currentConfig() } ?: return
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val prefs by remember(context) { AppUpdater.observePrefs(context) }.collectAsState(initial = UpdaterPrefs())
    val progress by AppUpdater.progress.collectAsState()

    var canInstall by remember { mutableStateOf(AppUpdater.canRequestPackageInstalls(context)) }
    var continueUpdateAfterPermission by remember { mutableStateOf(false) }
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showTokenInputDialog by remember { mutableStateOf(false) }
    var showTokenMenuDialog by remember { mutableStateOf(false) }
    var tokenError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canInstall = AppUpdater.canRequestPackageInstalls(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        val granted = AppUpdater.canRequestPackageInstalls(context)
        canInstall = granted
        if (granted && continueUpdateAfterPermission) {
            continueUpdateAfterPermission = false
            AppUpdater.checkAndUpdateNow(context)
        } else {
            continueUpdateAfterPermission = false
        }
    }

    LaunchedEffect(progress) {
        if (progress is UpdateProgress.NeedsInstallPermission) {
            AppUpdater.dismissProgress()
            showPermissionDialog = true
        } else if (progress is UpdateProgress.NeedsToken) {
            AppUpdater.dismissProgress()
            tokenError = null
            showTokenInputDialog = true
        }
    }

    val versionName = remember(context) { AppUpdater.currentVersionName(context) }
    val statusSummary = buildString {
        if (versionName.isNotBlank()) append("現在 v$versionName")
        if (prefs.lastStatus.isNotBlank()) {
            if (isNotEmpty()) append(" ・ ")
            append(prefs.lastStatus)
        }
        if (prefs.lastCheckEpochMs > 0L) {
            if (isNotEmpty()) append("（")
            append(formatCheckTime(prefs.lastCheckEpochMs))
            if (versionName.isNotBlank() || prefs.lastStatus.isNotBlank()) append("）")
        }
    }

    SettingsSection(title = "アプリの自動更新", modifier = modifier) {
        item {
            SwitchRow(
                label = "自動更新",
                description = "15分おき・未使用時に最新版へ自動更新（モバイル通信可）",
                checked = prefs.autoUpdateEnabled,
                onChange = { AppUpdater.setAutoUpdateEnabled(context, it) },
            )
        }
        if (!canInstall) {
            item {
                ActionRow(
                    label = "インストール権限を許可",
                    description = "自動更新には「不明なアプリのインストール」の許可が必要です",
                    onClick = {
                        continueUpdateAfterPermission = false
                        unknownSourcesLauncher.launch(AppUpdater.unknownSourcesSettingsIntent(context))
                    },
                )
            }
        }
        item {
            ActionRow(
                label = "今すぐ確認・更新",
                description = statusSummary.ifBlank { "GitHub Releases から最新版を確認" },
                onClick = {
                    val granted = AppUpdater.canRequestPackageInstalls(context)
                    canInstall = granted
                    when {
                        !granted -> {
                            continueUpdateAfterPermission = true
                            showPermissionDialog = true
                        }
                        config.isPrivateRepo && !prefs.hasToken -> {
                            tokenError = null
                            showTokenInputDialog = true
                        }
                        else -> AppUpdater.checkAndUpdateNow(context)
                    }
                },
            )
        }
        item {
            ActionRow(
                label = "GitHub トークン",
                description = if (prefs.hasToken) {
                    "設定済み（端末内で暗号化保存）"
                } else if (config.isPrivateRepo) {
                    "未設定（Private リポジトリの更新に必要）"
                } else {
                    "未設定（任意）"
                },
                onClick = {
                    tokenError = null
                    if (prefs.hasToken) {
                        showTokenMenuDialog = true
                    } else {
                        showTokenInputDialog = true
                    }
                },
            )
        }
        if (!prefs.lastError.isNullOrBlank()) {
            item {
                Note(
                    text = "前回のエラー：${prefs.lastError}",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    if (showPermissionDialog) {
        ConfirmDialog(
            title = "インストール権限の許可",
            text = "アプリ自身でアップデートを適用するため、設定画面で「この提供元のアプリを許可」をオンにしてください。",
            confirm = "設定を開く",
            onConfirm = {
                showPermissionDialog = false
                unknownSourcesLauncher.launch(AppUpdater.unknownSourcesSettingsIntent(context))
            },
            onDismiss = {
                showPermissionDialog = false
                continueUpdateAfterPermission = false
            },
        )
    }

    if (showTokenMenuDialog) {
        ConfirmDialog(
            title = "GitHub トークン",
            text = "Fine-grained Personal Access Token（対象リポジトリの Contents: Read-only）が暗号化保存されています。",
            confirm = "トークンを変更",
            onConfirm = {
                showTokenMenuDialog = false
                tokenError = null
                showTokenInputDialog = true
            },
            onDismiss = { showTokenMenuDialog = false },
            neutral = "削除" to {
                showTokenMenuDialog = false
                AppUpdater.clearToken(context)
            },
        )
    }

    if (showTokenInputDialog) {
        TextInputDialog(
            title = "GitHub トークンを入力",
            label = "Fine-grained PAT（Contents: Read-only）",
            password = true,
            confirm = "保存",
            error = tokenError,
            validate = { value ->
                if (value.trim().isEmpty()) "トークンを入力してください" else null
            },
            onConfirm = { value ->
                scope.launch {
                    val result = AppUpdater.saveTokenSuspend(context, value)
                    result.fold(
                        onSuccess = {
                            tokenError = null
                            showTokenInputDialog = false
                        },
                        onFailure = { err ->
                            tokenError = err.message ?: "トークンの保存に失敗しました"
                        },
                    )
                }
            },
            onDismiss = {
                tokenError = null
                showTokenInputDialog = false
            },
        )
    }

    when (val state = progress) {
        is UpdateProgress.Checking -> ProgressDialog(
            title = "更新を確認中",
            status = "GitHub Releases を確認しています…",
        )

        is UpdateProgress.Downloading -> ProgressDialog(
            title = "最新版をダウンロード中",
            status = "v${state.versionName} を取得しています…",
            fraction = state.fraction,
        )

        is UpdateProgress.Verifying -> ProgressDialog(
            title = "APK を検証中",
            status = "v${state.versionName} の署名とバージョンを確認しています…",
        )

        is UpdateProgress.Installing -> ProgressDialog(
            title = "アップデートを適用中",
            status = "v${state.versionName} をインストールしています…",
        )

        is UpdateProgress.UpToDate -> MessageDialog(
            title = "最新バージョンです",
            text = "現在 v${state.currentVersionName} が最新です。",
            onDismiss = { AppUpdater.dismissProgress() },
        )

        is UpdateProgress.Completed -> MessageDialog(
            title = "更新が完了しました",
            text = if (state.versionName.isNotBlank()) "v${state.versionName} への更新が完了しました。" else "最新版への更新が完了しました。",
            onDismiss = { AppUpdater.dismissProgress() },
        )

        is UpdateProgress.AwaitingUserAction -> MessageDialog(
            title = "確認画面を開きました",
            text = "システムの確認画面から更新を完了してください。",
            onDismiss = { AppUpdater.dismissProgress() },
        )

        is UpdateProgress.Error -> MessageDialog(
            title = "更新エラー",
            text = state.message,
            onDismiss = { AppUpdater.dismissProgress() },
        )

        UpdateProgress.Idle,
        UpdateProgress.NeedsInstallPermission,
        UpdateProgress.NeedsToken,
        -> Unit
    }
}

private val CHECK_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MM/dd HH:mm")

private fun formatCheckTime(epochMs: Long): String = runCatching {
    Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).format(CHECK_TIME_FORMATTER)
}.getOrDefault("")
