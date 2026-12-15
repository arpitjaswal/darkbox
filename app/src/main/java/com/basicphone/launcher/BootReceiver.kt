package com.basicphone.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Rebooted mid-session? Straight back into the box, with the time you had left. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Intent.ACTION_BOOT_COMPLETED && i.action != Intent.ACTION_LOCKED_BOOT_COMPLETED) return
        if (!Session.isActive(c)) return
        Session.checkpoint(c)      // rebase onto the new boot; off-time didn't count
        Lockdown.begin(c)
        SessionService.start(c)
        SessionActivity.bringToFront(c)
    }
}
