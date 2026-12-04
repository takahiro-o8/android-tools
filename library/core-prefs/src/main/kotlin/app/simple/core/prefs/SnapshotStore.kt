package app.simple.core.prefs

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * 1つの Preferences DataStore ファイルを、メモリ上の写し（[prefs]、SharedPreferences の形）として使う。
 *
 * 以前の SharedPreferences を同じ名前・同じキーのまま DataStore へ移したアプリで、ウィジェット・受け手・
 * サービス・毎フレームの描画など、同期で設定を読む処理のために使う（DESIGN.md「設定と表示の整合性」）。
 * - 開いたときに1回だけ読む（[migrations] で SharedPreferences から移す）。読めなかったら空から始め、何も書かない（保存済みの値を消さない）。
 * - 壊れたファイルは既定値から始める。
 * - 変更は写しにすぐ入り、DataStore へは裏で（apply）か、書き終わるまで待って（commit）書く。続けて変わっても最新の写しを1回書く。
 * - 1つのファイルに DataStore は1つだけ。同じプロセスで同じファイルを2回開かない・2つのプロセスで開かない（呼び出し側で1回だけ作る）。
 *
 * 画面は [data] の Flow から作る。
 */
class SnapshotStore(
    private val name: String,
    file: File,
    migrations: List<DataMigration<Preferences>>,
    private val scope: CoroutineScope,
) {
    private val store: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        migrations = migrations,
        scope = scope,
        produceFile = { file },
    )
    private val writes = Channel<Unit>(Channel.CONFLATED)
    private val writable: Boolean

    /** 同期で読み書きできる写し。 */
    val prefs: SnapshotPrefs

    /** 保存された値の Flow（画面用）。 */
    val data: Flow<Preferences> get() = store.data

    init {
        val first = try {
            runBlocking { PrefsValues.toMap(store.data.first()) }
        } catch (e: Exception) {
            Log.w(TAG, "read $name", e); null
        }
        writable = first != null
        prefs = SnapshotPrefs(first ?: emptyMap(), ::persist) { r ->
            if (Looper.myLooper() == Looper.getMainLooper()) r.run() else main.post(r)
        }
        if (writable) scope.launch { for (u in writes) write() }
    }

    private fun persist(sync: Boolean): Boolean {
        if (!writable) return false
        if (sync) return runBlocking { write() }
        writes.trySend(Unit)
        return true
    }

    /** 今の写しを書いて、書き終わるまで待つ（プロセスを終える前など）。 */
    suspend fun write(): Boolean {
        if (!writable) return false
        return try {
            store.updateData { PrefsValues.toPreferences(prefs.snapshot()) }; true
        } catch (e: Exception) {
            Log.w(TAG, "write $name", e); false
        }
    }

    private companion object {
        const val TAG = "SnapshotStore"
        val main by lazy { Handler(Looper.getMainLooper()) }
    }
}
