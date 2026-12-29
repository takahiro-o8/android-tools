package app.simple.core.updater

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.updaterDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_simple_updater",
)

data class UpdaterPrefs(
    val autoUpdateEnabled: Boolean = true,
    val hasToken: Boolean = false,
    val lastCheckEpochMs: Long = 0L,
    val lastStatus: String = "",
    val lastError: String? = null,
)

internal data class PendingUpdateMarker(
    val versionCode: Long,
    val versionName: String,
    val startedEpochMs: Long,
)

internal object UpdaterStore {
    private val KEY_AUTO_ENABLED = booleanPreferencesKey("auto_update_enabled")
    private val KEY_ENCRYPTED_PAT = stringPreferencesKey("encrypted_pat")
    private val KEY_ETAG = stringPreferencesKey("releases_etag")
    private val KEY_LAST_CHECK_MS = longPreferencesKey("last_check_epoch_ms")
    private val KEY_LAST_STATUS = stringPreferencesKey("last_status")
    private val KEY_LAST_ERROR = stringPreferencesKey("last_error")
    private val KEY_PENDING_CODE = longPreferencesKey("pending_version_code")
    private val KEY_PENDING_NAME = stringPreferencesKey("pending_version_name")
    private val KEY_PENDING_MS = longPreferencesKey("pending_started_ms")

    fun observe(context: Context): Flow<UpdaterPrefs> =
        context.applicationContext.updaterDataStore.data.map { prefs ->
            UpdaterPrefs(
                autoUpdateEnabled = prefs[KEY_AUTO_ENABLED] ?: true,
                hasToken = !prefs[KEY_ENCRYPTED_PAT].isNullOrBlank(),
                lastCheckEpochMs = prefs[KEY_LAST_CHECK_MS] ?: 0L,
                lastStatus = prefs[KEY_LAST_STATUS].orEmpty(),
                lastError = prefs[KEY_LAST_ERROR],
            )
        }

    suspend fun currentPrefs(context: Context): UpdaterPrefs = observe(context).first()

    suspend fun setAutoUpdateEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.updaterDataStore.edit { it[KEY_AUTO_ENABLED] = enabled }
    }

    suspend fun saveToken(context: Context, rawToken: String) {
        val trimmed = rawToken.trim()
        context.applicationContext.updaterDataStore.edit { prefs ->
            if (trimmed.isEmpty()) {
                prefs.remove(KEY_ENCRYPTED_PAT)
            } else {
                prefs[KEY_ENCRYPTED_PAT] = TokenCipher.encrypt(trimmed)
            }
            // トークン変更時は ETag をリセットして次回確実に最新取得する
            prefs.remove(KEY_ETAG)
            prefs.remove(KEY_LAST_ERROR)
        }
    }

    suspend fun clearToken(context: Context) {
        context.applicationContext.updaterDataStore.edit { prefs ->
            prefs.remove(KEY_ENCRYPTED_PAT)
            prefs.remove(KEY_ETAG)
        }
    }

    suspend fun readToken(context: Context): String? {
        val encrypted = context.applicationContext.updaterDataStore.data.first()[KEY_ENCRYPTED_PAT]
        if (encrypted.isNullOrBlank()) return null
        return TokenCipher.decrypt(encrypted)
    }

    suspend fun readEtag(context: Context): String? =
        context.applicationContext.updaterDataStore.data.first()[KEY_ETAG]

    suspend fun saveEtag(context: Context, etag: String?) {
        context.applicationContext.updaterDataStore.edit { prefs ->
            if (etag.isNullOrBlank()) prefs.remove(KEY_ETAG) else prefs[KEY_ETAG] = etag
        }
    }

    suspend fun recordCheckResult(
        context: Context,
        status: String,
        error: String? = null,
        epochMs: Long = System.currentTimeMillis(),
    ) {
        context.applicationContext.updaterDataStore.edit { prefs ->
            prefs[KEY_LAST_CHECK_MS] = epochMs
            prefs[KEY_LAST_STATUS] = status
            if (error.isNullOrBlank()) prefs.remove(KEY_LAST_ERROR) else prefs[KEY_LAST_ERROR] = error
        }
    }

    suspend fun markPendingUpdate(
        context: Context,
        versionCode: Long,
        versionName: String,
        epochMs: Long = System.currentTimeMillis(),
    ) {
        context.applicationContext.updaterDataStore.edit { prefs ->
            prefs[KEY_PENDING_CODE] = versionCode
            prefs[KEY_PENDING_NAME] = versionName
            prefs[KEY_PENDING_MS] = epochMs
        }
    }

    suspend fun readPendingUpdate(context: Context): PendingUpdateMarker? {
        val prefs = context.applicationContext.updaterDataStore.data.first()
        val code = prefs[KEY_PENDING_CODE] ?: return null
        val name = prefs[KEY_PENDING_NAME] ?: return null
        val started = prefs[KEY_PENDING_MS] ?: return null
        return PendingUpdateMarker(versionCode = code, versionName = name, startedEpochMs = started)
    }

    suspend fun clearPendingUpdate(context: Context) {
        context.applicationContext.updaterDataStore.edit { prefs ->
            prefs.remove(KEY_PENDING_CODE)
            prefs.remove(KEY_PENDING_NAME)
            prefs.remove(KEY_PENDING_MS)
        }
    }
}
