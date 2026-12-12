package org.southtyrol.transit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MainActivityExtrasTest {
    @Test fun sanitizeStopKeyAcceptsValidTransitIds() {
        assertEquals("it:22021:468", MainActivity.sanitizeStopKey("it:22021:468"))
        assertEquals("de:09162:100", MainActivity.sanitizeStopKey("de:09162:100"))
        assertEquals("66000468", MainActivity.sanitizeStopKey("66000468"))
        assertEquals("it:22021:468", MainActivity.sanitizeStopKey("  it:22021:468  "))
    }

    @Test fun sanitizeStopKeyRejectsBlankOversizedAndControlChars() {
        assertNull(MainActivity.sanitizeStopKey(null))
        assertNull(MainActivity.sanitizeStopKey(""))
        assertNull(MainActivity.sanitizeStopKey("   \t  "))
        assertNull(MainActivity.sanitizeStopKey("a".repeat(129)))
        assertNull(MainActivity.sanitizeStopKey("it:22021\n:468"))
        assertNull(MainActivity.sanitizeStopKey("it:22021\r:468"))
        assertNull(MainActivity.sanitizeStopKey("it:22021\u0000:468"))
    }

    @Test fun sanitizeStopNameStripsControlCharsTrimsAndCapsLength() {
        assertEquals("", MainActivity.sanitizeStopName(null))
        assertEquals("Bolzano", MainActivity.sanitizeStopName("  Bol\nzano\u0000  "))
        assertEquals(200, MainActivity.sanitizeStopName("x".repeat(250)).length)
    }
}
