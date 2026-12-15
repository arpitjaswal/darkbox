package com.basicphone.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test fun durations() {
        assertEquals("0m", Screens.duration(0))
        assertEquals("45m", Screens.duration(45 * 60_000L))
        assertEquals("1h", Screens.duration(60 * 60_000L))
        assertEquals("9h 45m", Screens.duration((9 * 60 + 45) * 60_000L))
    }
    @Test fun clockRoundsUp() {
        assertEquals("45:00", Screens.clock(Session.LENGTH_MS))
        assertEquals("28:42", Screens.clock(1_722_000))
        assertEquals("0:01", Screens.clock(1))      // never shows 0:00 while time is left
        assertEquals("0:00", Screens.clock(0))
    }
    @Test fun exitLines() {
        assertEquals("No way out until it ends.", Screens.exitLine(Prefs.Exit.NONE))
        assertEquals("Only your friend's key ends it early.", Screens.exitLine(Prefs.Exit.FRIEND))
    }
}
