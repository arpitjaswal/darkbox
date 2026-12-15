package com.basicphone.launcher

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.ViewOutlineProvider
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Spring-like ease (stiffness ~120, damping ~20) for all transitions. */
val SPRING = PathInterpolator(0.22f, 1f, 0.36f, 1f)

// ---------------------------------------------------------------- touch

/** Press = tactile 1dp drop + slight scale; release springs back. Light haptic on click. */
@SuppressLint("ClickableViewAccessibility")
fun View.pressable(scale: Float = 0.97f, onClick: (() -> Unit)? = null): View {
    val drop = context.dp(1).toFloat()
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> v.animate().scaleX(scale).scaleY(scale).translationY(drop).alpha(0.85f).setDuration(120).setInterpolator(SPRING).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).translationY(0f).alpha(1f).setDuration(420).setInterpolator(SPRING).start()
        }
        false
    }
    if (onClick != null) setOnClickListener { it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); onClick() }
    return this
}

/** Global motion switches (static renders turn entry animations off). */
object Motion { var entry = true }

/** Entry: fade + rise 16dp over 480ms, 100ms between items. */
fun staggerIn(views: List<View>, startDelay: Long = 60) {
    if (!Motion.entry) return
    views.forEachIndexed { i, v ->
        v.alpha = 0f; v.translationY = v.context.dp(16).toFloat()
        v.animate().alpha(1f).translationY(0f).setStartDelay(startDelay + i * 100L).setDuration(480).setInterpolator(SPRING).start()
    }
}

// ---------------------------------------------------------------- surfaces

fun rounded(fill: Int, radius: Float, stroke: Int? = null, strokeW: Int = 0) = GradientDrawable().apply {
    setColor(fill); cornerRadius = radius; stroke?.let { setStroke(strokeW, it) }
}
fun oval(fill: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(fill) }

/** Glass card container: 22dp corners, backdrop blur + saturate, inset highlights, soft drop shadow. */
fun Context.glass(dark: Boolean, padH: Int = 20, padV: Int = 18, radius: Float = 22f, strength: Float = 1f, iridescent: Boolean = false): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GlassDrawable(context, dark, radius, strength, iridescent)
        glassShadow()
        setPadding(dp(padH), dp(padV), dp(padH), dp(padV))
    }

fun Context.caps(text: String, color: Int): TextView = label(text.uppercase(), 12f, T.medium(), color, 0.08f)

fun Context.hairline(color: Int, insetLeft: Int = 0): View = View(this).apply {
    setBackgroundColor(color)
    layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 1).apply { leftMargin = dp(insetLeft) }
}

/** Glass chip with a breathing dot. */
fun Context.liveChip(text: String, dark: Boolean, dot: Int = T.ACCENT): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
    setPadding(dp(10), dp(7), dp(12), dp(7)); background = GlassDrawable(context, dark, 999f); glassShadow(4f)
    addView(PulseDot(context, dot), LinearLayout.LayoutParams(dp(14), dp(14)).apply { rightMargin = dp(7) })
    addView(label(text, 13f, T.semibold(), if (dark) T.ON_DARK else T.PRIMARY))
}

// ---------------------------------------------------------------- buttons

/** Accent fill, 12dp corners, weight 600, white. Darkens 8% while pressed. */
fun Context.primaryButton(text: String, onClick: () -> Unit): TextView =
    label(text, 16f, T.semibold(), T.NEUTRAL).apply {
        gravity = Gravity.CENTER
        background = android.graphics.drawable.StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), rounded(T.ACCENT_DARK, dp(12).toFloat()))
            addState(intArrayOf(), rounded(T.ACCENT, dp(12).toFloat()))
        }
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(54))
        pressable(0.985f, onClick)
    }

/** Ghost: 1.5dp muted outline, primary text. */
fun Context.ghostButton(text: String, dark: Boolean, onClick: () -> Unit): TextView =
    label(text, 15f, T.semibold(), if (dark) T.ON_DARK else T.PRIMARY).apply {
        gravity = Gravity.CENTER
        background = rounded(0, dp(12).toFloat(), if (dark) 0x40FFFFFF else 0x331A1A1A, dp(1.5))
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(52))
        pressable(0.985f, onClick)
    }

fun Context.linkButton(text: String, color: Int, onClick: () -> Unit): TextView =
    label(text, 13f, T.medium(), color).apply {
        gravity = Gravity.CENTER; setPadding(dp(12), dp(14), dp(12), dp(6))
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        pressable(onClick = onClick)
    }

// ---------------------------------------------------------------- app tiles

/** Real app icon on a glass tile. Slightly desaturated so nothing shouts. */
private val calm = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.55f) })

fun Context.appTile(d: Drawable?, sizeDp: Int, dark: Boolean): FrameLayout = FrameLayout(this).apply {
    background = GlassDrawable(context, dark, sizeDp * 0.3f); glassShadow(6f)
    val img = ImageView(context).apply {
        setImageDrawable(d?.constantState?.newDrawable(resources)?.mutate() ?: d)
        scaleType = ImageView.ScaleType.FIT_CENTER; colorFilter = calm
    }
    val inner = (sizeDp * 0.66f).toInt()
    addView(img, FrameLayout.LayoutParams(dp(inner), dp(inner), Gravity.CENTER))
    layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
}

// ---------------------------------------------------------------- pulse

/** The breathing "live" dot. */
class PulseDot(c: Context, private val color: Int, private val animate: Boolean = true) : View(c) {
    private var s = 0.5f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1100; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE; interpolator = SPRING
        addUpdateListener { s = it.animatedValue as Float; invalidate() }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (animate) anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }
    override fun onDraw(cv: Canvas) {
        val r = minOf(width, height) / 2f
        p.color = color; p.alpha = (45 + 50 * (1 - s)).toInt()
        cv.drawCircle(width / 2f, height / 2f, r * (0.7f + 0.3f * s), p)
        p.alpha = 255; cv.drawCircle(width / 2f, height / 2f, r * 0.38f, p)
    }
}

// ---------------------------------------------------------------- segmented

/** Glass track; the selected option is a raised white glass pill that glides between options. */
class Segmented<V>(c: Context, private val options: List<Pair<V, String>>, selected: V, private val onChange: (V) -> Unit) : LinearLayout(c) {
    var value = selected; private set
    private val thumb = GlassDrawable(c, false, 12f, tint = 0xD9FFFFFF.toInt())
    private var pos = options.indexOfFirst { it.first == selected }.toFloat()   // animated index
    private val labels = mutableListOf<TextView>()
    init {
        orientation = HORIZONTAL; setWillNotDraw(false)
        background = GlassDrawable(c, false, 16f); glassShadow(4f)
        setPadding(c.dp(4), c.dp(4), c.dp(4), c.dp(4))
        options.forEach { (v, text) ->
            val tv = c.label(text, 14f, T.semibold()).apply {
                gravity = Gravity.CENTER; setPadding(c.dp(4), c.dp(11), c.dp(4), c.dp(11)); maxLines = 1
                setOnClickListener { if (value != v) { performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); select(v) } }
            }
            labels += tv; addView(tv, LayoutParams(0, WRAP_CONTENT, 1f))
        }
        tint()
    }
    private fun select(v: V) {
        value = v; tint(); onChange(v)
        val to = options.indexOfFirst { it.first == v }.toFloat()
        ValueAnimator.ofFloat(pos, to).apply {
            duration = 480; interpolator = SPRING
            addUpdateListener { pos = it.animatedValue as Float; invalidate() }
        }.start()
    }
    private fun tint() {
        val i = options.indexOfFirst { it.first == value }
        labels.forEachIndexed { j, tv -> tv.setTextColor(if (j == i) T.PRIMARY else T.SECONDARY) }
    }
    override fun dispatchDraw(cv: Canvas) {
        val w = (width - paddingLeft - paddingRight).toFloat() / options.size
        val l = (paddingLeft + pos * w).toInt()
        thumb.setBounds(l, paddingTop, (l + w).toInt(), height - paddingBottom)
        thumb.draw(cv)
        super.dispatchDraw(cv)
    }
}

// ---------------------------------------------------------------- slide to lock

/** Glass track with a shimmering label; accent knob with a drawn arrow. Drag to the end to lock. */
@SuppressLint("ClickableViewAccessibility")
class SlideToConfirm(c: Context, text: String, private val onConfirm: () -> Unit) : FrameLayout(c) {
    private val knobSize = c.dp(52)
    private val pad = c.dp(5)
    private val hint = ShimmerText(c, text)
    private val knob = FrameLayout(c).apply {
        background = rounded(T.ACCENT, c.dp(14).toFloat())
        addView(Glyph(c, Glyph.Kind.ARROW, T.NEUTRAL), LayoutParams(c.dp(26), c.dp(26), Gravity.CENTER))
        elevation = c.dp(3).toFloat()
    }
    private var done = false

    init {
        background = GlassDrawable(c, false, 18f, iridescent = true); glassShadow(8f)
        addView(hint, LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { leftMargin = knobSize + pad })
        addView(knob, LayoutParams(knobSize, knobSize, Gravity.CENTER_VERTICAL).apply { leftMargin = pad })
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, knobSize + pad * 2)
        clipChildren = false
        var downX = 0f
        knob.setOnTouchListener { _, e ->
            if (done) return@setOnTouchListener true
            val max = (width - knobSize - pad * 2).toFloat()
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX - knob.translationX; knob.animate().cancel() }
                MotionEvent.ACTION_MOVE -> { knob.translationX = (e.rawX - downX).coerceIn(0f, max); hint.alpha = 1f - knob.translationX / max }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (knob.translationX > max * 0.88f) {
                        done = true
                        knob.animate().translationX(max).setDuration(200).setInterpolator(SPRING).start()
                        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        onConfirm()
                    } else {
                        knob.animate().translationX(0f).setDuration(480).setInterpolator(SPRING).start()
                        hint.animate().alpha(1f).setDuration(480).start()
                    }
                }
            }
            true
        }
    }
}

/** Label with an iridescent light band sweeping across it every 2.4 s. */
class ShimmerText(c: Context, private val text: String) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = T.semibold(); textSize = 15 * resources.displayMetrics.scaledDensity; textAlign = Paint.Align.CENTER }
    private var phase = 0f
    private val m = Matrix()
    private val anim = ValueAnimator.ofFloat(-1f, 2f).apply {
        duration = 2400; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { phase = it.animatedValue as Float; invalidate() }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }
    override fun onDraw(cv: Canvas) {
        val w = width.toFloat()
        val band = w * 0.35f
        p.shader = LinearGradient(0f, 0f, band, 0f,
            intArrayOf(T.SECONDARY, 0xFF3D8BFF.toInt(), 0xFFFF5FA2.toInt(), T.SECONDARY), floatArrayOf(0f, 0.4f, 0.6f, 1f), Shader.TileMode.CLAMP)
        m.setTranslate(phase * w - band / 2, 0f); p.shader.setLocalMatrix(m)
        // outside the band the clamp colour is SECONDARY, so the text reads normally
        val y = height / 2f - (p.descent() + p.ascent()) / 2
        cv.drawText(text, w / 2 - context.dp(10), y, p)
    }
}

// ---------------------------------------------------------------- layout helpers

/** A screen = living background + content column that respects system bars. */
fun Context.screen(dark: Boolean): Triple<FrameLayout, LinearLayout, LiquidBackground> {
    val root = FrameLayout(this)
    val bg = LiquidBackground(this, dark)
    root.addView(bg, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    val content = FrameLayout(this)
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(12), dp(20), dp(16)) }
    content.addView(col, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    content.fitSystemBars()
    root.addView(content, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    return Triple(root, col, bg)
}

fun LinearLayout.grow() = addView(View(context), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
fun LinearLayout.gap(dp: Int) = addView(View(context), LinearLayout.LayoutParams(MATCH_PARENT, context.dp(dp)))

fun Context.scroller(content: View, fadeDp: Int = 28): ScrollView = ScrollView(this).apply {
    isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
    isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(dp(fadeDp)); clipToPadding = false; clipChildren = false
    addView(content, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
}

/** Scroll area that bottom-aligns short content. */
fun Context.bottomScroll(content: LinearLayout): ScrollView = scroller(content, 36).apply {
    isFillViewport = true; content.gravity = Gravity.BOTTOM
}

fun ViewGroup.childrenList(): List<View> = (0 until childCount).map { getChildAt(it) }

// ---------------------------------------------------------------- small controls

/** Round glass button holding a drawn glyph. */
fun Context.iconButton(kind: Glyph.Kind, dark: Boolean, sizeDp: Int = 42, onClick: () -> Unit): FrameLayout = FrameLayout(this).apply {
    background = GlassDrawable(context, dark, 999f); glassShadow(4f)
    addView(Glyph(context, kind, if (dark) T.ON_DARK else T.PRIMARY, 2f), FrameLayout.LayoutParams(dp(sizeDp * 0.5f), dp(sizeDp * 0.5f), Gravity.CENTER))
    layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    pressable(0.92f, onClick)
}

/** Selection mark: an empty ring, or a filled accent circle with a check. */
class CheckMark(c: Context, on: Boolean, private val round: Boolean = true) : FrameLayout(c) {
    private val glyph = Glyph(c, Glyph.Kind.CHECK, T.NEUTRAL, 2.4f)
    var on = on; set(v) { field = v; paint() }
    init { addView(glyph, LayoutParams(MATCH_PARENT, MATCH_PARENT)); paint() }
    private fun paint() {
        val r = if (round) 999f else context.dp(7).toFloat()
        background = if (on) rounded(T.ACCENT, r) else rounded(0x14FFFFFF, r, 0x401A1A1A, context.dp(1.5))
        glyph.visibility = if (on) View.VISIBLE else View.INVISIBLE
    }
}

/** Small capsule tag. */
fun Context.tag(text: String, fg: Int, bg: Int): TextView = label(text, 11f, T.semibold(), fg, 0.02f).apply {
    setPadding(dp(8), dp(4), dp(8), dp(4)); background = rounded(bg, 999f)
}

/** Glass pill button with a glyph and a label. */
fun Context.pillButton(kind: Glyph.Kind?, text: String, dark: Boolean, solid: Boolean = false, onClick: () -> Unit): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
    val fg = when { solid && dark -> T.PRIMARY; solid -> T.NEUTRAL; dark -> T.ON_DARK; else -> T.PRIMARY }
    background = when { solid && dark -> rounded(0xF2F5F5F7.toInt(), 999f); solid -> rounded(T.ACCENT, 999f); else -> GlassDrawable(context, dark, 999f) }
    glassShadow(5f)
    setPadding(dp(18), 0, dp(20), 0)
    if (kind != null) addView(Glyph(context, kind, fg, 2f), LinearLayout.LayoutParams(dp(20), dp(20)).apply { rightMargin = dp(8) })
    addView(label(text, 15f, T.semibold(), fg))
    layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, dp(48))
    pressable(0.96f, onClick)
}

fun View.shake() {
    animate().cancel()
    val d = context.dp(8).toFloat()
    ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 420
        addUpdateListener { val t = it.animatedFraction; translationX = (d * (1 - t) * kotlin.math.sin(t * 6 * Math.PI)).toFloat() }
    }.start()
}
