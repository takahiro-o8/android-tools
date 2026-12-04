package app.simple.core.prefs

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Test

/** The values written to and read from a DataStore keep their names and types (Launcher ADR-0060). */
class PrefsValuesTest {
    private val values: Map<String, Any> = mapOf(
        "show_names" to true, "columns" to 6, "restored_at" to 1_764_000_000_000L, "flock_giant" to 2f,
        "motif" to "fish", "clear_flags5" to setOf("app:a/.B=3", "widget:c/.D=17"), "empty" to emptySet<String>(),
    )

    @Test fun roundTrip() {
        assertEquals(values, PrefsValues.toMap(PrefsValues.toPreferences(values)))
    }

    /** What SharedPreferencesMigration makes of a SharedPreferences file: the same keys and types. */
    @Test fun readsWhatTheMigrationWrites() {
        val migrated = preferencesOf(
            booleanPreferencesKey("show_names") to true, intPreferencesKey("columns") to 6,
            longPreferencesKey("restored_at") to 1_764_000_000_000L, floatPreferencesKey("flock_giant") to 2f,
            stringPreferencesKey("motif") to "fish", stringSetPreferencesKey("clear_flags5") to setOf("app:a/.B=3", "widget:c/.D=17"),
            stringSetPreferencesKey("empty") to emptySet(),
        )
        assertEquals(values, PrefsValues.toMap(migrated))
        assertEquals(migrated, PrefsValues.toPreferences(values))
    }
}
