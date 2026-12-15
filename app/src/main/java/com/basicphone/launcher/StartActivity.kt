package com.basicphone.launcher

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.skydoves.powermenu.MenuAnimation
import com.skydoves.powermenu.PowerMenu
import com.skydoves.powermenu.PowerMenuItem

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
    private var menu: PowerMenu? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Prefs.setupDone(this)) { loadDraft(); step = Step.WELCOME }
    }

    override fun onResume() {
        super.onResume()
        if (Session.isActive(this)) { SessionActivity.bringToFront(this); finish(); return }
        hallway(light = true)
        render()
        Apps.warm(this)          // build the app list in the background so "Edit" opens instantly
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
                { draftLayout = it }, back, { go(Step.EXIT) }, icons = { a, iv -> Apps.loadIcon(this, a.pkg, iv) }))
            Step.EXIT -> setContentView(Screens.pickExit(this, n, total, draftExit, { draftExit = it }, back) {
                if (draftExit == Prefs.Exit.FRIEND) { draftKey = Prefs.newKey(); go(Step.KEY) } else finishSetup()
            })
            Step.KEY -> setContentView(Screens.friendKey(this, n, total, draftKey ?: Prefs.newKey().also { draftKey = it },
                onShare = { shareKey() }, onBack = back, onNext = { finishSetup() }))
            null -> {
                setContentView(Screens.home(this, Screens.HomeModel(Lockdown.isOwner(this), Apps.items(this), Prefs.exit(this),
                    Session.count(this), Session.totalMs(this)),
                    onStart = { SessionActivity.beginSession(this); finish() },
                    onApps = { loadDraft(); go(Step.APPS) },
                    onMenu = { showMenu(it) },
                    onSetup = { startActivity(Intent(this, OwnerActivity::class.java)) },
                    onAdb = { OwnerActivity.showAdb(this) }))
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

    /** Settings: a PowerMenu dropping from the settings button. */
    private fun showMenu(anchor: android.view.View) {
        val owner = Lockdown.isOwner(this)
        val items = mutableListOf(PowerMenuItem("Change apps", false, R.drawable.ic_apps), PowerMenuItem("Change how tight", false, R.drawable.ic_shield))
        if (owner) items += PowerMenuItem("Remove device owner", false, R.drawable.ic_logout)
        val m = PowerMenu.Builder(this).addItemList(items)
            .setAnimation(MenuAnimation.SHOWUP_TOP_RIGHT).setMenuRadius(dp(18).toFloat()).setMenuShadow(dp(8).toFloat())
            .setTextColor(T.PRIMARY).setTextSize(16).setIconColor(T.SECONDARY).setIconSize(22).setIconPadding(14)
            .setPadding(dp(8)).setWidth(dp(250)).setMenuColor(0xFFFFFFFF.toInt()).setSelectedEffect(false)
            .setShowBackground(true).setBackgroundAlpha(0.15f)
            .setOnMenuItemClickListener { pos, _ ->
                menu?.dismiss()
                when (pos) { 0 -> { loadDraft(); go(Step.APPS) }; 1 -> { loadDraft(); go(Step.EXIT) }; else -> confirmRemove() }
            }.build()
        menu = m; m.showAsDropDown(anchor, -dp(208), dp(4))
    }

    override fun onPause() { menu?.dismiss(); super.onPause() }

    @Deprecated("Back closes setup")
    override fun onBackPressed() {
        if (menu?.isShowing == true) { menu?.dismiss(); return }
        if (step != null && Prefs.setupDone(this)) { go(null); return }
        @Suppress("DEPRECATION") super.onBackPressed()
    }

    private fun confirmRemove() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Remove device owner?")
            .setMessage("Darkbox will no longer be able to lock the phone, and you can uninstall it. You can set it up again from the home screen.")
            .setPositiveButton("Remove") { _, _ -> Lockdown.removeCompletely(this); render() }
            .setNegativeButton("Cancel", null).show()
    }
}
