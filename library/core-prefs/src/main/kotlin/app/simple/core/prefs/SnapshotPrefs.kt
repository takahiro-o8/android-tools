package app.simple.core.prefs

import android.content.SharedPreferences

/**
 * The settings as the app has always read them (SharedPreferences), backed by an in-memory copy of
 * one DataStore file (made for Launcher ADR-0060, shared since 1.3.0). Reads never wait: they look at the copy, which the home screen,
 * the wallpaper (every frame) and the receivers read synchronously. A change goes into the copy at
 * once and is written to the DataStore behind (apply) or before returning (commit).
 *
 * Same rules as Android's own SharedPreferences: a null value removes the key, clear() runs before the
 * puts and removes of the same edit, a wrong type throws ClassCastException, listeners hear each key
 * that really changed (null first when the edit cleared a non-empty file) on the main thread.
 * Listeners are held strongly (Android holds them weakly): unregister them (settings.Changes does).
 *
 * Pure (no Android calls) so it is unit-tested: [persist] writes the copy (sync = wait for the
 * write, returns whether it succeeded), [onMain] runs a listener call on the main thread.
 */
class SnapshotPrefs(
    initial: Map<String, Any>,
    private val persist: (sync: Boolean) -> Boolean,
    private val onMain: (Runnable) -> Unit,
) : SharedPreferences {
    @Volatile private var map: Map<String, Any> = HashMap(initial)
    private val lock = Any()
    private val listeners = java.util.concurrent.CopyOnWriteArraySet<SharedPreferences.OnSharedPreferenceChangeListener>()

    /** The copy as it is now (immutable; what the DataStore is written with). */
    fun snapshot(): Map<String, Any> = map

    override fun getAll(): MutableMap<String, *> = HashMap(map)
    override fun getString(key: String, defValue: String?): String? = map[key] as String? ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
        (map[key] as Set<String>?)?.toMutableSet() ?: defValues
    override fun getInt(key: String, defValue: Int): Int = map[key] as Int? ?: defValue
    override fun getLong(key: String, defValue: Long): Long = map[key] as Long? ?: defValue
    override fun getFloat(key: String, defValue: Float): Float = map[key] as Float? ?: defValue
    override fun getBoolean(key: String, defValue: Boolean): Boolean = map[key] as Boolean? ?: defValue
    override fun contains(key: String): Boolean = map.containsKey(key)

    override fun edit(): SharedPreferences.Editor = Edit()

    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) { listeners += l }
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) { listeners -= l }

    /** Puts the edit into the copy; the keys that changed (null first when a non-empty copy was cleared). */
    private fun toMemory(clear: Boolean, changes: Map<String, Any?>): List<String?> = synchronized(lock) {
        val next = HashMap(map)
        val changed = ArrayList<String?>()
        if (clear && next.isNotEmpty()) { next.clear(); changed += null }
        for ((k, v) in changes) {
            if (v == null) { if (next.remove(k) != null) changed += k }
            else if (next[k] != v) { next[k] = v; changed += k }
        }
        if (changed.isNotEmpty()) map = next
        changed
    }

    private fun tell(keys: List<String?>) {
        if (keys.isEmpty() || listeners.isEmpty()) return
        onMain(Runnable { for (k in keys) for (l in listeners) l.onSharedPreferenceChanged(this, k) })
    }

    private inner class Edit : SharedPreferences.Editor {
        private val changes = LinkedHashMap<String, Any?>()
        private var clear = false

        override fun putString(key: String, value: String?) = apply { synchronized(this) { changes[key] = value } }
        override fun putStringSet(key: String, values: MutableSet<String>?) = apply { synchronized(this) { changes[key] = values?.toSet() } }
        override fun putInt(key: String, value: Int) = apply { synchronized(this) { changes[key] = value } }
        override fun putLong(key: String, value: Long) = apply { synchronized(this) { changes[key] = value } }
        override fun putFloat(key: String, value: Float) = apply { synchronized(this) { changes[key] = value } }
        override fun putBoolean(key: String, value: Boolean) = apply { synchronized(this) { changes[key] = value } }
        override fun remove(key: String) = apply { synchronized(this) { changes[key] = null } }
        override fun clear() = apply { synchronized(this) { clear = true } }

        private fun take(): List<String?> = synchronized(this) {
            val keys = toMemory(clear, changes)
            changes.clear(); clear = false
            keys
        }

        override fun commit(): Boolean {
            val keys = take()
            val ok = persist(true)
            tell(keys)
            return ok
        }

        override fun apply() {
            val keys = take()
            if (keys.isNotEmpty()) persist(false)
            tell(keys)
        }
    }
}
