package com.basicphone.launcher

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import rikka.shizuku.Shizuku
import com.basicphone.launcher.OwnerScreens.Item
import com.basicphone.launcher.OwnerScreens.Page
import com.basicphone.launcher.OwnerScreens.Tone
import com.basicphone.launcher.OwnerSetup.Stage

/**
 * "Make it unbreakable": makes Darkbox device owner on the phone itself through Shizuku.
 * Each page is worked out from the phone's real state, so you can leave for Settings or Shizuku and come back.
 */
class OwnerActivity : Activity() {
    private lateinit var shell: OwnerSetup.Shell
    private var introSeen = false
    private var blockers: List<OwnerSetup.Blocker>? = null
    private var checking = false
    private var checkFailed = false
    private var busy = false
    private var error: String? = null
    private var shown: Page? = null
    private val main = Handler(Looper.getMainLooper())

    private val onBinder = Shizuku.OnBinderReceivedListener { runOnUiThread { render() } }
    private val onDead = Shizuku.OnBinderDeadListener { runOnUiThread { render() } }
    private val onPermission = Shizuku.OnRequestPermissionResultListener { _, _ -> runOnUiThread { render() } }
    private val poll = object : Runnable {
        override fun run() { render(); main.postDelayed(this, 1500) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shell = OwnerSetup.shellFor(this)
        introSeen = savedInstanceState?.getBoolean("intro") ?: false
        try {
            Shizuku.addBinderReceivedListenerSticky(onBinder)
            Shizuku.addBinderDeadListener(onDead)
            Shizuku.addRequestPermissionResultListener(onPermission)
        } catch (_: Throwable) {}
    }

    override fun onSaveInstanceState(out: Bundle) { super.onSaveInstanceState(out); out.putBoolean("intro", introSeen) }

    override fun onResume() {
        super.onResume()
        hallway(light = true)
        if (!busy) { blockers = null; checkFailed = false }    // you may have signed in or out while away
        shown = null
        render()
        main.postDelayed(poll, 1500)                            // Shizuku starting or Developer options turning on
    }

    override fun onPause() { main.removeCallbacks(poll); super.onPause() }

    override fun onDestroy() {
        try {
            Shizuku.removeBinderReceivedListener(onBinder)
            Shizuku.removeBinderDeadListener(onDead)
            Shizuku.removeRequestPermissionResultListener(onPermission)
        } catch (_: Throwable) {}
        super.onDestroy()
    }

    private fun stage() = OwnerSetup.stage(Lockdown.isOwner(this), introSeen, shell, blockers)

    internal fun render() {
        val s = stage()
        if (s == Stage.ACCOUNTS && blockers == null && !checking && !checkFailed) { check(); return }   // check() renders
        val p = page(this, s, shell, blockers, checking, checkFailed, busy, error)
        if (p == shown) return                                  // nothing changed: don't rebuild or re-animate
        shown = p
        setContentView(OwnerScreens.page(this, p, ::act) { finish() })
    }


    @Deprecated("Back leaves the wizard")
    override fun onBackPressed() { finish() }

    private fun check() {
        checking = true; render()
        OwnerSetup.background(this, { OwnerSetup.blockers(this, shell) }) { r ->
            checking = false
            r.onSuccess { blockers = it }.onFailure { checkFailed = true }
            render()
        }
    }

    private fun activate() {
        busy = true; error = null; render()
        OwnerSetup.background(this, { shell.run(OwnerSetup.command(this)) }) { r ->
            busy = false
            if (Lockdown.isOwner(this)) { OwnerSetup.turnOffDebugging(this); error = null }
            else {
                r.onSuccess { (code, out) -> error = OwnerSetup.explain(code, out) ?: "Android said it worked, but Darkbox isn't owner. Try again." }
                 .onFailure { error = "Shizuku stopped. Start it again in Shizuku, then try again." }
                blockers = null                                 // look again: an account may have come back
            }
            render()
        }
    }

    private fun act(a: String) {
        when (a) {
            "intro" -> { introSeen = true; render() }
            "adb" -> showAdb()
            "play" -> open(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${OwnerSetup.SHIZUKU}")),
                Intent(Intent.ACTION_VIEW, Uri.parse(OwnerSetup.SHIZUKU_PLAY)))
            "github" -> open(Intent(Intent.ACTION_VIEW, Uri.parse(OwnerSetup.SHIZUKU_GITHUB)))
            "about" -> open(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS), Intent(Settings.ACTION_SETTINGS))
            "devopts" -> open(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS), Intent(Settings.ACTION_SETTINGS))
            "shizuku" -> packageManager.getLaunchIntentForPackage(OwnerSetup.SHIZUKU)?.let { open(it) } ?: act("play")
            "shizuku-info" -> open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${OwnerSetup.SHIZUKU}")))
            "allow" -> try { shell.ask() } catch (_: Throwable) { render() }
            "accounts" -> open(Intent(Settings.ACTION_SYNC_SETTINGS), Intent(Settings.ACTION_SETTINGS))
            "users" -> open(Intent("android.settings.USER_SETTINGS"), Intent(Settings.ACTION_SETTINGS))
            "recheck" -> { blockers = null; checkFailed = false; error = null; render() }
            "activate" -> activate()
            "done" -> finish()
        }
    }

    private fun open(vararg tries: Intent) {
        for (i in tries) try { startActivity(i); return } catch (_: ActivityNotFoundException) {} catch (_: SecurityException) {}
    }

    private fun showAdb() = showAdb(this)

    companion object {
        const val TOTAL = 5

        fun showAdb(a: Activity) {
            MaterialAlertDialogBuilder(a)
                .setTitle("Use a computer instead")
                .setMessage("Sign out of all accounts, turn on USB debugging, connect the phone and run:\n\nadb shell ${OwnerSetup.command(a)}")
                .setPositiveButton("Copy command") { _, _ ->
                    val cm = a.getSystemService(android.content.ClipboardManager::class.java)
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("adb", "adb shell ${OwnerSetup.command(a)}"))
                }
                .setNegativeButton("Close", null).show()
        }

        /** Each page, from state alone. */
        fun page(c: Context, s: Stage, shell: OwnerSetup.Shell, blockers: List<OwnerSetup.Blocker>?,
                 checking: Boolean, checkFailed: Boolean, busy: Boolean, error: String?): Page = when (s) {
            Stage.INTRO -> Page(0, 0, "Make it\nunbreakable.",
                "Darkbox needs one deep permission to lock home, notifications and restart. About 5 minutes, on this phone.",
                listOf(
                    Item("Get Shizuku", "A free helper app that hands Darkbox the permission. Remove it after if you like."),
                    Item("Turn on Wireless debugging", "A switch in Developer options. Needs Wi-Fi. Darkbox turns it off again."),
                    Item("Sign out of accounts for a minute", "Android's rule, not ours. Nothing is deleted; you sign back in right after."),
                ), "Let's do it", "intro", "I have a computer", "adb", back = true)

            Stage.GET -> if (shell.installed()) Page(1, TOTAL, "Update Shizuku", "Your Shizuku is too old for Darkbox. Update it, then come back.",
                emptyList(), "Open Google Play", "play", "Not on Play? Get it from GitHub", "github")
            else Page(1, TOTAL, "Get Shizuku", "It's free and open source. Install it, then come back here.",
                listOf(Item("Install Shizuku", "On Google Play, by Rikka Apps.", action = "play")),
                "Open Google Play", "play", "Not on Play? Get it from GitHub", "github")

            Stage.START -> if (!OwnerSetup.hasWirelessDebugging()) Page(2, TOTAL, "Start Shizuku",
                "On your Android version Shizuku can only start from a computer, once. Shizuku shows the command.",
                listOf(Item("Open Shizuku", "Follow “Start by connecting to a computer”.", action = "shizuku")),
                "Open Shizuku", "shizuku", "Skip Shizuku, use a computer", "adb")
            else {
                val dev = OwnerSetup.devOptionsOn(c)
                Page(2, TOTAL, "Start Shizuku", "Shizuku walks you through it. This page moves on by itself once Shizuku is running.",
                    listOf(
                        if (dev) Item("Developer options are on", "", done = true)
                        else Item("Turn on Developer options", "About phone → tap Build number 7 times.", action = "about"),
                        Item("Pair Shizuku", "In Shizuku tap Pairing, turn on Wireless debugging, tap “Pair with code”, type the code into Shizuku's notification.", action = "shizuku"),
                        Item("Tap Start", "Back in Shizuku, under “Start via Wireless debugging”.", action = "shizuku"),
                    ), "Open Shizuku", "shizuku", status = "Waiting for Shizuku…")
            }

            Stage.ALLOW -> if (shell.deniedForGood()) Page(3, TOTAL, "Let Darkbox in",
                "You said no earlier. In Shizuku, open Authorized applications and switch Darkbox on.",
                emptyList(), "Open Shizuku", "shizuku")
            else Page(3, TOTAL, "Let Darkbox in", "Tap Allow on the next prompt. Darkbox uses Shizuku once, to make itself device owner.",
                emptyList(), "Continue", "allow", status = "Shizuku is running", tone = Tone.OK)

            Stage.ACCOUNTS -> {
                val list = blockers.orEmpty()
                Page(4, TOTAL, "Sign out for a minute",
                    "Android only allows this with no accounts on the phone. Nothing is deleted: sign back in right after and it all syncs back.",
                    list.map { Item(it.title, it.detail, action = if (it.isUser) "users" else "accounts") },
                    if (list.isNotEmpty() && list.all { it.isUser }) "Open users & profiles" else "Open accounts",
                    if (list.isNotEmpty() && list.all { it.isUser }) "users" else "accounts",
                    "Check again", "recheck",
                    status = when {
                        checkFailed -> "Couldn't check. Is Shizuku still running?"
                        checking || blockers == null -> "Checking what's signed in…"
                        error != null -> error
                        else -> "Tip: don't open these apps until you're done, or they may sign back in."
                    },
                    tone = when {
                        checkFailed -> Tone.ERROR
                        checking || blockers == null -> Tone.WAIT
                        error != null -> Tone.ERROR
                        else -> Tone.INFO
                    })
            }

            Stage.ACTIVATE -> Page(5, TOTAL, "Last step",
                "Darkbox becomes device owner. It only ever locks the phone when you slide to start a session.",
                listOf(Item("No accounts signed in", "", done = true), Item("Shizuku is ready", "", done = true)),
                "Make Darkbox device owner", "activate", busy = busy,
                status = error ?: if (busy) "Asking Android…" else null, tone = if (error != null) Tone.ERROR else Tone.WAIT)

            Stage.DONE -> {
                val wifi = OwnerSetup.wirelessDebuggingOn(c)
                Page(0, 0, "Darkbox is set.", "It can lock the phone now, but only when you slide to start a session.",
                    listOfNotNull(
                        Item("Sign back in", "Add Google and your other accounts again.", action = "accounts"),
                        if (wifi) Item("Turn off Wireless debugging", "Developer options → Wireless debugging.", action = "devopts")
                        else Item("Wireless debugging is off", "", done = true),
                        if (shell.installed()) Item("Remove Shizuku if you like", "Darkbox doesn't need it any more.", action = "shizuku-info") else null,
                    ), "Done", "done", back = false)
            }
        }
    }
}
