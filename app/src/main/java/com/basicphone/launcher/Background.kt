package com.basicphone.launcher

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/*
 * The only things Darkbox draws itself: the backdrop and the logo. Every control is a library component.
 */

// ================================================================ living background

/**
 * Soft iridescent clouds drifting, stretching and turning on a 24 s loop.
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
    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (Motion.entry) anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    /** For static renders. */
    fun at(time: Float) { t = time; invalidate() }

    // Speed: the clouds are soft anyway, so render them at 1/8 size into a small bitmap and scale it up
    // with filtering. Drawing four full-screen radial gradients every frame was the most expensive thing on screen.
    private var small: Bitmap? = null
    private val smallCanvas = Canvas()
    private val blit = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dst = Rect()

    override fun onDraw(cv: Canvas) {
        if (width == 0 || height == 0) return
        val bw = maxOf(1, width / 8); val bh = maxOf(1, height / 8)
        val bmp = small?.takeIf { it.width == bw && it.height == bh } ?: Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { small = it; smallCanvas.setBitmap(it) }
        drawScene(smallCanvas, bw.toFloat(), bh.toFloat())
        dst.set(0, 0, width, height)
        cv.drawBitmap(bmp, null, dst, blit)
    }

    /** Only animate while visible: no work behind other screens or with the screen off. */
    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible && Motion.entry) { if (!anim.isStarted) anim.start() else anim.resume() } else anim.pause()
    }

    private fun drawScene(cv: Canvas, w: Float, h: Float) {
        cv.drawColor(base)
        val m = maxOf(w, h)
        paint.style = Paint.Style.FILL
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
            cv.save()
            cv.rotate(((t * b.speed * 0.5f + b.phase) * 180 / PI).toFloat() % 360f, x, y)
            val k = 0.18f * sin(t * b.speed * 1.7f + b.phase)
            cv.scale(1f + k, 1f - k, x, y)
            cv.drawCircle(x, y, r, paint)
            cv.restore()
        }
        paint.shader = null
    }
}

// ================================================================ brand mark

/**
 * The Darkbox mark: an off-black rounded box with an iridescent rim and one small point of light in it.
 * Used as the logo at the top of the home screen and, large, on the welcome screen.
 */
class BoxMark(c: Context, private val glow: Boolean = false) : View(c) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()
    init { if (glow) setLayerType(LAYER_TYPE_SOFTWARE, null) }
    override fun onDraw(cv: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val s = minOf(w, h)
        val inset = if (glow) s * 0.12f else s * 0.04f
        r.set((w - s) / 2 + inset, (h - s) / 2 + inset, (w + s) / 2 - inset, (h + s) / 2 - inset)
        val size = r.width(); val rad = size * 0.30f
        if (glow) { fill.setShadowLayer(size * 0.16f, 0f, size * 0.07f, 0x40101030) }
        fill.shader = LinearGradient(0f, r.top, 0f, r.bottom, 0xFF2A2A30.toInt(), 0xFF141417.toInt(), Shader.TileMode.CLAMP)
        cv.drawRoundRect(r, rad, rad, fill)
        rim.strokeWidth = maxOf(1f, size * 0.035f)
        rim.shader = SweepGradient(r.centerX(), r.centerY(), T.IRIDESCENT, null).also {
            it.setLocalMatrix(Matrix().apply { setRotate(-120f, r.centerX(), r.centerY()) })
        }
        rim.alpha = 200
        val ri = rim.strokeWidth / 2
        cv.drawRoundRect(r.left + ri, r.top + ri, r.right - ri, r.bottom - ri, rad - ri, rad - ri, rim)
        // the point of light, slightly above centre
        val cx = r.centerX(); val cy = r.top + size * 0.44f
        dot.shader = RadialGradient(cx, cy, size * 0.22f, intArrayOf(0x804D8DFF.toInt(), 0x004D8DFF), null, Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, size * 0.22f, dot)
        dot.shader = null; dot.color = 0xFFF5F5F7.toInt()
        cv.drawCircle(cx, cy, size * 0.075f, dot)
    }
}
