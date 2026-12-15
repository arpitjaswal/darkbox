package com.basicphone.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle

/** Between sessions: your phone is normal. This screen starts the next 45 minutes. */
class StartActivity : Activity() {
    override fun onResume() {
        super.onResume()
        if (Session.isActive(this)) { SessionActivity.bringToFront(this); finish(); return }
        hallway(light = true)
        render()
    }

    private fun render() = setContentView(Screens.start(this,
        Screens.StartModel(Lockdown.isOwner(this), Apps.items(this), Session.count(this), Session.totalMs(this)),
        Prefs.layout(this), onLayout = { Prefs.setLayout(this, it) },
        onStart = { SessionActivity.beginSession(this); finish() },
        onRemove = { confirmRemove() }))

    private fun confirmRemove() {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Remove device owner?")
            .setMessage("Darkbox will no longer be able to lock the phone, and you can uninstall it. Setting it up again needs adb.")
            .setPositiveButton("Remove") { _, _ -> Lockdown.removeCompletely(this); render() }
            .setNegativeButton("Cancel", null).show()
    }
}
