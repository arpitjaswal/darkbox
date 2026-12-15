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

// ================================================================ backdrop (what glass sees through)

/**
 * The live background publishes a small, blurred copy of itself every frame. Glass panels draw the patch of it
 * that sits behind them, with saturation boosted, which is real backdrop blur + saturate, like CSS backdrop-filter.
 */
object Backdrop {
    var view: View? = null
    var bitmap: Bitmap? = null
    var scale = 1f / 10f          // the bitmap is 1/10 of screen size
    private val panels = java.util.WeakHashMap<Drawable, Boolean>()
    fun register(d: Drawable) { panels[d] = true }
    fun frame() { panels.keys.toList().forEach { it.invalidateSelf() } }
}

/** Fast 3-pass box blur on a small bitmap (≈ gaussian). */
private fun boxBlur(bmp: Bitmap, radius: Int) {
    if (radius < 1) return
    val w = bmp.width; val h = bmp.height
    val src = IntArray(w * h); val tmp = IntArray(w * h)
    bmp.getPixels(src, 0, w, 0, 0, w, h)
    repeat(3) {
        blurPass(src, tmp, w, h, radius, true)
        blurPass(tmp, src, w, h, radius, false)
    }
    bmp.setPixels(src, 0, w, 0, 0, w, h)
}

private fun blurPass(inp: IntArray, out: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
    val lines = if (horizontal) h else w; val len = if (horizontal) w else h
    val div = r * 2 + 1
    for (l in 0 until lines) {
        var ra = 0; var rr = 0; var rg = 0; var rb = 0
        fun at(i: Int): Int { val k = i.coerceIn(0, len - 1); return if (horizontal) inp[l * w + k] else inp[k * w + l] }
        for (i in -r..r) { val c = at(i); ra += c ushr 24; rr += (c shr 16) and 255; rg += (c shr 8) and 255; rb += c and 255 }
        for (i in 0 until len) {
            val o = if (horizontal) l * w + i else i * w + l
            out[o] = ((ra / div) shl 24) or ((rr / div) shl 16) or ((rg / div) shl 8) or (rb / div)
            val add = at(i + r + 1); val sub = at(i - r)
            ra += (add ushr 24) - (sub ushr 24); rr += ((add shr 16) and 255) - ((sub shr 16) and 255)
            rg += ((add shr 8) and 255) - ((sub shr 8) and 255); rb += (add and 255) - (sub and 255)
        }
    }
}

// ================================================================ living background

/**
 * Soft iridescent clouds plus a few crisp glossy orbs, all drifting on a 24 s loop.
 * The orbs give the glass something to blur, so the frosting is visible.
 */
class LiquidBackground(c: Context, private val dark: Boolean) : View(c) {
    private class Blob(val color: Int, val cx: Float, val cy: Float, val r: Float, val phase: Float, val speed: Float)
    private class Orb(val a: Int, val b: Int, val cx: Float, val cy: Float, val r: Float, val phase: Float, val speed: Float)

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
    private val orbs = if (dark) listOf(
        Orb(0xFF5B8CFF.toInt(), 0xFF1B2FA8.toInt(), 0.94f, 0.06f, 0.10f, 0.5f, 0.9f),
        Orb(0xFFFF7AB6.toInt(), 0xFF8E1F63.toInt(), 0.02f, 0.50f, 0.09f, 2.6f, 1.1f),
        Orb(0xFF5EF2D6.toInt(), 0xFF0E6E73.toInt(), 0.92f, 0.80f, 0.07f, 4.0f, 0.8f),
    ) else listOf(
        Orb(0xFF9DB9FF.toInt(), 0xFF5A6CFF.toInt(), 0.92f, 0.10f, 0.11f, 0.5f, 0.9f),
        Orb(0xFFFFC2A8.toInt(), 0xFFFF7A9C.toInt(), 0.04f, 0.46f, 0.09f, 2.6f, 1.1f),
        Orb(0xFFB9F5E6.toInt(), 0xFF3CC6B5.toInt(), 0.94f, 0.80f, 0.08f, 4.0f, 0.8f),
    )
    private val alpha = if (dark) 0.42f else 0.75f
    private val base = if (dark) T.DARK_BASE else T.LIGHT_BASE
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = 0f
    private var small: Bitmap? = null
    private var frameN = 0

    private val anim = ValueAnimator.ofFloat(0f, (2 * PI).toFloat()).apply {
        duration = 24_000; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedValue as Float; invalidate() }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); Backdrop.view = this; anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); if (Backdrop.view === this) { Backdrop.view = null; Backdrop.bitmap = null }; super.onDetachedFromWindow() }

    /** For static renders. */
    fun at(time: Float) { t = time; invalidate() }

    override fun onDraw(cv: Canvas) {
        drawScene(cv, width.toFloat(), height.toFloat())
        // Refresh the blurred backdrop at ~30 fps (every other frame); it's tiny, so this is cheap.
        if (frameN++ % 2 == 0 || small == null) publishBackdrop()
    }

    private fun publishBackdrop() {
        if (width == 0 || height == 0) return
        val s = Backdrop.scale
        val bw = maxOf(1, (width * s).toInt()); val bh = maxOf(1, (height * s).toInt())
        val bmp = small?.takeIf { it.width == bw && it.height == bh } ?: Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { small = it }
        val c = Canvas(bmp); c.scale(s, s)
        drawScene(c, width.toFloat(), height.toFloat())
        // 14px CSS blur ≈ 14dp; in bitmap pixels that's 14dp × density × scale
        boxBlur(bmp, maxOf(1, (14 * resources.displayMetrics.density * s / 1.7f).toInt()))
        if (Backdrop.view === this || Backdrop.view == null) { Backdrop.view = this; Backdrop.bitmap = bmp; Backdrop.frame() }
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
        // glossy orbs: lit from the top-left
        for (o in orbs) {
            val x = (o.cx + 0.05f * sin(t * o.speed + o.phase)) * w
            val y = (o.cy + 0.04f * cos(t * o.speed * 1.2f + o.phase)) * h
            val r = o.r * minOf(w, h) * 1.6f * (1f + 0.04f * sin(t * 1.3f + o.phase))
            paint.shader = RadialGradient(x - r * 0.35f, y - r * 0.4f, r * 1.4f, intArrayOf(o.a, o.b), null, Shader.TileMode.CLAMP)
            cv.drawCircle(x, y, r, paint)
            paint.shader = RadialGradient(x - r * 0.38f, y - r * 0.45f, r * 0.45f,
                intArrayOf(Color.argb(150, 255, 255, 255), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            cv.drawCircle(x, y, r, paint)
        }
        paint.shader = null
    }
}

// ================================================================ glass surface

/**
 * CSS .glass, natively:
 *   background: tint;  backdrop-filter: blur(14px) saturate(160%);  border-radius: 22px;
 *   box-shadow: inset 0 1px 0 specular, inset 0 0 0 1px edge, 0 8px 24px rgb(0 0 0 / .18)
 * The drop shadow comes from the host view's elevation (see Context.glass()); the rest is drawn here.
 */
class GlassDrawable(
    private val c: Context, private val dark: Boolean, private val radiusDp: Float = 22f,
    @Suppress("UNUSED_PARAMETER") strength: Float = 1f, private val iridescent: Boolean = false, private val tint: Int? = null,
) : Drawable() {
    private val backdrop = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.6f) })
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val spec = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rect = RectF(); private val clip = Path()
    private val hostLoc = IntArray(2); private val bgLoc = IntArray(2)

    private val tintColor get() = tint ?: if (dark) Color.argb((0.32f * 255).toInt(), 20, 20, 24) else Color.argb((0.14f * 255).toInt(), 255, 255, 255)
    private val edgeColor get() = if (dark) Color.argb((0.18f * 255).toInt(), 255, 255, 255) else Color.argb((0.35f * 255).toInt(), 255, 255, 255)
    private val specColor get() = if (dark) Color.argb((0.30f * 255).toInt(), 255, 255, 255) else Color.argb((0.55f * 255).toInt(), 255, 255, 255)

    override fun onBoundsChange(b: Rect) {
        rect.set(b)
        val r = c.dp(radiusDp).toFloat().coerceAtMost(minOf(b.width(), b.height()) / 2f)
        clip.reset(); clip.addRoundRect(rect, r, r, Path.Direction.CW)
        fill.color = tintColor
        edge.strokeWidth = maxOf(1f, c.resources.displayMetrics.density * 0.75f)
        edge.shader = if (iridescent) SweepGradient(b.exactCenterX(), b.exactCenterY(),
            T.IRIDESCENT.map { (it and 0x00FFFFFF) or 0x99000000.toInt() }.toIntArray(), null) else null
        edge.color = edgeColor
        // inset 0 1px 0: a 1px highlight hugging the top edge, fading out down the corners
        spec.strokeWidth = maxOf(1f, c.resources.displayMetrics.density)
        spec.shader = LinearGradient(0f, b.top.toFloat(), 0f, b.top + r * 1.1f, specColor, Color.TRANSPARENT, Shader.TileMode.CLAMP)
    }

    override fun draw(cv: Canvas) {
        val r = c.dp(radiusDp).toFloat().coerceAtMost(minOf(rect.width(), rect.height()) / 2f)
        Backdrop.register(this)
        cv.save(); cv.clipPath(clip)
        // 1. backdrop: blurred + saturated patch of the live background behind this panel
        val host = callback as? View
        val bg = Backdrop.view; val bmp = Backdrop.bitmap
        if (host != null && bg != null && bmp != null) {
            host.getLocationInWindow(hostLoc); bg.getLocationInWindow(bgLoc)
            val ox = (bgLoc[0] - hostLoc[0]).toFloat(); val oy = (bgLoc[1] - hostLoc[1]).toFloat()
            cv.drawBitmap(bmp, null, RectF(ox, oy, ox + bg.width, oy + bg.height), backdrop)
        }
        // 2. tint
        cv.drawRect(rect, fill)
        // 3. inset specular line (1px down from the top)
        val h = spec.strokeWidth / 2
        cv.drawRoundRect(RectF(rect.left + h, rect.top + h + spec.strokeWidth, rect.right - h, rect.bottom - h), r, r, spec)
        cv.restore()
        // 4. inset 1px edge
        val e = edge.strokeWidth / 2
        cv.drawRoundRect(RectF(rect.left + e, rect.top + e, rect.right - e, rect.bottom - e), r, r, edge)
    }

    override fun getOutline(outline: Outline) {
        val r = c.dp(radiusDp).toFloat().coerceAtMost(minOf(bounds.width(), bounds.height()) / 2f)
        outline.setRoundRect(bounds, r); outline.alpha = 1f
    }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    @Deprecated("") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** 0 8px 24px rgb(0 0 0 / .18) ≈ elevation with a soft, slightly stronger spot shadow. */
fun View.glassShadow(levelDp: Float = 10f) {
    outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
    elevation = context.dp(levelDp).toFloat()
    outlineSpotShadowColor = Color.argb(46, 0, 0, 0)
    outlineAmbientShadowColor = Color.argb(30, 0, 0, 0)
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

/** Stroke icons drawn as paths. */
class Glyph(c: Context, private val kind: Kind, private val color: Int, private val strokeDp: Float = 2.2f) : View(c) {
    enum class Kind { ARROW, BACK, CHECK, LOCK, KEY, CLOCK, SLIDERS, CHEVRON, CLOSE, DEL }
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
            Kind.BACK -> { path.moveTo(w * .78f, h * .5f); path.lineTo(w * .22f, h * .5f); path.moveTo(w * .44f, h * .28f); path.lineTo(w * .22f, h * .5f); path.lineTo(w * .44f, h * .72f) }
            Kind.KEY -> {
                cv.drawCircle(w * .32f, h * .5f, w * .14f, p)
                path.moveTo(w * .46f, h * .5f); path.lineTo(w * .82f, h * .5f)
                path.moveTo(w * .70f, h * .5f); path.lineTo(w * .70f, h * .64f)
                path.moveTo(w * .80f, h * .5f); path.lineTo(w * .80f, h * .60f)
            }
            Kind.CLOCK -> { cv.drawCircle(w * .5f, h * .5f, w * .32f, p); path.moveTo(w * .5f, h * .32f); path.lineTo(w * .5f, h * .5f); path.lineTo(w * .63f, h * .58f) }
            Kind.SLIDERS -> {
                for ((y, k) in listOf(.30f to .62f, .50f to .36f, .70f to .56f)) {
                    path.moveTo(w * .18f, h * y); path.lineTo(w * .82f, h * y)
                    val f = p.style; p.style = Paint.Style.FILL; cv.drawCircle(w * k, h * y, w * .075f, p); p.style = f
                }
            }
            Kind.CHEVRON -> { path.moveTo(w * .4f, h * .26f); path.lineTo(w * .64f, h * .5f); path.lineTo(w * .4f, h * .74f) }
            Kind.CLOSE -> { path.moveTo(w * .3f, h * .3f); path.lineTo(w * .7f, h * .7f); path.moveTo(w * .7f, h * .3f); path.lineTo(w * .3f, h * .7f) }
            Kind.DEL -> {
                path.moveTo(w * .36f, h * .28f); path.lineTo(w * .84f, h * .28f); path.lineTo(w * .84f, h * .72f); path.lineTo(w * .36f, h * .72f); path.lineTo(w * .14f, h * .5f); path.close()
                path.moveTo(w * .50f, h * .40f); path.lineTo(w * .68f, h * .60f); path.moveTo(w * .68f, h * .40f); path.lineTo(w * .50f, h * .60f)
            }
        }
        cv.drawPath(path, p)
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
