package app.simple.core.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * アプリ自身の更新完了（`ACTION_MY_PACKAGE_REPLACED`）を受け取り、
 * キャッシュ APK の削除・自己更新完了通知・定期更新スケジュールの再確認を行う。
 */
class UpdateReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        receiverScope.launch {
            try {
                AppUpdater.cleanupCache(appContext)
                val marker = UpdaterStore.readPendingUpdate(appContext)
                val now = System.currentTimeMillis()
                val installed = AppUpdater.installedVersion(appContext)

                if (marker != null) {
                    val withinWindow = (now - marker.startedEpochMs) in 0L..MARKER_MAX_AGE_MS
                    val upgraded = installed != null && installed.versionCode >= marker.versionCode
                    if (withinWindow && upgraded) {
                        val shownVersion = installed.versionName.ifBlank { marker.versionName }
                        UpdaterNotifications.showUpdateCompleted(appContext, shownVersion)
                        UpdaterStore.recordCheckResult(
                            appContext,
                            status = if (shownVersion.isNotBlank()) "v$shownVersion に更新しました" else "更新が完了しました",
                        )
                    }
                    UpdaterStore.clearPendingUpdate(appContext)
                }

                AppUpdater.syncSchedule(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val MARKER_MAX_AGE_MS = 24L * 60L * 60L * 1000L
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
