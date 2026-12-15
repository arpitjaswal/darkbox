package com.basicphone.launcher

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.PathInterpolator
import kotlin.math.cos
import kotlin.math.sin

/**
 * The cooldown dial:
 *  • 120 ticks around the edge. Elapsed ticks light up, and the leading tick is longer and glows.
 *  • A soft orb in the middle that breathes: 4 s in, 4 s out.
 *  • Odometer-style digits: each changed digit rolls up into place.
 */
class CooldownDial(c: Context) : View(c) {
    var progress = 0f; private set
    private var text = ""; private var prevText = ""
    private var roll = 1f          // 0 → 1 while digits roll
    var breath = 0f; private set   // 0 = exhaled, 1 = inhaled
    var onBreathPhase: ((inhaling: Boolean) -> Unit)? = null
    private var inhaling = true

    private val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private var sweep: SweepGradient? = null
    private var sweepCx = -1f; private var sweepCy = -1f
    private val add = PorterDuffXfermode(PorterDuff.Mode.ADD)
    private val orb = Paint(Paint.ANTI_ALIAS_FLAG)
    private val digits = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = T.ON_DARK; typeface = T.w(700); letterSpacing = -0.03f; textAlign = Paint.Align.CENTER
        fontFeatureSettings = "tnum, lnum"
    }

    private val rollAnim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 420; interpolator = PathInterpolator(0.2f, 0.9f, 0.25f, 1f)
        addUpdateListener { roll = it.animatedValue as Float; invalidate() }
    }
    private val breathAnim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 4000; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE
        interpolator = PathInterpolator(0.45f, 0f, 0.55f, 1f)
        addUpdateListener {
            val v = it.animatedValue as Float
            val nowInhaling = v > breath
            if (nowInhaling != inhaling) { inhaling = nowInhaling; onBreathPhase?.invoke(inhaling) }
            breath = v; invalidate()
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); breathAnim.start() }
    override fun onDetachedFromWindow() { breathAnim.cancel(); rollAnim.cancel(); super.onDetachedFromWindow() }

    fun set(progress: Float, leftMs: Long) {
        this.progress = progress.coerceIn(0f, 1f)
        val s = (leftMs + 999) / 1000
        val t = "%d:%02d".format(s / 60, s % 60)
        if (text.isEmpty()) { text = t; prevText = t }          // first value: no roll
        else if (t != text) { prevText = text; text = t; rollAnim.cancel(); roll = 0f; rollAnim.start() }
        invalidate()
    }

    /** For static renders. */
    fun setStatic(progress: Float, leftMs: Long, breath: Float) {
        set(progress, leftMs); rollAnim.cancel(); roll = 1f; this.breath = breath; invalidate()
    }

    override fun onDraw(cv: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val r = minOf(width, height) / 2f
        val density = resources.displayMetrics.density

        // ---- breathing orb
        val orbR = r * (0.50f + 0.16f * breath)
        orb.shader = RadialGradient(cx, cy, orbR,
            intArrayOf(Color.argb((40 + 30 * breath).toInt(), 90, 120, 255), Color.argb((18 + 14 * breath).toInt(), 160, 90, 255), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, orbR, orb)

        // ---- ticks
        val n = 120
        val lit = progress * n
        if (sweepCx != cx || sweepCy != cy) {
            sweepCx = cx; sweepCy = cy
            sweep = SweepGradient(cx, cy, T.IRIDESCENT, null).apply { setLocalMatrix(Matrix().apply { setRotate(-90f, cx, cy) }) }
        }
        for (i in 0 until n) {
            val a = Math.toRadians((i * 360.0 / n) - 90)
            val leading = i == lit.toInt() && progress < 1f
            val major = i % 10 == 0
            val outer = r - 2 * density
            val len = when { leading -> 22 * density; major -> 12 * density; else -> 7 * density }
            tick.strokeWidth = if (leading) 3f * density else 1.6f * density
            tick.shader = if (i < lit && !leading) sweep else null
            tick.color = when { leading -> Color.WHITE; i < lit -> Color.WHITE; else -> Color.WHITE }
            tick.alpha = when { leading -> 255; i < lit -> 255; major -> 70; else -> 38 }
            if (leading) tick.setShadowLayer(10 * density, 0f, 0f, Color.argb(230, 140, 160, 255)) else tick.clearShadowLayer()
            cv.drawLine(cx + cos(a).toFloat() * (outer - len), cy + sin(a).toFloat() * (outer - len),
                cx + cos(a).toFloat() * outer, cy + sin(a).toFloat() * outer, tick)
        }

        // ---- rolling digits (tabular). Sized from the dial, not the font scale, so they always fit inside.
        digits.textSize = r * 0.46f
        val fit = r * 1.25f
        val probe = digits.measureText("0") * 4 + digits.measureText(":")
        if (probe > fit) digits.textSize *= fit / probe
        val fm = digits.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2
        val digitW = digits.measureText("0"); val colonW = digits.measureText(":")
        val widths = text.map { if (it == ':') colonW else digitW }
        val shift = (fm.descent - fm.ascent) * 1.05f
        val split = 1.2f * density
        val layer = cv.saveLayer(null, null)
        drawDigits(cv, baseline, fm, widths, cx, shift, density, -split, Color.argb(200, 255, 40, 90), null)
        drawDigits(cv, baseline, fm, widths, cx, shift, density, split, Color.argb(200, 0, 190, 255), add)
        cv.restoreToCount(layer)
        drawDigits(cv, baseline, fm, widths, cx, shift, density, 0f, T.ON_DARK, null)

        // caption under the digits
        caption.textSize = r * 0.075f
        cv.drawText("LEFT", cx, baseline + fm.descent + r * 0.17f, caption)
    }
    private fun drawDigits(cv: Canvas, baseline: Float, fm: Paint.FontMetrics, widths: List<Float>, cx: Float,
                           shift: Float, density: Float, dx: Float, color: Int, mode: Xfermode?) {
        digits.color = color; digits.xfermode = mode
        val baseA = Color.alpha(color)
        val prev = prevText.padStart(text.length)
        var x = cx - widths.sum() / 2 + dx
        cv.save()
        cv.clipRect(0f, baseline + fm.ascent - 4 * density, width.toFloat(), baseline + fm.descent + 4 * density)
        for (i in text.indices) {
            val w = widths[i]; val center = x + w / 2
            val ch = text[i].toString(); val old = prev.getOrNull(i)?.toString() ?: " "
            if (ch != old && roll < 1f) {
                digits.alpha = ((1 - roll) * (1 - roll) * baseA).toInt()
                cv.drawText(old, center, baseline - shift * roll, digits)
                digits.alpha = (roll * baseA).toInt()
                cv.drawText(ch, center, baseline + shift * (1 - roll), digits)
            } else { digits.alpha = baseA; cv.drawText(ch, center, baseline, digits) }
            x += w
        }
        cv.restore()
        digits.xfermode = null
    }

    private val caption = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = T.ON_DARK3; typeface = T.medium(); textAlign = Paint.Align.CENTER; letterSpacing = 0.2f
    }
}
