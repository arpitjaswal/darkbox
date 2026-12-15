package com.basicphone.launcher

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.view.WindowInsets
import android.widget.TextView

/** Design tokens. One palette, one typeface, a few sizes. */
object T {
    const val BG = 0xFF000000.toInt()
    const val SURFACE = 0xFF141312.toInt()
    const val SURFACE_PRESSED = 0xFF24221F.toInt()
    const val INK = 0xFFF2EFE9.toInt()      // warm white
    const val INK2 = 0xFF8E8A84.toInt()     // secondary
    const val INK3 = 0xFF45423E.toInt()     // tertiary, hairlines
    const val AMBER = 0xFFFFB547.toInt()
    const val RED = 0xFFFF6B5E.toInt()
    const val GREEN = 0xFF8FD18B.toInt()

    /** Test hook: swap typefaces per role ("light", "regular", "medium", "semibold"). */
    val overrides = HashMap<String, Typeface>()
    private val cache = HashMap<Int, Typeface>()
    fun font(c: Context, id: Int): Typeface = cache.getOrPut(id) {
        try { c.resources.getFont(id) } catch (e: Exception) { Typeface.DEFAULT }
    }
    /** Display serif: clock, app names, titles, numbers. */
    fun light(c: Context) = overrides["light"] ?: font(c, R.font.serif)
    fun display(c: Context) = light(c)
    fun italic(c: Context) = overrides["italic"] ?: font(c, R.font.serif_italic)
    /** Geist for small UI text. */
    fun regular(c: Context) = overrides["regular"] ?: font(c, R.font.geist_regular)
    fun medium(c: Context) = overrides["medium"] ?: font(c, R.font.geist_medium)
    fun semibold(c: Context) = overrides["semibold"] ?: font(c, R.font.geist_semibold)
}

fun Context.dp(v: Number): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

/** Styled text factory used everywhere. */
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
