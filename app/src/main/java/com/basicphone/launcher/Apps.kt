package com.basicphone.launcher

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.telecom.TelecomManager
import android.util.LruCache
import android.widget.ImageView
import java.util.concurrent.Executors

/**
 * Essentials are suggested (Phone, Messages, UPI, rides, Maps); setup lets you pick up to six apps in all.
 *
 * Speed: the full app list is built once in the background (`warm`) and cached, icons load off the main thread
 * into an LRU cache, and the default dialer/SMS app are looked up once per batch instead of once per app.
 */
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

    /** Default dialer + SMS app, looked up once. */
    private class Defaults(c: Context) { val dialer = dialer(c); val sms = sms(c) }

    fun installed(c: Context, pkg: String) = try { c.packageManager.getApplicationInfo(pkg, 0); true } catch (e: Exception) { false }

    /** Installed essentials, in order. The default pick. */
    fun suggested(c: Context): List<String> = suggested(c, Defaults(c))
    private fun suggested(c: Context, d: Defaults) =
        (listOfNotNull(d.dialer, d.sms) + UPI + RIDES + MAPS).distinct().filter { installed(c, it) }

    /** What shows up during a session, in order. Only installed apps. */
    fun allowed(c: Context): List<String> =
        (Prefs.apps(c) ?: suggested(c).take(Prefs.MAX_APPS)).filter { installed(c, it) && it != c.packageName }

    // ---------------------------------------------------------------- the picker's list (cached)

    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "darkbox-apps").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 } }
    private val main by lazy { Handler(Looper.getMainLooper()) }
    private val icons = LruCache<String, Drawable>(160)
    @Volatile private var catalog: List<Screens.AppItem>? = null

    /** Build the app list (and the first icons) in the background, so "Edit" opens instantly. */
    fun warm(c: Context) {
        val app = c.applicationContext
        io.execute {
            val list = buildCatalog(app); catalog = list
            list.take(16).forEach { iconNow(app, it.pkg) }
        }
    }

    /** Every launchable app, essentials first, then A to Z. Icons are left out: load them with [loadIcon]. */
    fun candidates(c: Context): List<Screens.AppItem> = catalog ?: buildCatalog(c).also { catalog = it }

    private fun buildCatalog(c: Context): List<Screens.AppItem> {
        val pm = c.packageManager; val d = Defaults(c)
        val labels = LinkedHashMap<String, String>()
        for (ri in pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            val pkg = ri.activityInfo.packageName
            if (pkg != c.packageName && pkg !in labels) labels[pkg] = ri.loadLabel(pm).toString()
        }
        val sug = suggested(c, d).filter { it in labels || it == d.dialer || it == d.sms }
        val rest = (labels.keys - sug.toSet()).sortedBy { labels[it]!!.lowercase() }
        return (sug + rest).map { Screens.AppItem(it, label(c, it, d, labels[it]), role(it, d), null) }
    }

    fun iconNow(c: Context, pkg: String): Drawable? = icons.get(pkg) ?: try {
        c.packageManager.getApplicationIcon(pkg).also { icons.put(pkg, it) }
    } catch (e: Exception) { null }

    /** Set an app icon on a view: from the cache at once, or loaded in the background (recycling-safe). */
    fun loadIcon(c: Context, pkg: String, into: ImageView) {
        into.tag = pkg
        icons.get(pkg)?.let { into.setImageDrawable(it); return }
        into.setImageDrawable(null)
        val app = c.applicationContext
        io.execute { val d = iconNow(app, pkg); main.post { if (into.tag == pkg) into.setImageDrawable(d) } }
    }

    // ---------------------------------------------------------------- one app

    fun item(c: Context, pkg: String): Screens.AppItem { val d = Defaults(c); return Screens.AppItem(pkg, label(c, pkg, d, null), role(pkg, d), iconNow(c, pkg)) }
    fun items(c: Context): List<Screens.AppItem> { val d = Defaults(c); return allowed(c).map { Screens.AppItem(it, label(c, it, d, null), role(it, d), iconNow(c, it)) } }

    fun label(c: Context, pkg: String): String = label(c, pkg, Defaults(c), null)
    private fun label(c: Context, pkg: String, d: Defaults, known: String?): String = when (pkg) {
        d.dialer -> "Phone"
        d.sms -> "Messages"
        "com.ubercab" -> "Uber"
        "com.google.android.apps.nbu.paisa.user" -> "Google Pay"
        MAPS -> "Maps"
        else -> known ?: try {
            val pm = c.packageManager; pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) { pkg }
    }

    private fun role(pkg: String, d: Defaults) = when {
        pkg == d.dialer -> "Calls"
        pkg == d.sms -> "Texts"
        pkg in UPI -> "Payments"
        pkg in RIDES -> "Rides"
        pkg == MAPS -> "Directions"
        else -> ""
    }

    fun launch(c: Context, pkg: String): Boolean {
        val intent = if (pkg == dialer(c)) Intent(Intent.ACTION_DIAL).setPackage(pkg)
        else c.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try { c.startActivity(intent); true } catch (e: Exception) { false }
    }

    /** For tests: forget the cached list. */
    internal fun reset() { catalog = null; icons.evictAll() }
}
