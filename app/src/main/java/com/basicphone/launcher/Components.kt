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
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// ---------------------------------------------------------------- touch

/** Soft press: dim + shrink, and a light haptic on click. */
@SuppressLint("ClickableViewAccessibility")
fun View.pressable(scale: Float = 0.97f, onClick: (() -> Unit)? = null): View {
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> v.animate().alpha(0.6f).scaleX(scale).scaleY(scale).setDuration(90).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).start()
        }
        false
    }
    if (onClick != null) setOnClickListener { it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); onClick() }
    return this
}

// ---------------------------------------------------------------- shapes

fun pill(fill: Int, stroke: Int? = null, radius: Float = 999f, strokeW: Int = 0) = GradientDrawable().apply {
    setColor(fill); cornerRadius = radius; stroke?.let { setStroke(strokeW, it) }
}
fun oval(fill: Int, stroke: Int? = null, strokeW: Int = 0) = GradientDrawable().apply {
    shape = GradientDrawable.OVAL; setColor(fill); stroke?.let { setStroke(strokeW, it) }
}

/** Rounded card. Light: cream card with a barely-there shadow. Dark: warm surface, no shadow. */
fun Context.card(light: Boolean, padH: Int = 20, padV: Int = 18): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = pill(if (light) T.CREAM_CARD else T.SURF1, radius = dp(22).toFloat())
    if (light) { elevation = dp(2).toFloat(); outlineAmbientShadowColor = 0x33504020; outlineSpotShadowColor = 0x33504020 }
    setPadding(dp(padH), dp(padV), dp(padH), dp(padV))
}

fun Context.overline(text: String, color: Int): TextView =
    label(text.uppercase(), 11f, T.bold(this), color, 0.08f)

/** Small status pill: breathing dot + text. */
fun Context.statusPill(text: String, fg: Int, bg: Int, pulse: Boolean = true): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
    setPadding(dp(9), dp(6), dp(12), dp(6)); background = pill(bg)
    addView(PulseDot(context, fg, pulse), LinearLayout.LayoutParams(dp(14), dp(14)).apply { rightMargin = dp(6) })
    addView(label(text, 12f, T.semibold(context), fg))
}

fun Context.hairline(color: Int, insetLeft: Int = 0): View = View(this).apply {
    setBackgroundColor(color)
    layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 1).apply { leftMargin = dp(insetLeft) }
}

// ---------------------------------------------------------------- buttons

fun Context.pillButton(text: String, bg: Int, fg: Int, onClick: () -> Unit): TextView =
    label(text, 16f, T.bold(this), fg).apply {
        gravity = Gravity.CENTER; background = pill(bg)
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(56))
        pressable(onClick = onClick)
    }

fun Context.textButton(text: String, color: Int, onClick: () -> Unit): TextView =
    label(text, 15f, T.semibold(this), color).apply {
        gravity = Gravity.CENTER; setPadding(dp(16), dp(16), dp(16), dp(16))
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        pressable(onClick = onClick)
    }

// ---------------------------------------------------------------- app avatars

/** Warm monochrome: icons lose their colour pull but keep the room's warmth. */
val warmMono = ColorMatrixColorFilter(ColorMatrix().apply {
    setSaturation(0f)
    postConcat(ColorMatrix(floatArrayOf(
        0.92f, 0f, 0f, 0f, 14f,
        0f, 0.88f, 0f, 0f, 10f,
        0f, 0f, 0.80f, 0f, 4f,
        0f, 0f, 0f, 1f, 0f)))
})

/** App icon cropped to a circle (the system's adaptive icon, masked round), warm mono, optional ring. */
fun Context.appAvatar(d: Drawable?, sizeDp: Int, ringColor: Int? = null): FrameLayout = FrameLayout(this).apply {
    val img = ImageView(context).apply {
        setImageDrawable(d?.constantState?.newDrawable(resources)?.mutate() ?: d)
        scaleType = ImageView.ScaleType.CENTER_CROP; colorFilter = warmMono
        background = oval(T.SURF2); outlineProvider = ViewOutlineProvider.BACKGROUND; clipToOutline = true
    }
    val inset = if (ringColor != null) dp(2) else 0
    if (ringColor != null) background = oval(ringColor)
    addView(img, FrameLayout.LayoutParams(dp(sizeDp) - inset * 2, dp(sizeDp) - inset * 2, Gravity.CENTER))
    layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
}

/** Overlapping circle stack, e.g. a preview of what still works. */
fun Context.avatarStack(icons: List<Drawable?>, sizeDp: Int, ring: Int): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    icons.forEachIndexed { i, d ->
        addView(appAvatar(d, sizeDp, ring), LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { if (i > 0) leftMargin = -dp(sizeDp * 0.28f) })
    }
}

// ---------------------------------------------------------------- pulse

/** The one signature motion: a dot whose soft halo breathes (≈0.9 s), meaning "live". */
class PulseDot(c: Context, private val color: Int, private val animate: Boolean = true) : View(c) {
    private var s = 0.5f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 900; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE
        addUpdateListener { s = it.animatedValue as Float; invalidate() }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (animate) anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }
    override fun onDraw(cv: Canvas) {
        val r = minOf(width, height) / 2f
        p.color = color; p.alpha = (50 + 40 * (1 - s)).toInt()
        cv.drawCircle(width / 2f, height / 2f, r * (0.72f + 0.28f * s), p)
        p.alpha = 255; cv.drawCircle(width / 2f, height / 2f, r * 0.40f, p)
    }
}

// ---------------------------------------------------------------- segmented

/** One cream track; the selected option is an ink pill. */
class Segmented<V>(c: Context, options: List<Pair<V, String>>, selected: V, private val onChange: (V) -> Unit) : LinearLayout(c) {
    private val views = mutableListOf<Pair<V, TextView>>()
    var value = selected; private set
    init {
        orientation = HORIZONTAL; setPadding(c.dp(4), c.dp(4), c.dp(4), c.dp(4)); background = pill(T.CREAM_PRESSED)
        options.forEach { (v, text) ->
            val tv = c.label(text, 14f, T.semibold(c)).apply {
                gravity = Gravity.CENTER; setPadding(c.dp(4), c.dp(11), c.dp(4), c.dp(11)); maxLines = 1
                setOnClickListener {
                    if (value != v) { performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); value = v; refresh(); onChange(v) }
                }
            }
            views += v to tv
            addView(tv, LayoutParams(0, WRAP_CONTENT, 1f))
        }
        refresh()
    }
    private fun refresh() = views.forEach { (v, tv) ->
        val on = v == value
        tv.background = if (on) pill(T.INK) else null; tv.setTextColor(if (on) T.CREAM else T.INK2)
    }
}

// ---------------------------------------------------------------- layout helpers

fun Context.screen(bg: Int): Pair<FrameLayout, LinearLayout> {
    val root = FrameLayout(this).apply { setBackgroundColor(bg) }
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(16), dp(20), dp(16)) }
    root.addView(col, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    root.fitSystemBars()
    return root to col
}

fun LinearLayout.grow() = addView(View(context), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
fun LinearLayout.gap(dp: Int) = addView(View(context), LinearLayout.LayoutParams(MATCH_PARENT, context.dp(dp)))

fun Context.scroller(content: View, fadeDp: Int = 32): ScrollView = ScrollView(this).apply {
    isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
    isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(dp(fadeDp))
    addView(content, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
}

/** Scroll area that bottom-aligns short content. */
fun Context.bottomScroll(content: LinearLayout): ScrollView = scroller(content, 40).apply {
    isFillViewport = true; content.gravity = Gravity.BOTTOM
}

// ---------------------------------------------------------------- slide to lock

/** Ink track, green knob. Drag all the way to lock. Deliberate, never accidental. */
@SuppressLint("ClickableViewAccessibility")
class SlideToConfirm(c: Context, text: String, private val onConfirm: () -> Unit) : FrameLayout(c) {
    private val knobSize = c.dp(56)
    private val pad = c.dp(4)
    private val hint = c.label(text, 16f, T.semibold(c), T.CTEXT2).apply {
        gravity = Gravity.CENTER; maxLines = 1; setPadding(c.dp(56 + 8), 0, c.dp(16), 0)
        ellipsize = android.text.TextUtils.TruncateAt.END
    }
    private val knob = c.label("→", 22f, T.bold(c), T.ACCENT_INK).apply { gravity = Gravity.CENTER; background = oval(T.ACCENT) }
    private var done = false

    init {
        background = pill(T.INK)
        addView(hint, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        addView(knob, LayoutParams(knobSize, knobSize, Gravity.CENTER_VERTICAL).apply { leftMargin = pad })
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, knobSize + pad * 2)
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
                        knob.animate().translationX(max).setDuration(120).start()
                        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        onConfirm()
                    } else {
                        knob.animate().translationX(0f).setDuration(260).start()
                        hint.animate().alpha(1f).setDuration(260).start()
                    }
                }
            }
            true
        }
    }
}
