package com.basicphone.launcher

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ================================================================ living background

/**
 * Slowly morphing iridescent blobs on an off-black (or soft white) base.
 * Each blob is a soft radial gradient whose outline wobbles and whose centre drifts, on a 24 s loop.
 * Only drawing, no layout work, so it's cheap.
 */
class LiquidBackground(c: Context, private val dark: Boolean) : View(c) {
    private class Blob(val color: Int, val cx: Float, val cy: Float, val r: Float, val phase: Float, val speed: Float)

    private val blobs = if (dark) listOf(
        Blob(0xFF0066FF.toInt(), 0.15f, 0.12f, 0.55f, 0.0f, 1.0f),
        Blob(0xFF7B3FF2.toInt(), 0.90f, 0.30f, 0.50f, 2.1f, 0.8f),
        Blob(0xFFE0367A.toInt(), 0.75f, 0.92f, 0.45f, 4.2f, 1.2f),
        Blob(0xFF00B39B.toInt(), 0.05f, 0.80f, 0.40f, 1.3f, 0.9f),
    ) else listOf(
        Blob(0xFF8FB8FF.toInt(), 0.10f, 0.08f, 0.60f, 0.0f, 1.0f),
        Blob(0xFFC9A7FF.toInt(), 0.95f, 0.35f, 0.50f, 2.1f, 0.8f),
        Blob(0xFFFFB3D1.toInt(), 0.70f, 0.95f, 0.50f, 4.2f, 1.2f),
        Blob(0xFF9EF0E1.toInt(), 0.00f, 0.70f, 0.45f, 1.3f, 0.9f),
    )
    private val alpha = if (dark) 0.42f else 0.75f
    private val base = if (dark) T.DARK_BASE else T.LIGHT_BASE
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = 0f

    private val anim = ValueAnimator.ofFloat(0f, (2 * PI).toFloat()).apply {
        duration = 24_000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedValue as Float; invalidate() }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    /** For static renders. */
    fun at(time: Float) { t = time; invalidate() }

    override fun onDraw(cv: Canvas) {
        cv.drawColor(base)
        val w = width.toFloat(); val h = height.toFloat(); val m = maxOf(w, h)
        for (b in blobs) {
            val x = (b.cx + 0.09f * sin(t * b.speed + b.phase)) * w
            val y = (b.cy + 0.06f * cos(t * b.speed * 1.3f + b.phase)) * h
            val r = b.r * m * (1f + 0.07f * sin(t * 0.7f + b.phase))
            val col = b.color
            paint.shader = RadialGradient(x, y, r,
                intArrayOf(Color.argb((255 * alpha).toInt(), Color.red(col), Color.green(col), Color.blue(col)),
                    Color.argb((255 * alpha * 0.4f).toInt(), Color.red(col), Color.green(col), Color.blue(col)),
                    Color.argb(0, Color.red(col), Color.green(col), Color.blue(col))),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            // Morph: each blob stretches and slowly rotates, so the shapes flow into each other with no hard edges.
            cv.save()
            cv.rotate(((t * b.speed * 0.5f + b.phase) * 180 / PI).toFloat() % 360f, x, y)
            val k = 0.18f * sin(t * b.speed * 1.7f + b.phase)
            cv.scale(1f + k, 1f - k, x, y)
            cv.drawCircle(x, y, r, paint)
            cv.restore()
        }
    }
}

// ================================================================ glass surface

/**
 * A glass panel: translucent fill, a top sheen, and a light-catching 1dp gradient edge
 * (bright top-left, fading bottom-right). `iridescent` swaps the edge for the iridescent ramp.
 */
class GlassDrawable(
    private val c: Context, private val dark: Boolean, private val radiusDp: Float = 12f,
    private val strength: Float = 1f, private val iridescent: Boolean = false, private val tint: Int? = null,
) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = c.dp(1).toFloat().coerceAtLeast(1f) }
    private val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f }
    private val rect = RectF()

    override fun onBoundsChange(b: Rect) {
        rect.set(b)
        val baseA = if (dark) 0.08f else 0.55f
        fill.color = tint ?: Color.argb((255 * baseA * strength).coerceAtMost(255f).toInt(), 255, 255, 255)
        sheen.shader = LinearGradient(0f, b.top.toFloat(), 0f, b.top + b.height() * 0.55f,
            Color.argb(if (dark) 34 else 120, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        edge.shader = if (iridescent)
            SweepGradient(b.exactCenterX(), b.exactCenterY(), T.IRIDESCENT.map { (it and 0x00FFFFFF) or (if (dark) 0xB0000000.toInt() else 0xE0000000.toInt()) }.toIntArray(), null)
        else LinearGradient(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(),
            Color.argb(if (dark) 110 else 255, 255, 255, 255), Color.argb(if (dark) 18 else 90, 255, 255, 255), Shader.TileMode.CLAMP)
        outer.color = if (dark) Color.argb(60, 0, 0, 0) else Color.argb(16, 20, 20, 40)
    }

    override fun draw(cv: Canvas) {
        val r = c.dp(radiusDp).toFloat()
        cv.drawRoundRect(rect, r, r, fill)
        cv.save(); val p = Path().apply { addRoundRect(rect, r, r, Path.Direction.CW) }; cv.clipPath(p)
        cv.drawRect(rect, sheen); cv.restore()
        val h = edge.strokeWidth / 2
        cv.drawRoundRect(RectF(rect.left + h, rect.top + h, rect.right - h, rect.bottom - h), r, r, edge)
        cv.drawRoundRect(RectF(rect.left - 0.5f, rect.top - 0.5f, rect.right + 0.5f, rect.bottom + 0.5f), r, r, outer)
    }

    override fun getOutline(outline: Outline) { outline.setRoundRect(bounds, c.dp(radiusDp).toFloat()) }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    @Deprecated("") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

// ================================================================ chromatic text

/** Big text with a subtle chromatic split: a red ghost left, a cyan ghost right, the true colour on top. */
class ChromaticText(c: Context, var text: String, sizeSp: Float, private val color: Int, private val dark: Boolean,
                    weight: Int = 700, private val shiftDp: Float = 1.6f, tracking: Float = -0.03f) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = T.w(weight); textSize = sizeSp * resources.displayMetrics.density; letterSpacing = tracking
        fontFeatureSettings = "tnum"
    }
    private val add = PorterDuffXfermode(PorterDuff.Mode.ADD)
    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val fm = p.fontMetrics
        setMeasuredDimension(resolveSize((p.measureText(text) + context.dp(shiftDp * 2)).toInt(), wSpec),
            resolveSize((fm.descent - fm.ascent).toInt() + context.dp(2), hSpec))
    }
    override fun onDraw(cv: Canvas) {
        val s = context.dp(shiftDp).toFloat(); val fm = p.fontMetrics
        val y = -fm.ascent; val x = s
        if (dark) {
            val layer = cv.saveLayer(null, null)
            p.color = Color.argb(200, 255, 40, 90); cv.drawText(text, x - s, y, p)
            p.xfermode = add
            p.color = Color.argb(200, 0, 190, 255); cv.drawText(text, x + s, y, p)
            p.xfermode = null; cv.restoreToCount(layer)
        } else {
            p.color = Color.argb(70, 255, 0, 110); cv.drawText(text, x - s, y, p)
            p.color = Color.argb(70, 0, 150, 255); cv.drawText(text, x + s, y, p)
        }
        p.color = color; cv.drawText(text, x, y, p)
    }
}

// ================================================================ drawn icons (no emoji)

/** Stroke icons drawn as paths: arrow, check, lock. */
class Glyph(c: Context, private val kind: Kind, private val color: Int, private val strokeDp: Float = 2.2f) : View(c) {
    enum class Kind { ARROW, CHECK, LOCK }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    override fun onDraw(cv: Canvas) {
        p.color = color; p.strokeWidth = context.dp(strokeDp).toFloat()
        val w = width.toFloat(); val h = height.toFloat()
        val path = Path()
        when (kind) {
            Kind.ARROW -> { path.moveTo(w * .22f, h * .5f); path.lineTo(w * .78f, h * .5f); path.moveTo(w * .56f, h * .28f); path.lineTo(w * .78f, h * .5f); path.lineTo(w * .56f, h * .72f) }
            Kind.CHECK -> { path.moveTo(w * .24f, h * .52f); path.lineTo(w * .43f, h * .70f); path.lineTo(w * .78f, h * .32f) }
            Kind.LOCK -> {
                cv.drawRoundRect(RectF(w * .22f, h * .46f, w * .78f, h * .86f), w * .08f, w * .08f, p)
                path.moveTo(w * .34f, h * .46f); path.lineTo(w * .34f, h * .34f)
                path.arcTo(RectF(w * .34f, h * .14f, w * .66f, h * .46f), 180f, 180f); path.lineTo(w * .66f, h * .46f)
            }
        }
        cv.drawPath(path, p)
    }
}
