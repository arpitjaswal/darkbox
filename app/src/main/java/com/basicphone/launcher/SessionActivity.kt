package com.basicphone.launcher

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import android.widget.Toast

/**
 * The box. While a session runs this is the home screen (via the SessionHome alias) and the lock-task root.
 * Home and Back always land here; Recents, notifications and the power menu don't exist.
 */
class SessionActivity : Activity(), Screens.SessionActions {
    private val handler = Handler(Looper.getMainLooper())
    private var handle: Screens.SessionHandle? = null
    private var showingDone = false

    private val tick = object : Runnable {
        override fun run() {
            val left = Session.remaining(this@SessionActivity)
            if (!Session.isActive(this@SessionActivity) || left <= 0) {
                endSession(this@SessionActivity); showDone(); return
            }
            handle?.update(left)
            handler.postDelayed(this, 100)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showingDone = intent.getBooleanExtra(EXTRA_DONE, false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_DONE, false)) showingDone = true
    }

    override fun onResume() {
        super.onResume()
        if (Session.isActive(this)) {
            showingDone = false
            hallway(light = false)
            Lockdown.begin(this)
            if (!inLockTask()) try { startLockTask() } catch (_: Exception) {}
            SessionService.start(this)
            val backAt = DateFormat.getTimeFormat(this).format(System.currentTimeMillis() + Session.remaining(this))
            val (view, h) = Screens.session(this, Apps.items(this), Prefs.layout(this), backAt, this)
            handle = h; setContentView(view)
            handler.post(tick)
        } else if (showingDone) showDone()
        else { startActivity(Intent(this, StartActivity::class.java)); finish() }
    }

    override fun onPause() { super.onPause(); handler.removeCallbacks(tick) }

    private fun inLockTask() =
        getSystemService(ActivityManager::class.java).lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE

    private fun showDone() {
        handler.removeCallbacks(tick); handle = null; showingDone = true
        if (inLockTask()) try { stopLockTask() } catch (_: Exception) {}
        hallway(light = true)
        setContentView(Screens.done(this, Session.count(this), Session.totalMs(this),
            onAgain = { beginSession(this) },
            onClose = { showingDone = false; finishAndRemoveTask(); goToNormalHome() }))
    }

    private fun goToNormalHome() = startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    override fun openApp(pkg: String) {
        if (!Apps.launch(this, pkg)) Toast.makeText(this, "Can't open ${Apps.label(this, pkg)}", Toast.LENGTH_SHORT).show()
    }

    @Deprecated("Back does nothing in the box")
    override fun onBackPressed() { if (showingDone) { finishAndRemoveTask(); goToNormalHome() } }

    companion object {
        private const val EXTRA_DONE = "done"

        fun beginSession(c: Context) {
            if (!Lockdown.isOwner(c)) return
            Session.start(c)
            Lockdown.begin(c)
            SessionService.start(c)
            bringToFront(c)
        }

        fun endSession(c: Context) {
            if (!Session.finish(c)) return
            Lockdown.end(c)
            SessionService.stop(c)
            c.startActivity(Intent(c, SessionActivity::class.java).putExtra(EXTRA_DONE, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }

        fun bringToFront(c: Context) = c.startActivity(Intent(c, SessionActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
}
