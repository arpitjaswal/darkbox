package com.basicphone.launcher

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.View
import android.widget.TextView

/**
 * Liquid Glass tokens.
 * primary #1A1A1A · secondary #4A4A4A · accent #0066FF · neutral #FFFFFF. Never pure black.
 * Light world (start and done) and dark world (inside the session).
 */
object T {
    const val PRIMARY = 0xFF1A1A1A.toInt()
    const val SECONDARY = 0xFF4A4A4A.toInt()
    const val MUTED = 0xFF8A8A8E.toInt()
    const val ACCENT = 0xFF0066FF.toInt()
    const val ACCENT_DARK = 0xFF0052CC.toInt()   // 8% darker for pressed
    const val NEUTRAL = 0xFFFFFFFF.toInt()

    const val LIGHT_BASE = 0xFFF3F4F7.toInt()
    const val DARK_BASE = 0xFF111114.toInt()     // off-black

    const val ON_DARK = 0xFFF5F5F7.toInt()
    const val ON_DARK2 = 0xB3F5F5F7.toInt()      // 70%
    const val ON_DARK3 = 0x73F5F5F7              // 45%

    const val WARN = 0xFFE08A00.toInt()

    /** Iridescent ramp, used for edges, ticks and the orb. Saturation capped. */
    val IRIDESCENT = intArrayOf(0xFF3D8BFF.toInt(), 0xFF8A5CFF.toInt(), 0xFFFF5FA2.toInt(), 0xFFFFB86B.toInt(), 0xFF4FE3D0.toInt(), 0xFF3D8BFF.toInt())

    // System UI stack: Roboto, or the OEM system font.
    private val cache = HashMap<Int, Typeface>()
    fun w(weight: Int): Typeface = cache.getOrPut(weight) { Typeface.create(Typeface.SANS_SERIF, weight, false) }
    fun regular(@Suppress("UNUSED_PARAMETER") c: Context? = null) = w(400)
    fun medium(@Suppress("UNUSED_PARAMETER") c: Context? = null) = w(500)
    fun semibold(@Suppress("UNUSED_PARAMETER") c: Context? = null) = w(600)
    fun bold(@Suppress("UNUSED_PARAMETER") c: Context? = null) = w(700)
    fun display(c: Context? = null) = bold(c)
}

fun Context.dp(v: Number): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

fun Context.label(
    s: CharSequence, sp: Float, face: Typeface = T.regular(), color: Int = T.PRIMARY, tracking: Float = 0f,
): TextView = TextView(this).apply {
    text = s; textSize = sp; typeface = face; setTextColor(color)
    letterSpacing = tracking; includeFontPadding = false
}

/** Pad a view by the system bars. AndroidX compat, so it works back to Android 9. */
fun View.fitSystemBars() {
    val l = paddingLeft; val t = paddingTop; val r = paddingRight; val b = paddingBottom
    androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        v.setPadding(l + bars.left, t + bars.top, r + bars.right, b + bars.bottom)
        insets
    }
}

/** Transparent bars over the liquid background; dark icons on light, light icons on dark. */
fun Activity.hallway(light: Boolean) {
    window.setBackgroundDrawable(ColorDrawable(if (light) T.LIGHT_BASE else T.DARK_BASE))
    androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)   // edge-to-edge on every version
    @Suppress("DEPRECATION") run { window.statusBarColor = 0; window.navigationBarColor = 0 }
    androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
        isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light
    }
}
