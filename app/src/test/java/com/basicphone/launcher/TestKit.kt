package com.basicphone.launcher

import android.app.Application
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** Shared helpers for the Robolectric tests. */
object Kit {
    val app: Application get() = ApplicationProvider.getApplicationContext()

    fun makeOwner() {
        val dpm = app.getSystemService(DevicePolicyManager::class.java)
        shadowOf(dpm).setDeviceOwner(Lockdown.admin(app))
    }

    /** Pretend an app is installed and shows up in the launcher. */
    fun install(pkg: String, label: String = pkg) {
        val ai = ApplicationInfo().apply { packageName = pkg; name = label; nonLocalizedLabel = label; flags = 0 }
        shadowOf(app.packageManager).installPackage(PackageInfo().apply { packageName = pkg; applicationInfo = ai })
        val ri = ResolveInfo().apply { activityInfo = ActivityInfo().apply { packageName = pkg; name = "$pkg.Main"; applicationInfo = ai; exported = true } }
        shadowOf(app.packageManager).addResolveInfoForIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), ri)
        shadowOf(app.packageManager).addResolveInfoForIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg), ri)
    }

    fun advance(d: Duration) = ShadowSystemClock.advanceBy(d)
    fun minutes(m: Long): Duration = Duration.ofMinutes(m)

    fun reboot() {
        val r = app.contentResolver
        Settings.Global.putInt(r, Settings.Global.BOOT_COUNT, Settings.Global.getInt(r, Settings.Global.BOOT_COUNT, 0) + 1)
    }

    fun all(v: View): List<View> = if (v is ViewGroup) listOf(v) + (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else listOf(v)
    fun texts(v: View) = all(v).filterIsInstance<TextView>().map { it.text.toString() }
    fun find(v: View, text: String): TextView = all(v).filterIsInstance<TextView>().firstOrNull { it.text.toString() == text }
        ?: throw AssertionError("No view with text \"$text\". On screen: ${texts(v).filter { it.isNotBlank() }}")
    /** Click a row in a (possibly scrolled) list: scrolls a RecyclerView until the text is on screen. */
    fun clickRow(root: View, text: String) {
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(50))   // let the frame lay the list out
        var t = all(root).filterIsInstance<TextView>().firstOrNull { it.text.toString() == text }
        if (t == null) {
            val rv = all(root).filterIsInstance<androidx.recyclerview.widget.RecyclerView>().first()
            for (i in 0 until rv.adapter!!.itemCount) {
                rv.scrollToPosition(i)
                rv.measure(View.MeasureSpec.makeMeasureSpec(rv.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(rv.height, View.MeasureSpec.EXACTLY))
                rv.layout(rv.left, rv.top, rv.right, rv.bottom)
                t = all(rv).filterIsInstance<TextView>().firstOrNull { it.text.toString() == text }
                if (t != null) break
            }
        }
        var v: View = t ?: run {
            val rv = all(root).filterIsInstance<androidx.recyclerview.widget.RecyclerView>().firstOrNull()
            throw AssertionError("No row \"$text\" rv=${rv?.width}x${rv?.height} items=${rv?.adapter?.itemCount} children=${rv?.childCount} texts=${rv?.let { texts(it) }}")
        }
        while (!v.isClickable) v = v.parent as View
        v.performClick()
    }

    fun click(v: View, text: String) { val t = find(v, text); check(t.isEnabled) { "\"$text\" is disabled" }; t.performClick() }
}
