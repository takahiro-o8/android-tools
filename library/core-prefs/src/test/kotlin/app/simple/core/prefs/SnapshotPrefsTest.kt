package app.simple.core.prefs

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The SharedPreferences face of a store (made for Launcher ADR-0060, shared since 1.3.0): same rules as Android's own. */
class SnapshotPrefsTest {
    private val writes = mutableListOf<Boolean>()
    private var ok = true
    private fun prefs(initial: Map<String, Any> = emptyMap()) =
        SnapshotPrefs(initial, { sync -> writes += sync; ok }, { it.run() })

    @Test fun readsTheCarriedOverValuesAndDefaults() {
        val p = prefs(mapOf("columns" to 6, "show_names" to false, "motif" to "fish", "at" to 5L, "giant" to 2f,
            "clear_flags5" to setOf("app:a/.B=3")))
        assertEquals(6, p.getInt("columns", 5))
        assertEquals(6, p.getInt("rows", 6))
        assertFalse(p.getBoolean("show_names", true))
        assertEquals("fish", p.getString("motif", null))
        assertEquals(5L, p.getLong("at", 0))
        assertEquals(2f, p.getFloat("giant", 1f))
        assertEquals(setOf("app:a/.B=3"), p.getStringSet("clear_flags5", null))
        assertNull(p.getStringSet("none", null))
        assertTrue(p.contains("motif"))
        assertFalse(p.contains("none"))
        assertEquals(6, p.all.size)
    }

    @Test(expected = ClassCastException::class)
    fun wrongTypeThrowsLikeAndroid() { prefs(mapOf("columns" to 6)).getString("columns", null) }

    @Test fun applyChangesTheCopyAtOnceAndWritesBehind() {
        val p = prefs()
        p.edit().putInt("columns", 4).putStringSet("s", mutableSetOf("a")).apply()
        assertEquals(4, p.getInt("columns", 5))
        assertEquals(listOf(false), writes)
        assertEquals(mapOf("columns" to 4, "s" to setOf("a")), p.snapshot())
        // nothing changed: nothing to write
        p.edit().putInt("columns", 4).apply()
        assertEquals(listOf(false), writes)
    }

    @Test fun commitWaitsAndSaysWhetherItWasWritten() {
        val p = prefs()
        assertTrue(p.edit().putBoolean("repin", true).commit())
        assertEquals(listOf(true), writes)
        ok = false
        assertFalse(p.edit().putBoolean("repin", false).commit())
        assertFalse(p.getBoolean("repin", true))   // the copy has it anyway (as Android's memory does)
    }

    @Test fun nullAndRemoveDeleteAndClearComesFirst() {
        val p = prefs(mapOf("a" to 1, "b" to "x", "c" to setOf("y")))
        p.edit().putString("b", null).putStringSet("c", null).apply()
        assertEquals(mapOf("a" to 1), p.snapshot())
        // clear() runs before the puts of the same edit, whatever the order they were called in
        p.edit().putInt("z", 9).clear().apply()
        assertEquals(mapOf("z" to 9), p.snapshot())
        p.edit().remove("z").apply()
        assertTrue(p.all.isEmpty())
    }

    @Test fun setsAreCopied() {
        val p = prefs()
        val mine = mutableSetOf("a")
        p.edit().putStringSet("s", mine).apply()
        mine += "b"
        assertEquals(setOf("a"), p.getStringSet("s", null))
        p.getStringSet("s", null)!!.add("c")
        assertEquals(setOf("a"), p.getStringSet("s", null))
        p.all.clear()
        assertEquals(1, p.all.size)
    }

    @Test fun listenersHearWhatReallyChanged() {
        val p = prefs(mapOf("a" to 1, "b" to 2))
        val heard = mutableListOf<String?>()
        val l = SharedPreferences.OnSharedPreferenceChangeListener { sp, k -> assertTrue(sp === p); heard += k }
        p.registerOnSharedPreferenceChangeListener(l)
        p.edit().putInt("a", 1).putInt("b", 3).remove("none").apply()
        assertEquals(listOf<String?>("b"), heard)
        heard.clear()
        p.edit().clear().putInt("c", 1).commit()
        assertEquals(listOf(null, "c"), heard)
        heard.clear()
        p.unregisterOnSharedPreferenceChangeListener(l)
        p.edit().putInt("c", 2).apply()
        assertTrue(heard.isEmpty())
    }
}
