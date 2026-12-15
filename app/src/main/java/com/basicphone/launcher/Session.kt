package com.basicphone.launcher

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/**
 * One 45-minute session. Time is counted on the phone's uptime clock, not the wall clock:
 *  • changing the date/time does nothing;
 *  • time while the phone is switched off does NOT count, so rebooting can't skip the session.
 * Remaining time is checkpointed every few seconds; after a reboot it resumes from the last checkpoint.
 *
 * Early-exit rules are stored as points on that same clock ("when remaining drops to X"),
 * so a reboot can't shorten a cool-down or a key lock-out either.
 */
object Session {
    const val LENGTH_MS = 45 * 60_000L
    const val COOLDOWN_MS = 10 * 60_000L
    const val KEY_LOCKOUT_MS = 5 * 60_000L
    const val KEY_TRIES = 3

    private fun sp(c: Context) = c.createDeviceProtectedStorageContext().getSharedPreferences("session", Context.MODE_PRIVATE)
    private fun boot(c: Context) = Settings.Global.getInt(c.contentResolver, Settings.Global.BOOT_COUNT, 0)

    fun isActive(c: Context) = sp(c).getBoolean("active", false)

    fun remaining(c: Context): Long {
        val p = sp(c)
        if (!p.getBoolean("active", false)) return 0
        val rem = p.getLong("rem", LENGTH_MS)
        return if (p.getInt("boot", -1) == boot(c))
            (rem - (SystemClock.elapsedRealtime() - p.getLong("ck", 0))).coerceAtLeast(0)
        else rem // rebooted: off-time doesn't count
    }

    fun checkpoint(c: Context) {
        if (!isActive(c)) return
        val r = remaining(c)
        sp(c).edit().putLong("rem", r).putLong("ck", SystemClock.elapsedRealtime()).putInt("boot", boot(c)).commit()
    }

    fun start(c: Context) {
        sp(c).edit().putBoolean("active", true).putLong("rem", LENGTH_MS)
            .putLong("ck", SystemClock.elapsedRealtime()).putInt("boot", boot(c))
            .putLong("exitAt", -1).putInt("fails", 0).putLong("lockAt", -1).putBoolean("early", false).commit()
    }

    // ---------------------------------------------------------------- cool-down exit

    /** Start the cool-down: the exit opens once 10 more minutes have passed inside the box. */
    fun requestExit(c: Context) { checkpoint(c); sp(c).edit().putLong("exitAt", (remaining(c) - COOLDOWN_MS).coerceAtLeast(0)).commit() }
    fun cancelExit(c: Context) = sp(c).edit().putLong("exitAt", -1).commit()

    /** null = not requested; 0 = open now; otherwise ms until it opens. */
    fun exitWait(c: Context): Long? {
        val at = sp(c).getLong("exitAt", -1); if (at < 0) return null
        return (remaining(c) - at).coerceAtLeast(0)
    }

    // ---------------------------------------------------------------- friend key

    /** ms until the keypad accepts tries again (0 = now). */
    fun keyLockedFor(c: Context): Long {
        val at = sp(c).getLong("lockAt", -1); if (at < 0) return 0
        val left = remaining(c) - at
        if (left <= 0) { sp(c).edit().putLong("lockAt", -1).putInt("fails", 0).commit(); return 0 }
        return left
    }

    /** Returns true if the key is right. Three wrong tries lock the keypad for 5 minutes. */
    fun tryKey(c: Context, key: String): Boolean {
        if (keyLockedFor(c) > 0) return false
        if (Prefs.checkKey(c, key)) return true
        val p = sp(c); val fails = p.getInt("fails", 0) + 1
        val e = p.edit().putInt("fails", fails)
        if (fails >= KEY_TRIES) e.putLong("lockAt", (remaining(c) - KEY_LOCKOUT_MS).coerceAtLeast(0))
        e.commit()
        return false
    }

    fun triesLeft(c: Context) = (KEY_TRIES - sp(c).getInt("fails", 0)).coerceAtLeast(0)

    // ---------------------------------------------------------------- end

    /**
     * Ends the session. Returns false if it was already over (so only one caller does the cleanup).
     * Only full sessions count; early ones add the time actually spent.
     */
    @Synchronized fun finish(c: Context, early: Boolean = false): Boolean {
        val p = sp(c)
        if (!p.getBoolean("active", false)) return false
        val spent = if (early) LENGTH_MS - remaining(c) else LENGTH_MS
        p.edit().putBoolean("active", false).putBoolean("early", early).putLong("lastSpent", spent)
            .putInt("count", p.getInt("count", 0) + if (early) 0 else 1)
            .putLong("total", p.getLong("total", 0) + spent).commit()
        return true
    }

    fun lastWasEarly(c: Context) = sp(c).getBoolean("early", false)
    fun lastSpent(c: Context) = sp(c).getLong("lastSpent", LENGTH_MS)
    fun count(c: Context) = sp(c).getInt("count", 0)
    fun totalMs(c: Context) = sp(c).getLong("total", 0)
}
