package app.simple.core.updater

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.io.File
import java.util.concurrent.atomic.AtomicReference

/**
 * アプリごとの自動更新設定。`Application.onCreate` で [AppUpdater.install] に渡す。
 */
data class UpdaterConfig(
    val repo: String,
    val isPrivateRepo: Boolean = true,
    val intervalMinutes: Long = UpdateCheckWorker.MIN_INTERVAL_MINUTES,
    val canInstallNow: () -> Boolean = { true },
) {
    init {
        require(REPO_RE.matches(repo)) { "リポジトリ名は owner/repo 形式で指定してください: $repo" }
    }

    companion object {
        private val REPO_RE = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
    }
}

sealed interface UpdateProgress {
    data object Idle : UpdateProgress
    data object Checking : UpdateProgress
    data class Downloading(val versionName: String, val fraction: Float?) : UpdateProgress
    data class Verifying(val versionName: String) : UpdateProgress
    data class Installing(val versionName: String) : UpdateProgress
    data class AwaitingUserAction(val versionName: String) : UpdateProgress
    data class UpToDate(val currentVersionName: String) : UpdateProgress
    data class Completed(val versionName: String) : UpdateProgress
    data object NeedsInstallPermission : UpdateProgress
    data object NeedsToken : UpdateProgress
    data class Error(val message: String) : UpdateProgress
}

internal data class InstalledVersion(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
)

internal enum class CheckOutcome {
    UpToDate,
    InstallStarted,
    NeedsPermission,
    NeedsToken,
    SkippedBusy,
    NonRetryableFailure,
    RetryableFailure,
}

/**
 * 全アプリ共通の GitHub Releases 連携サイレント自己更新エントリポイント。
 *
 * 1. `Application.onCreate` で `AppUpdater.install(this, repo = "takahiro-o8/<repo>")` を呼ぶ。
 * 2. 設定画面に `AutoUpdateSection()` を置く。
 */
object AppUpdater {
    private const val CACHE_DIR_NAME = "updater"
    private val configRef = AtomicReference<UpdaterConfig?>(null)
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val runMutex = Mutex()
    private val _progress = MutableStateFlow<UpdateProgress>(UpdateProgress.Idle)

    @Volatile
    internal var clientFactory: () -> GitHubReleaseClient = { GitHubReleaseClient() }

    @Volatile
    internal var foregroundDetector: () -> Boolean = { UpdateCheckWorker.isProcessForeground() }

    val progress: StateFlow<UpdateProgress> = _progress.asStateFlow()

    fun install(
        app: Application,
        repo: String,
        isPrivateRepo: Boolean = true,
        intervalMinutes: Long = UpdateCheckWorker.MIN_INTERVAL_MINUTES,
        canInstallNow: () -> Boolean = { true },
    ) {
        install(
            app = app,
            config = UpdaterConfig(
                repo = repo,
                isPrivateRepo = isPrivateRepo,
                intervalMinutes = intervalMinutes,
                canInstallNow = canInstallNow,
            ),
        )
    }

    fun install(app: Application, config: UpdaterConfig) {
        configRef.set(config)
        val appContext = app.applicationContext
        appScope.launch {
            runCatching { syncSchedule(appContext) }
        }
    }

    fun isInstalled(): Boolean = configRef.get() != null

    fun currentConfig(): UpdaterConfig? = configRef.get()

    fun observePrefs(context: Context): Flow<UpdaterPrefs> = UpdaterStore.observe(context)

    fun canRequestPackageInstalls(context: Context): Boolean = runCatching {
        context.applicationContext.packageManager.canRequestPackageInstalls()
    }.getOrDefault(false)

    fun unknownSourcesSettingsIntent(context: Context): Intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        "package:${context.packageName}".toUri(),
    )

    fun currentVersionName(context: Context): String = installedVersion(context)?.versionName.orEmpty()

    fun dismissProgress() {
        val current = _progress.value
        val running = current is UpdateProgress.Checking ||
            current is UpdateProgress.Downloading ||
            current is UpdateProgress.Verifying ||
            current is UpdateProgress.Installing
        if (!running) {
            _progress.value = UpdateProgress.Idle
        }
    }

    fun setAutoUpdateEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        appScope.launch {
            UpdaterStore.setAutoUpdateEnabled(appContext, enabled)
            syncSchedule(appContext)
        }
    }

    fun saveToken(context: Context, token: String, onDone: (Result<Unit>) -> Unit = {}) {
        val appContext = context.applicationContext
        appScope.launch {
            val result = runCatching { UpdaterStore.saveToken(appContext, token) }
            onDone(result)
        }
    }

    suspend fun saveTokenSuspend(context: Context, token: String): Result<Unit> =
        runCatching { UpdaterStore.saveToken(context.applicationContext, token) }

    fun clearToken(context: Context, onDone: () -> Unit = {}) {
        val appContext = context.applicationContext
        appScope.launch {
            runCatching { UpdaterStore.clearToken(appContext) }
            onDone()
        }
    }

    /** 手動で今すぐ最新版の確認〜ダウンロード〜インストールを実行する。 */
    fun checkAndUpdateNow(context: Context) {
        val appContext = context.applicationContext
        appScope.launch {
            performCheckAndInstall(appContext, interactive = true)
        }
    }

    internal fun isForegroundProcess(): Boolean = foregroundDetector()

    internal suspend fun syncSchedule(context: Context) {
        val config = configRef.get() ?: return
        val prefs = UpdaterStore.currentPrefs(context)
        if (prefs.autoUpdateEnabled) {
            UpdateCheckWorker.enqueue(context, config.intervalMinutes)
        } else {
            UpdateCheckWorker.cancel(context)
        }
    }

    internal suspend fun performCheckAndInstall(context: Context, interactive: Boolean): CheckOutcome {
        val config = configRef.get() ?: return CheckOutcome.NonRetryableFailure
        if (!runMutex.tryLock()) {
            return CheckOutcome.SkippedBusy
        }
        try {
            if (!canRequestPackageInstalls(context)) {
                UpdaterStore.recordCheckResult(context, status = "インストール権限が未許可です")
                if (interactive) _progress.value = UpdateProgress.NeedsInstallPermission
                return CheckOutcome.NeedsPermission
            }

            val token = UpdaterStore.readToken(context)
            if (config.isPrivateRepo && token.isNullOrBlank()) {
                UpdaterStore.recordCheckResult(context, status = "GitHub トークンが未設定です")
                if (interactive) _progress.value = UpdateProgress.NeedsToken
                return CheckOutcome.NeedsToken
            }

            val installed = installedVersion(context)
            if (installed == null) {
                val msg = "現在のバージョン情報を取得できませんでした"
                UpdaterStore.recordCheckResult(context, status = "確認に失敗しました", error = msg)
                if (interactive) _progress.value = UpdateProgress.Error(msg)
                return CheckOutcome.NonRetryableFailure
            }

            if (interactive) _progress.value = UpdateProgress.Checking
            // 定期実行では ETag を使って 304 節約し、手動実行では確実に最新リリースを再確認する。
            val savedEtag = if (interactive) null else UpdaterStore.readEtag(context)
            val client = clientFactory()

            val fetch = client.fetchLatestRelease(repo = config.repo, pat = token, etag = savedEtag)
            val release: GitHubRelease
            val fetchedEtag: String?
            when (fetch) {
                ReleaseFetchResult.NotModified -> {
                    UpdaterStore.recordCheckResult(context, status = "最新です (v${installed.versionName})")
                    if (interactive) _progress.value = UpdateProgress.UpToDate(installed.versionName)
                    return CheckOutcome.UpToDate
                }

                is ReleaseFetchResult.Success -> {
                    release = fetch.release
                    fetchedEtag = fetch.etag
                }

                ReleaseFetchResult.Unauthorized -> {
                    val msg = "GitHub トークンが無効または権限不足です（Contents: Read-only が必要）"
                    UpdaterStore.recordCheckResult(context, status = "認証エラー", error = msg)
                    if (interactive) _progress.value = UpdateProgress.Error(msg)
                    return CheckOutcome.NonRetryableFailure
                }

                ReleaseFetchResult.NotFound -> {
                    val msg = "リリースが見つかりません（トークン権限またはリポジトリ設定を確認してください）"
                    UpdaterStore.recordCheckResult(context, status = "取得エラー", error = msg)
                    if (interactive) _progress.value = UpdateProgress.Error(msg)
                    return CheckOutcome.NonRetryableFailure
                }

                is ReleaseFetchResult.HttpError -> {
                    val msg = "GitHub API エラー (HTTP ${fetch.code})"
                    UpdaterStore.recordCheckResult(context, status = "通信エラー", error = msg)
                    if (interactive) _progress.value = UpdateProgress.Error(msg)
                    return if (fetch.code >= 500 || fetch.code == 429) {
                        CheckOutcome.RetryableFailure
                    } else {
                        CheckOutcome.NonRetryableFailure
                    }
                }

                is ReleaseFetchResult.NetworkError -> {
                    val msg = "通信に失敗しました: ${fetch.message}"
                    UpdaterStore.recordCheckResult(context, status = "通信エラー", error = msg)
                    if (interactive) _progress.value = UpdateProgress.Error(msg)
                    return CheckOutcome.RetryableFailure
                }
            }

            val candidate = ReleaseVersion.selectUpdateCandidate(
                currentPackage = installed.packageName,
                currentVersionCode = installed.versionCode,
                currentVersionName = installed.versionName,
                release = release,
            )
            if (candidate == null) {
                UpdaterStore.saveEtag(context, fetchedEtag)
                UpdaterStore.recordCheckResult(context, status = "最新です (v${installed.versionName})")
                if (interactive) _progress.value = UpdateProgress.UpToDate(installed.versionName)
                return CheckOutcome.UpToDate
            }

            if (interactive) _progress.value = UpdateProgress.Downloading(candidate.versionName, null)
            cleanupCache(context)
            val destFile = File(cacheDir(context), "update-${candidate.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")}.apk")
            val downloaded = client.downloadAsset(
                asset = candidate.asset,
                pat = token,
                destFile = destFile,
                onProgress = { fraction ->
                    if (interactive) {
                        _progress.value = UpdateProgress.Downloading(candidate.versionName, fraction)
                    }
                },
            ).getOrElse { err ->
                val msg = err.message ?: "APK のダウンロードに失敗しました"
                UpdaterStore.recordCheckResult(context, status = "ダウンロード失敗", error = msg)
                if (interactive) _progress.value = UpdateProgress.Error(msg)
                return CheckOutcome.RetryableFailure
            }

            if (interactive) _progress.value = UpdateProgress.Verifying(candidate.versionName)
            val verified = when (val verify = ApkVerifier.verify(context, downloaded)) {
                is ApkVerifyResult.Valid -> verify.archive
                is ApkVerifyResult.Invalid -> {
                    downloaded.delete()
                    UpdaterStore.recordCheckResult(context, status = "検証エラー", error = verify.reason)
                    if (interactive) _progress.value = UpdateProgress.Error(verify.reason)
                    return CheckOutcome.NonRetryableFailure
                }
            }

            val displayVersion = verified.versionName.ifBlank { candidate.versionName }
            if (interactive) _progress.value = UpdateProgress.Installing(displayVersion)
            val commitResult = PackageInstallerSession.commit(
                context = context,
                apkFile = downloaded,
                versionCode = verified.versionCode,
                versionName = displayVersion,
                interactive = interactive,
            )
            return commitResult.fold(
                onSuccess = {
                    UpdaterStore.saveEtag(context, fetchedEtag)
                    UpdaterStore.recordCheckResult(context, status = "v$displayVersion を適用中")
                    CheckOutcome.InstallStarted
                },
                onFailure = { err ->
                    downloaded.delete()
                    val msg = err.message ?: "インストールの開始に失敗しました"
                    UpdaterStore.recordCheckResult(context, status = "インストール失敗", error = msg)
                    if (interactive) _progress.value = UpdateProgress.Error(msg)
                    CheckOutcome.NonRetryableFailure
                },
            )
        } finally {
            runMutex.unlock()
        }
    }

    internal fun installedVersion(context: Context): InstalledVersion? = runCatching {
        val info = context.applicationContext.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(0L),
        )
        InstalledVersion(
            packageName = info.packageName,
            versionCode = info.longVersionCode,
            versionName = info.versionName.orEmpty(),
        )
    }.getOrNull()

    internal fun cacheDir(context: Context): File = File(context.applicationContext.cacheDir, CACHE_DIR_NAME)

    internal fun cleanupCache(context: Context) {
        runCatching {
            val dir = cacheDir(context)
            if (dir.isDirectory) {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    internal fun onInstallAwaitingUserAction(versionName: String) {
        _progress.value = UpdateProgress.AwaitingUserAction(versionName)
    }

    internal fun onInstallCompleted(versionName: String) {
        _progress.value = UpdateProgress.Completed(versionName)
    }

    internal fun onInstallCancelled() {
        _progress.value = UpdateProgress.Idle
    }

    internal fun onInstallFailed(message: String) {
        _progress.value = UpdateProgress.Error(message)
    }

    internal fun resetForTest() {
        configRef.set(null)
        clientFactory = { GitHubReleaseClient() }
        foregroundDetector = { UpdateCheckWorker.isProcessForeground() }
        _progress.value = UpdateProgress.Idle
    }
}
