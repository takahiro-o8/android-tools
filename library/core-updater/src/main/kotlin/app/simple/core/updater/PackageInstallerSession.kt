package app.simple.core.updater

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal object PackageInstallerSession {
    internal const val EXTRA_INTERACTIVE = "app.simple.core.updater.EXTRA_INTERACTIVE"
    internal const val EXTRA_VERSION_NAME = "app.simple.core.updater.EXTRA_VERSION_NAME"
    internal const val EXTRA_APK_PATH = "app.simple.core.updater.EXTRA_APK_PATH"

    internal fun createSessionParams(packageName: String, apkSizeBytes: Long): PackageInstaller.SessionParams =
        PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(packageName)
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            if (apkSizeBytes > 0L) setSize(apkSizeBytes)
        }

    suspend fun commit(
        context: Context,
        apkFile: File,
        versionCode: Long,
        versionName: String,
        interactive: Boolean,
    ): Result<Int> = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        val params = createSessionParams(context.packageName, apkFile.length())
        var sessionId = -1
        var session: PackageInstaller.Session? = null
        try {
            UpdaterStore.markPendingUpdate(context, versionCode = versionCode, versionName = versionName)
            sessionId = installer.createSession(params)
            session = installer.openSession(sessionId)

            apkFile.inputStream().use { input ->
                session.openWrite("base.apk", 0L, apkFile.length()).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                    session.fsync(output)
                }
            }

            // Android 14+ では暗黙 Intent + FLAG_MUTABLE が禁止のため明示的 Intent を指定する。
            val callbackIntent = Intent(context, InstallResultReceiver::class.java).apply {
                setPackage(context.packageName)
                putExtra(EXTRA_INTERACTIVE, interactive)
                putExtra(EXTRA_VERSION_NAME, versionName)
                putExtra(EXTRA_APK_PATH, apkFile.absolutePath)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                sessionId,
                callbackIntent,
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            session.commit(pendingIntent.intentSender)
            session.close()
            session = null
            Result.success(sessionId)
        } catch (e: Exception) {
            runCatching { session?.abandon() }
            runCatching { session?.close() }
            if (sessionId >= 0) runCatching { installer.abandonSession(sessionId) }
            runCatching { UpdaterStore.clearPendingUpdate(context) }
            Result.failure(e)
        }
    }
}
