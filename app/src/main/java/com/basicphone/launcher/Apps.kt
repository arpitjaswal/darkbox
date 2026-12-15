package com.basicphone.launcher

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.provider.Telephony
import android.telecom.TelecomManager

/** The fixed list. Not editable on purpose: Phone, Messages, UPI, rides, Maps. Nothing else. */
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

    /** What shows up during a session, in order. Only installed apps. */
    fun allowed(c: Context): List<String> =
        (listOfNotNull(dialer(c), sms(c)) + UPI + RIDES + MAPS).distinct().filter { installed(c, it) }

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

    fun items(c: Context) = allowed(c).map { Screens.AppItem(it, label(c, it), role(c, it), icon(c, it)) }

    fun launch(c: Context, pkg: String): Boolean {
        val intent = if (pkg == dialer(c)) Intent(Intent.ACTION_DIAL).setPackage(pkg)
        else c.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try { c.startActivity(intent); true } catch (e: Exception) { false }
    }
}
