package app.simple.core.prefs

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey

/**
 * A DataStore's values as the app reads them: key name → Boolean, Int, Long, Float, String or
 * Set<String>, the same types SharedPreferences held and SharedPreferencesMigration carries over
 * under the same names (Launcher ADR-0060). Pure, unit-tested.
 */
object PrefsValues {
    fun toMap(p: Preferences): Map<String, Any> = p.asMap().entries.associate { (k, v) -> k.name to v }

    fun toPreferences(m: Map<String, Any>): Preferences = mutablePreferencesOf().apply {
        for ((k, v) in m) when (v) {
            is Boolean -> set(booleanPreferencesKey(k), v)
            is Int -> set(intPreferencesKey(k), v)
            is Long -> set(longPreferencesKey(k), v)
            is Float -> set(floatPreferencesKey(k), v)
            is Double -> set(doublePreferencesKey(k), v)
            is String -> set(stringPreferencesKey(k), v)
            is Set<*> -> set(stringSetPreferencesKey(k), v.mapTo(LinkedHashSet()) { it.toString() })
            else -> {}   // nothing else is ever saved
        }
    }.toPreferences()
}
