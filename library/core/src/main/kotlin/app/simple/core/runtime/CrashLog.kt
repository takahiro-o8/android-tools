package app.simple.core.runtime

import android.app.Application
import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 停止の記録と安全モード（全アプリ共通）。
 * - 落ちたときの内容を端末内のファイルに残す（新しい順に最大5件）。設定画面から表示・コピーできる。
 * - 1分以内に2回落ちると安全モードになる。アプリは [safe] を見て、起動時の付加的な処理を止める。
 *   新しい版を入れると自動で解除される。
 * - 起動時の付加的な処理は [optional] で囲むと、失敗しても記録して先へ進む。
 *
 * Application.onCreate の最初で [install] を呼ぶ。
 */
object CrashLog {
    private const val FILE = "crash_log.txt"
    private const val STATE = "core_crash_state"
    internal const val KEEP = 5
    internal const val SEPARATOR = "\n\n"
    private const val TRACE_LIMIT = 6000

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                write(app, "停止", thread.name, error)
                val now = System.currentTimeMillis()
                val state = state(app)
                val edit = state.edit().putLong("crash_at", now)
                if (now - state.getLong("crash_at", 0) < 60_000) {
                    edit.putBoolean("safe", true).putLong("safe_version", versionCode(app))
                }
                edit.commit()
            }
            previous?.uncaughtException(thread, error)
        }
        val state = state(app)
        if (state.getBoolean("safe", false) && state.getLong("safe_version", 0) != versionCode(app)) {
            state.edit().remove("safe").apply()
        }
    }

    fun safe(context: Context): Boolean = state(context).getBoolean("safe", false)

    fun endSafe(context: Context) {
        state(context).edit().remove("safe").remove("crash_at").commit()
    }

    /** [block] を実行し、失敗したら記録して続ける（画面には出さない）。 */
    inline fun optional(context: Context, what: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Throwable) {
            note(context, what, e)
        }
    }

    fun note(context: Context, what: String, error: Throwable) {
        runCatching { write(context, "失敗（続行）", what, error) }
    }

    fun text(context: Context): String = runCatching { File(context.filesDir, FILE).readText() }.getOrDefault("")

    fun clear(context: Context) {
        File(context.filesDir, FILE).delete()
    }

    private fun write(context: Context, kind: String, where: String, error: Throwable) {
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        val label = runCatching { context.applicationInfo.loadLabel(context.packageManager).toString() }.getOrDefault(context.packageName)
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
        val head = "=== ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())} $kind [$where] " +
            "$label $version Android ${Build.VERSION.RELEASE} ===\n"
        val file = File(context.filesDir, FILE)
        val old = runCatching { file.readText() }.getOrDefault("")
        file.writeText(prepend(old, head + trace.take(TRACE_LIMIT)))
    }

    /** 既存の記録の先頭に1件足し、[KEEP]件に切り詰める。 */
    internal fun prepend(old: String, entry: String): String =
        (listOf(entry) + old.split(SEPARATOR).filter { it.isNotBlank() }).take(KEEP).joinToString(SEPARATOR)

    private fun state(context: Context) = context.getSharedPreferences(STATE, Context.MODE_PRIVATE)

    private fun versionCode(context: Context): Long =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode }.getOrDefault(0)
}
