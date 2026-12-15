package com.basicphone.launcher

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.TextView

/**
 * Two warm worlds:
 *  • Hallway (cream, light) for outside a session: start and done.
 *  • Room (warm near-black, never slate) for inside the box.
 * One accent, green, which only ever means "live / locked in".
 */
object T {
    // Hallway
    const val CREAM = 0xFFF2EFE4.toInt()
    const val CREAM_CARD = 0xFFFBF9F1.toInt()
    const val CREAM_PRESSED = 0xFFEAE6D8.toInt()
    const val DIVIDER_L = 0xFFDDD8C8.toInt()
    const val INK = 0xFF1A1A1A.toInt()
    const val INK2 = 0xFF6B6453.toInt()
    const val INK3 = 0xFF9A9483.toInt()

    // Room
    const val ROOM = 0xFF1A1A1A.toInt()
    const val SURF1 = 0xFF242220.toInt()
    const val SURF2 = 0xFF2E2B27.toInt()
    const val DIVIDER_D = 0xFF3A372F.toInt()
    const val CTEXT = 0xFFF2EFE4.toInt()
    const val CTEXT2 = 0xFFB8B2A0.toInt()
    const val CTEXT3 = 0xFF837D6D.toInt()

    // The single accent
    const val ACCENT = 0xFF3FAE6E.toInt()
    const val ACCENT_SOFT = 0x2E3FAE6E
    const val ACCENT_INK = 0xFF07210F.toInt()

    const val AMBER = 0xFFD98E2B.toInt()
    const val AMBER_SOFT = 0x2ED98E2B
    const val LEAVE = 0xFFE5575C.toInt()

    /** Test hook: swap typefaces by role. */
    val overrides = HashMap<String, Typeface>()
    private val cache = HashMap<Int, Typeface>()
    private fun font(c: Context, id: Int): Typeface = cache.getOrPut(id) {
        try { c.resources.getFont(id) } catch (e: Exception) { Typeface.DEFAULT }
    }
    /** DM Serif Display for titles, numbers and quotes. */
    fun serif(c: Context) = overrides["serif"] ?: font(c, R.font.serif)
    fun italic(c: Context) = overrides["italic"] ?: font(c, R.font.serif_italic)
    fun display(c: Context) = serif(c)
    /** Inter for every piece of UI text. */
    fun regular(c: Context) = overrides["regular"] ?: font(c, R.font.sans_regular)
    fun medium(c: Context) = overrides["medium"] ?: font(c, R.font.sans_medium)
    fun semibold(c: Context) = overrides["semibold"] ?: font(c, R.font.sans_semibold)
    fun bold(c: Context) = overrides["bold"] ?: font(c, R.font.sans_bold)
}

fun Context.dp(v: Number): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

fun Context.label(
    s: CharSequence, sp: Float, face: Typeface = T.regular(this), color: Int = T.INK, tracking: Float = 0f,
): TextView = TextView(this).apply {
    text = s; textSize = sp; typeface = face; setTextColor(color)
    letterSpacing = tracking; includeFontPadding = false
}

/** Pad a view by the system bars (Android 15 draws edge-to-edge). */
fun View.fitSystemBars() {
    val l = paddingLeft; val t = paddingTop; val r = paddingRight; val b = paddingBottom
    setOnApplyWindowInsetsListener { v, insets ->
        val bars = insets.getInsets(WindowInsets.Type.systemBars())
        v.setPadding(l + bars.left, t + bars.top, r + bars.right, b + bars.bottom)
        insets
    }
}

/** Dark icons on the cream hallway, light icons in the room. */
fun Activity.hallway(light: Boolean) {
    val bg = if (light) T.CREAM else T.ROOM
    window.setBackgroundDrawable(ColorDrawable(bg))
    @Suppress("DEPRECATION") run { window.statusBarColor = bg; window.navigationBarColor = bg }
    val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
    window.insetsController?.setSystemBarsAppearance(if (light) mask else 0, mask)
}
