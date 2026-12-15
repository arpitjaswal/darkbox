package com.basicphone.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.FrameLayout

/**
 * Between sessions your phone is normal. This is Darkbox's own screen:
 * first-run setup (apps, how tight, friend key), then the home screen that starts the next 45 minutes.
 */
class StartActivity : Activity() {
    private enum class Step { WELCOME, APPS, EXIT, KEY }

    private var step: Step? = null          // null = home
    private var draftApps = mutableListOf<String>()
    private var draftExit = Prefs.Exit.FRIEND
    private var draftLayout = Prefs.Layout.BOTH
    private var draftKey: String? = null
    private var root: FrameLayout? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Prefs.setupDone(this)) { loadDraft(); step = Step.WELCOME }
    }

    override fun onResume() {
        super.onResume()
        if (Session.isActive(this)) { SessionActivity.bringToFront(this); finish(); return }
        hallway(light = true)
        render()
    }

    private fun loadDraft() {
        draftApps = Apps.allowed(this).toMutableList()
        draftExit = Prefs.exit(this); draftLayout = Prefs.layout(this); draftKey = null
    }

    private fun steps() = if (draftExit == Prefs.Exit.FRIEND) listOf(Step.APPS, Step.EXIT, Step.KEY) else listOf(Step.APPS, Step.EXIT)
    private fun go(s: Step?) { step = s; render() }

    private fun render() {
        val total = steps().size
        val n = steps().indexOf(step) + 1
        val firstRun = !Prefs.setupDone(this)
        val back: () -> Unit = {
            val i = steps().indexOf(step)
            go(if (i > 0) steps()[i - 1] else if (firstRun) Step.WELCOME else null)
        }
        when (step) {
            Step.WELCOME -> setContentView(Screens.welcome(this) { go(Step.APPS) })
            Step.APPS -> setContentView(Screens.pickApps(this, n, total, Apps.candidates(this), draftApps, draftLayout,
                { draftLayout = it }, back) { go(Step.EXIT) })
            Step.EXIT -> setContentView(Screens.pickExit(this, n, total, draftExit, { draftExit = it }, back) {
                if (draftExit == Prefs.Exit.FRIEND) { draftKey = Prefs.newKey(); go(Step.KEY) } else finishSetup()
            })
            Step.KEY -> setContentView(Screens.friendKey(this, n, total, draftKey ?: Prefs.newKey().also { draftKey = it },
                onShare = { shareKey() }, onBack = back, onNext = { finishSetup() }))
            null -> {
                val r = Screens.home(this, Screens.HomeModel(Lockdown.isOwner(this), Apps.items(this), Prefs.exit(this),
                    Session.count(this), Session.totalMs(this)),
                    onStart = { SessionActivity.beginSession(this); finish() },
                    onApps = { loadDraft(); go(Step.APPS) },
                    onMenu = { menu() })
                root = r; setContentView(r)
            }
        }
    }

    private fun finishSetup() {
        // keep the old key if you stayed on Friend key and didn't make a new one
        Prefs.save(this, draftApps, draftExit, draftLayout, if (draftExit == Prefs.Exit.FRIEND) draftKey else null)
        draftKey = null
        go(null)
    }

    private fun shareKey() {
        val k = draftKey ?: return
        val text = "Hold on to this for me: $k\n\nIt's the key that ends my Darkbox focus session early. If I call asking for it, make me earn it."
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Send key"))
    }

    private fun menu() {
        val r = root ?: return
        var sheet: android.view.View? = null
        val close = { sheet?.let { r.removeView(it) }; Unit }
        val rows = mutableListOf<Triple<Glyph.Kind, String, () -> Unit>>(
            Triple(Glyph.Kind.CHECK, "Change apps") { close(); loadDraft(); go(Step.APPS) },
            Triple(Glyph.Kind.LOCK, "Change how tight") { close(); loadDraft(); go(Step.EXIT) },
        )
        if (Lockdown.isOwner(this)) rows += Triple(Glyph.Kind.CLOSE, "Remove device owner") { close(); confirmRemove() }
        sheet = Screens.sheet(this, "Settings", rows, close, danger = if (Lockdown.isOwner(this)) 2 else -1)
        r.addView(sheet)
    }

    @Deprecated("Back closes setup or the sheet")
    override fun onBackPressed() {
        val r = root
        if (step == null && r != null && r.childCount > 2) { r.removeViewAt(r.childCount - 1); return }
        if (step != null && Prefs.setupDone(this)) { go(null); return }
        @Suppress("DEPRECATION") super.onBackPressed()
    }

    private fun confirmRemove() {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("Remove device owner?")
            .setMessage("Darkbox will no longer be able to lock the phone, and you can uninstall it. Setting it up again needs adb.")
            .setPositiveButton("Remove") { _, _ -> Lockdown.removeCompletely(this); render() }
            .setNegativeButton("Cancel", null).show()
    }
}
