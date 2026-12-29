package app.simple.core.updater

import android.app.ActivityManager
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * 15分おき・モバイル通信可・端末アイドル時にバックグラウンドで最新版を確認し、
 * 条件を満たせば確認ダイアログなしで自己更新を行う定期 Worker。
 *
 * Hilt を使うアプリ（`HiltWorkerFactory` 設定済み）とも衝突しないよう、
 * DI 非依存の標準 `CoroutineWorker` として実装している。
 */
class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val config = AppUpdater.currentConfig() ?: return Result.success()
        val prefs = UpdaterStore.currentPrefs(applicationContext)
        if (!prefs.autoUpdateEnabled) return Result.success()
        if (!AppUpdater.canRequestPackageInstalls(applicationContext)) {
            UpdaterStore.recordCheckResult(applicationContext, status = "インストール権限が未許可のため待機中")
            return Result.success()
        }
        if (AppUpdater.isForegroundProcess()) {
            // 操作中にアプリが再起動して落ちるのを防ぐため延期する
            return Result.retry()
        }
        val safeToInstall = runCatching { config.canInstallNow() }.getOrDefault(false)
        if (!safeToInstall) {
            // 録音中・転送中などアプリ固有の重要処理中は延期する
            return Result.retry()
        }

        return when (AppUpdater.performCheckAndInstall(applicationContext, interactive = false)) {
            CheckOutcome.RetryableFailure -> Result.retry()
            else -> Result.success()
        }
    }

    internal companion object {
        const val UNIQUE_WORK_NAME = "app.simple.core.updater.periodic"
        const val MIN_INTERVAL_MINUTES = 15L

        fun buildPeriodicWorkRequest(intervalMinutes: Long = MIN_INTERVAL_MINUTES): PeriodicWorkRequest {
            val safeInterval = intervalMinutes.coerceAtLeast(MIN_INTERVAL_MINUTES)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresDeviceIdle(true)
                .setRequiresBatteryNotLow(true)
                .build()

            // JobScheduler 制約により requiresDeviceIdle(true) と setBackoffCriteria は併用不可。
            return PeriodicWorkRequestBuilder<UpdateCheckWorker>(safeInterval, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
        }

        fun enqueue(context: Context, intervalMinutes: Long = MIN_INTERVAL_MINUTES) {
            runCatching {
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    buildPeriodicWorkRequest(intervalMinutes),
                )
            }
        }

        fun cancel(context: Context) {
            runCatching {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }

        fun isProcessForeground(): Boolean = runCatching {
            val info = ActivityManager.RunningAppProcessInfo()
            ActivityManager.getMyMemoryState(info)
            info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        }.getOrDefault(false)
    }
}
