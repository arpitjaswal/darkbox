package com.basicphone.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.basicphone.launcher.Kit.advance
import com.basicphone.launcher.Kit.app
import com.basicphone.launcher.Kit.minutes
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** The 45-minute clock and the early-exit rules. */
@RunWith(AndroidJUnit4::class)
class SessionLogicTest {
    @Test fun notActiveByDefault() {
        assertFalse(Session.isActive(app)); assertEquals(0, Session.remaining(app))
    }

    @Test fun countsDownOnUptime() {
        Session.start(app)
        assertEquals(Session.LENGTH_MS, Session.remaining(app))
        advance(minutes(10))
        assertEquals(35 * 60_000L, Session.remaining(app))
        advance(minutes(60))
        assertEquals(0, Session.remaining(app))     // never negative
    }

    @Test fun timeSwitchedOffDoesNotCount() {
        Session.start(app)
        advance(minutes(10)); Session.checkpoint(app)
        Kit.reboot()                    // phone restarted
        advance(minutes(30))            // time that passed while it was off
        assertEquals(35 * 60_000L, Session.remaining(app))
        Session.checkpoint(app)         // BootReceiver rebases onto the new boot
        advance(minutes(5))
        assertEquals(30 * 60_000L, Session.remaining(app))
    }

    @Test fun fullSessionCounts() {
        Session.start(app); advance(minutes(45))
        assertTrue(Session.finish(app))
        assertFalse(Session.finish(app))            // only one caller cleans up
        assertEquals(1, Session.count(app)); assertEquals(Session.LENGTH_MS, Session.totalMs(app))
        assertFalse(Session.lastWasEarly(app))
    }

    @Test fun earlyExitAddsTimeButNotACount() {
        Session.start(app); advance(minutes(23))
        assertTrue(Session.finish(app, early = true))
        assertEquals(0, Session.count(app)); assertEquals(23 * 60_000L, Session.totalMs(app))
        assertTrue(Session.lastWasEarly(app)); assertEquals(23 * 60_000L, Session.lastSpent(app))
    }

    @Test fun coolDownOpensAfterTenMinutes() {
        Session.start(app)
        assertNull(Session.exitWait(app))
        Session.requestExit(app)
        assertEquals(Session.COOLDOWN_MS, Session.exitWait(app))
        advance(minutes(9)); assertEquals(60_000L, Session.exitWait(app))
        advance(minutes(1)); assertEquals(0L, Session.exitWait(app))
    }

    @Test fun coolDownSurvivesReboot() {
        Session.start(app); Session.requestExit(app)
        advance(minutes(4)); Session.checkpoint(app)
        Kit.reboot(); advance(minutes(20))           // off-time doesn't shorten the wait
        assertEquals(6 * 60_000L, Session.exitWait(app))
    }

    @Test fun coolDownCanBeCancelledAndResetsNextSession() {
        Session.start(app); Session.requestExit(app); Session.cancelExit(app)
        assertNull(Session.exitWait(app))
        Session.requestExit(app); Session.finish(app, true); Session.start(app)
        assertNull(Session.exitWait(app))
    }

    @Test fun coolDownNearTheEndJustWaitsForTheEnd() {
        Session.start(app); advance(minutes(40))
        Session.requestExit(app)
        assertEquals(5 * 60_000L, Session.exitWait(app))   // never longer than the session itself
    }

    @Test fun friendKeyRightAndWrong() {
        Prefs.save(app, listOf("a"), Prefs.Exit.FRIEND, Prefs.Layout.BOTH, "482913")
        Session.start(app)
        assertFalse(Session.tryKey(app, "111111"))
        assertEquals(2, Session.triesLeft(app))
        assertTrue(Session.tryKey(app, "482913"))
    }

    @Test fun threeWrongTriesLockTheKeypadForFiveMinutes() {
        Prefs.save(app, listOf("a"), Prefs.Exit.FRIEND, Prefs.Layout.BOTH, "482913")
        Session.start(app)
        repeat(3) { assertFalse(Session.tryKey(app, "000000")) }
        assertEquals(Session.KEY_LOCKOUT_MS, Session.keyLockedFor(app))
        assertFalse("locked: even the right key fails", Session.tryKey(app, "482913"))
        advance(minutes(5))
        assertEquals(0, Session.keyLockedFor(app))
        assertEquals(3, Session.triesLeft(app))
        assertTrue(Session.tryKey(app, "482913"))
    }
}
