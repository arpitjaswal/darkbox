package com.basicphone.launcher

import android.animation.ObjectAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

// ---------------------------------------------------------------- touch feel

/** Gentle dim + shrink while pressed, plus a light haptic on click. */
@SuppressLint("ClickableViewAccessibility")
fun View.pressable(scale: Float = 0.97f, onClick: (() -> Unit)? = null): View {
    setOnTouchListener { v, e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> v.animate().alpha(0.45f).scaleX(scale).scaleY(scale).setDuration(90).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).start()
        }
        false
    }
    if (onClick != null) setOnClickListener { it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); onClick() }
    return this
}

/** App icon view; grayscale unless colour is on. */
fun Context.appIcon(d: android.graphics.drawable.Drawable?, color: Boolean): android.widget.ImageView =
    android.widget.ImageView(this).apply {
        setImageDrawable(d?.constantState?.newDrawable(resources)?.mutate() ?: d)
        scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        if (!color) colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) })
    }

fun pill(fill: Int, stroke: Int? = null, radius: Float = 999f, strokeW: Int = 0) = GradientDrawable().apply {
    setColor(fill); cornerRadius = radius; stroke?.let { setStroke(strokeW, it) }
}

// ---------------------------------------------------------------- buttons & rows

fun Context.primaryButton(text: String, onClick: () -> Unit): TextView =
    label(text, 17f, T.semibold(this), T.BG).apply {
        gravity = Gravity.CENTER; background = pill(T.INK)
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(58))
        pressable(onClick = onClick)
    }

fun Context.ghostButton(text: String, color: Int = T.INK2, onClick: () -> Unit): TextView =
    label(text, 16f, T.medium(this), color).apply {
        gravity = Gravity.CENTER; setPadding(dp(16), dp(16), dp(16), dp(16))
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        pressable(onClick = onClick)
    }

fun Context.outlineChip(text: String, color: Int, onClick: () -> Unit): TextView =
    label(text, 15f, T.medium(this), color).apply {
        gravity = Gravity.CENTER; setPadding(dp(18), dp(10), dp(18), dp(10))
        background = pill(0, color, strokeW = dp(1.5))
        pressable(onClick = onClick)
    }

fun Context.sectionLabel(text: String): TextView =
    label(text.uppercase(), 12f, T.medium(this), T.INK2, tracking = 0.12f).apply {
        setPadding(0, dp(28), 0, dp(10))
    }

fun Context.hairline(): View = View(this).apply {
    setBackgroundColor(T.INK3); layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, 1).apply { leftMargin = 0 }
    alpha = 0.6f
}

// ---------------------------------------------------------------- battery

class BatteryView(c: Context) : View(c) {
    var level = 100; set(v) { field = v; invalidate() }
    var charging = false; set(v) { field = v; invalidate() }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    init { layoutParams = LinearLayout.LayoutParams(c.dp(24), c.dp(12)) }
    override fun onDraw(cv: Canvas) {
        val s = context.dp(1.2).toFloat(); val nub = context.dp(2).toFloat()
        val body = RectF(s / 2, s / 2, width - nub - s, height - s / 2)
        p.style = Paint.Style.STROKE; p.strokeWidth = s; p.color = T.INK2
        cv.drawRoundRect(body, height * .3f, height * .3f, p)
        p.style = Paint.Style.FILL
        cv.drawRoundRect(RectF(width - nub - s / 2, height * .32f, width.toFloat(), height * .68f), nub, nub, p)
        val inset = s * 1.8f
        val w = (body.width() - inset * 2) * (level.coerceIn(0, 100) / 100f)
        p.color = when { charging -> T.GREEN; level <= 20 -> T.AMBER; else -> T.INK }
        cv.drawRoundRect(RectF(body.left + inset, body.top + inset, body.left + inset + w, body.bottom - inset), s, s, p)
    }
}

/** Full-screen frame with standard margins that respects system bars. */
fun Context.screen(): Pair<FrameLayout, LinearLayout> {
    val root = FrameLayout(this).apply { setBackgroundColor(T.BG) }
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(28), dp(36), dp(28), dp(24))
    }
    root.addView(col, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    root.fitSystemBars()
    return root to col
}

fun LinearLayout.grow() = addView(View(context), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
fun LinearLayout.gap(dp: Int) = addView(View(context), LinearLayout.LayoutParams(MATCH_PARENT, context.dp(dp)))

// ---------------------------------------------------------------- slide to lock

/** A knob you drag all the way right to confirm. Deliberate, not tappable by accident. */
@SuppressLint("ClickableViewAccessibility")
class SlideToConfirm(c: Context, text: String, private val onConfirm: () -> Unit) : FrameLayout(c) {
    private val knobSize = c.dp(56)
    private val pad = c.dp(5)
    private val hint = c.label(text, 16f, T.medium(c), T.INK2).apply {
        gravity = Gravity.CENTER; maxLines = 1; setPadding(c.dp(56 + 10), 0, c.dp(16), 0)
        ellipsize = android.text.TextUtils.TruncateAt.END
    }
    private val knob = c.label("→", 22f, T.semibold(c), T.BG).apply {
        gravity = Gravity.CENTER; background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(T.INK) }
    }
    private var done = false

    init {
        background = pill(T.SURFACE)
        addView(hint, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        addView(knob, LayoutParams(knobSize, knobSize, Gravity.CENTER_VERTICAL).apply { leftMargin = pad })
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, knobSize + pad * 2)
        var downX = 0f
        knob.setOnTouchListener { _, e ->
            if (done) return@setOnTouchListener true
            val max = (width - knobSize - pad * 2).toFloat()
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX - knob.translationX; knob.animate().cancel() }
                MotionEvent.ACTION_MOVE -> {
                    knob.translationX = (e.rawX - downX).coerceIn(0f, max)
                    hint.alpha = 1f - knob.translationX / max
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (knob.translationX > max * 0.88f) {
                        done = true
                        knob.animate().translationX(max).setDuration(120).start()
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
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

// ---------------------------------------------------------------- segmented control

/** Single-choice pills, e.g. the session layout. */
class Segmented<V>(c: Context, options: List<Pair<V, String>>, selected: V, private val onChange: (V) -> Unit) : LinearLayout(c) {
    private val views = mutableListOf<Pair<V, TextView>>()
    var value = selected; private set
    init {
        orientation = HORIZONTAL
        options.forEachIndexed { i, (v, text) ->
            val tv = c.label(text, 14f, T.medium(c)).apply {
                gravity = Gravity.CENTER; setPadding(c.dp(6), c.dp(12), c.dp(6), c.dp(12)); maxLines = 1
                pressable { if (value != v) { value = v; refresh(); onChange(v) } }
            }
            views += v to tv
            addView(tv, LayoutParams(0, WRAP_CONTENT, 1f).apply { if (i > 0) leftMargin = c.dp(8) })
        }
        refresh()
    }
    private fun refresh() = views.forEach { (v, tv) ->
        val on = v == value
        tv.background = pill(if (on) T.INK else T.SURFACE); tv.setTextColor(if (on) T.BG else T.INK)
    }
}

/** Vertical scroll area that bottom-aligns short content and fades its top edge when it scrolls. */
fun Context.bottomScroll(content: LinearLayout): android.widget.ScrollView = android.widget.ScrollView(this).apply {
    isFillViewport = true; isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
    isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(dp(40))
    content.gravity = Gravity.BOTTOM
    addView(content, android.widget.FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
}
