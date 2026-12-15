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
    private var root: android.widget.FrameLayout? = null
    private var keypad: Screens.Keypad? = null
    private var sheet: com.google.android.material.bottomsheet.BottomSheetDialog? = null

    private val tick = object : Runnable {
        override fun run() {
            val left = Session.remaining(this@SessionActivity)
            if (!Session.isActive(this@SessionActivity) || left <= 0) {
                endSession(this@SessionActivity); showDone(); return
            }
            handle?.update(left)
            handle?.exit?.set(exitState())
            keypad?.tick()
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
            val (view, h) = Screens.session(this, Apps.items(this), Prefs.layout(this), backAt, exitState(), this)
            handle = h; root = view; keypad = null; setContentView(view)
            handler.post(tick)
        } else if (showingDone) showDone()
        else { startActivity(Intent(this, StartActivity::class.java)); finish() }
    }

    override fun onPause() { super.onPause(); handler.removeCallbacks(tick) }
    override fun onDestroy() { closeKeypad(); super.onDestroy() }

    private fun inLockTask() =
        getSystemService(ActivityManager::class.java).lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE

    private fun showDone() {
        handler.removeCallbacks(tick); handle = null; closeKeypad(); showingDone = true
        if (inLockTask()) try { stopLockTask() } catch (_: Exception) {}
        hallway(light = true)
        setContentView(Screens.done(this, Session.lastWasEarly(this), Session.lastSpent(this), Session.count(this), Session.totalMs(this),
            onAgain = { beginSession(this) },
            onClose = { showingDone = false; finishAndRemoveTask(); goToNormalHome() }))
    }

    private fun goToNormalHome() = startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    override fun openApp(pkg: String) {
        if (!Apps.launch(this, pkg)) Toast.makeText(this, "Can't open ${Apps.label(this, pkg)}", Toast.LENGTH_SHORT).show()
    }

    private fun exitState(): Screens.ExitState = when (Prefs.exit(this)) {
        Prefs.Exit.NONE -> Screens.ExitState.None
        Prefs.Exit.FRIEND -> if (Prefs.hasKey(this)) Screens.ExitState.Friend else Screens.ExitState.None
        Prefs.Exit.COOLDOWN -> when (val w = Session.exitWait(this)) {
            null -> Screens.ExitState.CoolIdle
            0L -> Screens.ExitState.CoolOpen
            else -> Screens.ExitState.CoolWait(w)
        }
    }

    override fun useKey() {
        if (keypad != null || Prefs.exit(this) != Prefs.Exit.FRIEND) return
        val k = Screens.Keypad(this,
            locked = { Session.keyLockedFor(this).takeIf { it > 0 }?.let { "Too many wrong tries. Try again in ${Screens.clock(it)}." } },
            check = { code ->
                if (Session.tryKey(this, code)) { endSession(this, early = true); null }
                else if (Session.keyLockedFor(this) > 0) "Too many wrong tries."
                else "Wrong key. ${Session.triesLeft(this)} ${if (Session.triesLeft(this) == 1) "try" else "tries"} left."
            },
            onClose = { closeKeypad() })
        keypad = k
        // Material bottom sheet holding the keypad
        sheet = com.google.android.material.bottomsheet.BottomSheetDialog(themed(true)).apply {
            setContentView(k); behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
            behavior.skipCollapsed = true; setOnDismissListener { keypad = null; sheet = null }; show()
        }
    }

    private fun closeKeypad() { sheet?.dismiss(); sheet = null; keypad = null }

    override fun requestExit() { if (Prefs.exit(this) == Prefs.Exit.COOLDOWN) Session.requestExit(this); handle?.exit?.set(exitState()) }
    override fun cancelExit() { Session.cancelExit(this); handle?.exit?.set(exitState()) }
    override fun leaveNow() { if (Prefs.exit(this) == Prefs.Exit.COOLDOWN && Session.exitWait(this) == 0L) endSession(this, early = true) }

    @Deprecated("Back does nothing in the box")
    override fun onBackPressed() {
        if (keypad != null) { closeKeypad(); return }
        if (showingDone) { finishAndRemoveTask(); goToNormalHome() }
    }

    companion object {
        private const val EXTRA_DONE = "done"

        fun beginSession(c: Context) {
            if (!Lockdown.isOwner(c)) return
            Session.start(c)
            Lockdown.begin(c)
            SessionService.start(c)
            bringToFront(c)
        }

        fun endSession(c: Context, early: Boolean = false) {
            if (!Session.finish(c, early)) return
            Lockdown.end(c)
            SessionService.stop(c)
            c.startActivity(Intent(c, SessionActivity::class.java).putExtra(EXTRA_DONE, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }

        fun bringToFront(c: Context) = c.startActivity(Intent(c, SessionActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
}
