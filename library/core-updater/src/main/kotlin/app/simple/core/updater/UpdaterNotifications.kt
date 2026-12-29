package app.simple.core.updater

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

internal object UpdaterNotifications {
    private const val CHANNEL_ID = "app_simple_updater"
    private const val CHANNEL_NAME = "アプリの自動更新"
    private const val NOTIFICATION_ID_COMPLETED = 0x55504401
    private const val NOTIFICATION_ID_CONFIRM = 0x55504402

    fun showUpdateCompleted(context: Context, versionName: String) {
        if (!canPost(context)) return
        ensureChannel(context)
        val appName = appLabel(context)
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                context,
                NOTIFICATION_ID_COMPLETED,
                it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
        val title = "$appName を更新しました"
        val body = if (versionName.isNotBlank()) "バージョン $versionName への自動更新が完了しました" else "最新版への自動更新が完了しました"

        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_updater_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .apply { if (contentIntent != null) setContentIntent(contentIntent) }
            .build()

        notifySafe(context, NOTIFICATION_ID_COMPLETED, notification)
    }

    fun showConfirmationRequired(context: Context, versionName: String, confirmIntent: Intent) {
        if (!canPost(context)) return
        ensureChannel(context)
        val appName = appLabel(context)
        val activityIntent = Intent(confirmIntent).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_CONFIRM,
            activityIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val title = "$appName の更新を確認してください"
        val body = if (versionName.isNotBlank()) {
            "バージョン $versionName を適用するにはタップして確認してください"
        } else {
            "最新版を適用するにはタップして確認してください"
        }

        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_updater_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notifySafe(context, NOTIFICATION_ID_CONFIRM, notification)
    }

    private fun canPost(context: Context): Boolean {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false
        }
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.areNotificationsEnabled()
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "アプリの自動更新完了およびインストール確認の通知"
        }
        manager.createNotificationChannel(channel)
    }

    private fun notifySafe(context: Context, id: Int, notification: Notification) {
        runCatching {
            context.getSystemService(NotificationManager::class.java)?.notify(id, notification)
        }
    }

    private fun appLabel(context: Context): String = runCatching {
        context.packageManager.getApplicationLabel(context.applicationInfo).toString()
    }.getOrDefault(context.packageName)
}
