package app.simple.core.runtime

import org.junit.Assert.assertEquals
import org.junit.Test

class CrashLogTest {
    @Test
    fun newestFirstAndKeepsFive() {
        var log = ""
        for (i in 1..7) log = CrashLog.prepend(log, "e$i")
        assertEquals(listOf("e7", "e6", "e5", "e4", "e3"), log.split(CrashLog.SEPARATOR))
    }

    @Test
    fun emptyOldLog() {
        assertEquals("only", CrashLog.prepend("", "only"))
    }
}
