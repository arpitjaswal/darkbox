package com.basicphone.launcher

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.provider.Telephony
import android.telecom.TelecomManager

/** Essentials are suggested (Phone, Messages, UPI, rides, Maps); setup lets you pick up to six apps in all. */
object Apps {
    val UPI = listOf(
        "com.google.android.apps.nbu.paisa.user", // Google Pay
        "com.phonepe.app",                         // PhonePe
        "net.one97.paytm",                         // Paytm
        "in.org.npci.upiapp",                      // BHIM
    )
    val RIDES = listOf("com.ubercab", "com.olacabs.customer", "com.rapido.passenger")
    const val MAPS = "com.google.android.apps.maps"

    fun dialer(c: Context): String? = c.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
    fun sms(c: Context): String? = Telephony.Sms.getDefaultSmsPackage(c)

    fun installed(c: Context, pkg: String) = try { c.packageManager.getApplicationInfo(pkg, 0); true } catch (e: Exception) { false }

    /** Installed essentials, in order. The default pick. */
    fun suggested(c: Context): List<String> =
        (listOfNotNull(dialer(c), sms(c)) + UPI + RIDES + MAPS).distinct().filter { installed(c, it) }

    /** What shows up during a session, in order. Only installed apps. */
    fun allowed(c: Context): List<String> =
        (Prefs.apps(c) ?: suggested(c).take(Prefs.MAX_APPS)).filter { installed(c, it) && it != c.packageName }

    /** Every launchable app, essentials first, then A to Z. */
    fun candidates(c: Context): List<Screens.AppItem> {
        val pm = c.packageManager
        val all = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }.distinct().filter { it != c.packageName }
        val sug = suggested(c).filter { it in all || it == dialer(c) || it == sms(c) }
        val rest = (all - sug.toSet()).map { it to label(c, it) }.sortedBy { it.second.lowercase() }.map { it.first }
        return (sug + rest).map { item(c, it) }
    }

    fun item(c: Context, pkg: String) = Screens.AppItem(pkg, label(c, pkg), role(c, pkg), icon(c, pkg))

    fun label(c: Context, pkg: String): String = when (pkg) {
        dialer(c) -> "Phone"
        sms(c) -> "Messages"
        "com.ubercab" -> "Uber"
        "com.google.android.apps.nbu.paisa.user" -> "Google Pay"
        MAPS -> "Maps"
        else -> try {
            val pm = c.packageManager; pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) { pkg }
    }

    fun icon(c: Context, pkg: String): Drawable? = try { c.packageManager.getApplicationIcon(pkg) } catch (e: Exception) { null }

    fun role(c: Context, pkg: String) = when {
        pkg == dialer(c) -> "Calls"
        pkg == sms(c) -> "Texts"
        pkg in UPI -> "Payments"
        pkg in RIDES -> "Rides"
        pkg == MAPS -> "Directions"
        else -> ""
    }

    fun items(c: Context) = allowed(c).map { item(c, it) }

    fun launch(c: Context, pkg: String): Boolean {
        val intent = if (pkg == dialer(c)) Intent(Intent.ACTION_DIAL).setPackage(pkg)
        else c.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try { c.startActivity(intent); true } catch (e: Exception) { false }
    }
}
