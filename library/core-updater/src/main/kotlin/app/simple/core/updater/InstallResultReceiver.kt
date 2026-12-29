package app.simple.core.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * PackageInstaller セッションのコミット結果を受け取る。
 * `STATUS_PENDING_USER_ACTION` 時は、手動更新なら確認ダイアログを直接起動し、
 * バックグラウンド定期更新なら通知から確認画面を開けるようフォールバックする。
 */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        val interactive = intent.getBooleanExtra(PackageInstallerSession.EXTRA_INTERACTIVE, false)
        val versionName = intent.getStringExtra(PackageInstallerSession.EXTRA_VERSION_NAME).orEmpty()
        val apkPath = intent.getStringExtra(PackageInstallerSession.EXTRA_APK_PATH)

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        receiverScope.launch {
            try {
                when (status) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        val confirmIntent = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                        if (confirmIntent != null) {
                            val launched = if (interactive) {
                                runCatching {
                                    val launch = Intent(confirmIntent).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    appContext.startActivity(launch)
                                    true
                                }.getOrDefault(false)
                            } else {
                                false
                            }
                            if (!launched) {
                                UpdaterNotifications.showConfirmationRequired(appContext, versionName, confirmIntent)
                            }
                        }
                        UpdaterStore.recordCheckResult(appContext, status = "インストール確認待ち")
                        AppUpdater.onInstallAwaitingUserAction(versionName)
                    }

                    PackageInstaller.STATUS_SUCCESS -> {
                        apkPath?.let { runCatching { File(it).delete() } }
                        AppUpdater.cleanupCache(appContext)
                        val label = if (versionName.isNotBlank()) "v$versionName に更新しました" else "更新が完了しました"
                        UpdaterStore.recordCheckResult(appContext, status = label)
                        AppUpdater.onInstallCompleted(versionName)
                    }

                    PackageInstaller.STATUS_FAILURE_ABORTED -> {
                        apkPath?.let { runCatching { File(it).delete() } }
                        UpdaterStore.clearPendingUpdate(appContext)
                        UpdaterStore.recordCheckResult(appContext, status = "更新をキャンセルしました")
                        AppUpdater.onInstallCancelled()
                    }

                    else -> {
                        apkPath?.let { runCatching { File(it).delete() } }
                        UpdaterStore.clearPendingUpdate(appContext)
                        val detail = statusMessage.ifBlank { "コード $status" }
                        UpdaterStore.recordCheckResult(
                            appContext,
                            status = "更新に失敗しました",
                            error = "インストール失敗 ($detail)",
                        )
                        AppUpdater.onInstallFailed("インストールに失敗しました ($detail)")
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
