package com.basicphone.launcher

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/**
 * One 45-minute session. Time is counted on the phone's uptime clock, not the wall clock:
 *  • changing the date/time does nothing;
 *  • time while the phone is switched off does NOT count, so rebooting can't skip the session.
 * Remaining time is checkpointed every few seconds; after a reboot it resumes from the last checkpoint.
 */
object Session {
    const val LENGTH_MS = 45 * 60_000L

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
            .putLong("ck", SystemClock.elapsedRealtime()).putInt("boot", boot(c)).commit()
    }

    /** Ends the session. Returns false if it was already over (so only one caller does the cleanup). */
    @Synchronized fun finish(c: Context): Boolean {
        val p = sp(c)
        if (!p.getBoolean("active", false)) return false
        p.edit().putBoolean("active", false)
            .putInt("count", p.getInt("count", 0) + 1)
            .putLong("total", p.getLong("total", 0) + LENGTH_MS).commit()
        return true
    }

    fun count(c: Context) = sp(c).getInt("count", 0)
    fun totalMs(c: Context) = sp(c).getLong("total", 0)
}
