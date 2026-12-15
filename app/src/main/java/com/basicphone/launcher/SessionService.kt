package com.basicphone.launcher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper

/**
 * Runs for the whole session, whatever app is open:
 *  • checkpoints the remaining time every 5 s (so a reboot only loses seconds);
 *  • when the screen turns off, puts the session screen back on top, so you always wake up in the box;
 *  • ends the session at 0:00 even if you're inside Uber or Maps.
 */
class SessionService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var ticks = 0

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val audio = getSystemService(AudioManager::class.java)
            val inCall = audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION
            if (!inCall && Session.isActive(c)) SessionActivity.bringToFront(c)
        }
    }

    private val loop = object : Runnable {
        override fun run() {
            if (!Session.isActive(this@SessionService)) { stopSelf(); return }
            if (Session.remaining(this@SessionService) <= 0) { SessionActivity.endSession(this@SessionService); stopSelf(); return }
            if (++ticks % 5 == 0) Session.checkpoint(this@SessionService)
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("session", "Session", NotificationManager.IMPORTANCE_MIN))
        val n = Notification.Builder(this, "session").setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("Darkbox session").setOngoing(true).build()
        // ServiceCompat passes the service type only where Android supports it (10+), so Android 9 doesn't crash
        androidx.core.app.ServiceCompat.startForeground(this, 1, n,
            if (android.os.Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0)
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
        handler.post(loop)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacks(loop)
        try { unregisterReceiver(screenOff) } catch (_: Exception) {}
        Session.checkpoint(this)
        super.onDestroy()
    }

    companion object {
        fun start(c: Context) = c.startForegroundService(Intent(c, SessionService::class.java))
        fun stop(c: Context) = c.stopService(Intent(c, SessionService::class.java))
    }
}
