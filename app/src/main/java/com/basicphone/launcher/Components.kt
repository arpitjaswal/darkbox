package com.basicphone.launcher

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StyleRes
import com.daimajia.androidanimations.library.Techniques
import com.daimajia.androidanimations.library.YoYo
import com.facebook.shimmer.Shimmer
import com.facebook.shimmer.ShimmerFrameLayout
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.color.MaterialColors
import com.google.android.material.slider.Slider
import com.skydoves.elasticviews.elasticAnimation

/*
 * Thin helpers over library components. Nothing here draws its own widget:
 *  - Material Components: MaterialButton, MaterialCardView, Chip, MaterialButtonToggleGroup, Slider, CheckBox, sheets, dialogs
 *  - Facebook Shimmer: the "Slide to lock" label
 *  - AndroidViewAnimations (YoYo): entry and shake
 *  - Elastic Views: press feedback on cards and app tiles
 *  - Android Ripple Background: the live dot
 */

/** Material theme for each world: light outside the box, dark inside. */
fun Context.themed(dark: Boolean): Context = ContextThemeWrapper(this, if (dark) R.style.Theme_Darkbox_Dark else R.style.Theme_Darkbox)

fun Context.color(attr: Int) = MaterialColors.getColor(this, attr, 0)

/** Text in a Material 3 type style, e.g. textAppearanceHeadlineMedium. */
fun Context.text(s: CharSequence, appearanceAttr: Int, colorAttr: Int = com.google.android.material.R.attr.colorOnSurface): TextView =
    TextView(this).apply {
        val a = obtainStyledAttributes(intArrayOf(appearanceAttr)); val res = a.getResourceId(0, 0); a.recycle()
        if (res != 0) setTextAppearance(res)
        text = s; setTextColor(color(colorAttr)); includeFontPadding = false
    }

object TA {
    val display = com.google.android.material.R.attr.textAppearanceDisplayLarge
    val headline = com.google.android.material.R.attr.textAppearanceHeadlineMedium
    val headlineSmall = com.google.android.material.R.attr.textAppearanceHeadlineSmall
    val title = com.google.android.material.R.attr.textAppearanceTitleLarge
    val titleMedium = com.google.android.material.R.attr.textAppearanceTitleMedium
    val body = com.google.android.material.R.attr.textAppearanceBodyLarge
    val bodyMedium = com.google.android.material.R.attr.textAppearanceBodyMedium
    val label = com.google.android.material.R.attr.textAppearanceLabelLarge
    val labelSmall = com.google.android.material.R.attr.textAppearanceLabelMedium
    val onSurface = com.google.android.material.R.attr.colorOnSurface
    val variant = com.google.android.material.R.attr.colorOnSurfaceVariant
    val primary = com.google.android.material.R.attr.colorPrimary
}

// ---------------------------------------------------------------- cards

/** Translucent Material card over the liquid background. Content goes in [body]. */
fun Context.card(dark: Boolean, padH: Int = 20, padV: Int = 18): MaterialCardView = MaterialCardView(this).apply {
    radius = dp(22).toFloat(); cardElevation = 0f
    setCardBackgroundColor(if (dark) 0x8C1C1C22.toInt() else 0xB8FFFFFF.toInt())
    strokeWidth = dp(1); strokeColor = if (dark) 0x26FFFFFF else 0x8CFFFFFF.toInt()
    addView(LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(padH), dp(padV), dp(padH), dp(padV)) },
        FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
}
val MaterialCardView.body: LinearLayout get() = getChildAt(0) as LinearLayout
/** The icon inside an [appTile]. */
val MaterialCardView.image: ImageView get() = getChildAt(0) as ImageView

// ---------------------------------------------------------------- buttons

fun Context.primaryButton(text: String, @DrawableRes icon: Int = 0, onClick: () -> Unit) = MaterialButton(this).apply {
    this.text = text; if (icon != 0) { setIconResource(icon); iconGravity = MaterialButton.ICON_GRAVITY_TEXT_END }
    layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT); setOnClickListener { onClick() }
}
fun Context.outlinedButton(text: String, onClick: () -> Unit) = MaterialButton(this, null, R.attr.dbOutlinedButton).apply {
    this.text = text; layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT); setOnClickListener { onClick() }
}
fun Context.tonalButton(text: String, @DrawableRes icon: Int = 0, onClick: () -> Unit) = MaterialButton(this, null, R.attr.dbTonalButton).apply {
    this.text = text; if (icon != 0) setIconResource(icon); setOnClickListener { onClick() }
}
fun Context.textButton(text: String, @DrawableRes icon: Int = 0, onClick: () -> Unit) = MaterialButton(this, null, R.attr.dbTextButton).apply {
    this.text = text; if (icon != 0) setIconResource(icon); setOnClickListener { onClick() }
}
fun Context.iconButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) = MaterialButton(this, null, R.attr.dbIconButton).apply {
    setIconResource(icon); contentDescription = description; setOnClickListener { onClick() }
}

/** Material chip used as a static label. */
fun Context.chip(text: String, @DrawableRes icon: Int = 0): Chip = Chip(this).apply {
    this.text = text; isClickable = false; isCheckable = false
    if (icon != 0) { setChipIconResource(icon); isChipIconVisible = true }
}

/** Material segmented buttons. */
fun <V> Context.segmented(options: List<Pair<V, String>>, selected: V, onChange: (V) -> Unit): MaterialButtonToggleGroup =
    MaterialButtonToggleGroup(this).apply {
        isSingleSelection = true; isSelectionRequired = true
        options.forEachIndexed { i, (v, label) ->
            val b = MaterialButton(context, null, R.attr.dbOutlinedButton).apply { id = View.generateViewId(); text = label; tag = i; minHeight = dp(48) }
            addView(b, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            if (v == selected) check(b.id)
        }
        addOnButtonCheckedListener { _, id, checked -> if (checked) onChange(options[findViewById<View>(id).tag as Int].first) }
    }

// ---------------------------------------------------------------- app icons

/** App icon on a Material card. Elastic Views gives the press a springy squish. */
fun Context.appTile(d: Drawable?, sizeDp: Int, dark: Boolean, label: String, onClick: (() -> Unit)? = null): MaterialCardView = MaterialCardView(this).apply {
    radius = dp(sizeDp * 0.3f).toFloat(); cardElevation = 0f
    setCardBackgroundColor(if (dark) 0x1FFFFFFF else 0xCCFFFFFF.toInt())
    strokeWidth = dp(1); strokeColor = if (dark) 0x1FFFFFFF else 0x14000000
    contentDescription = label
    addView(ImageView(context).apply { setImageDrawable(d); scaleType = ImageView.ScaleType.FIT_CENTER },
        FrameLayout.LayoutParams(dp(sizeDp * 0.68f), dp(sizeDp * 0.68f), Gravity.CENTER))
    layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    if (onClick != null) elastic(onClick)
}

/** Elastic Views press. The action runs at once; the squish plays alongside, so nothing waits on an animation. */
fun View.elastic(onClick: () -> Unit) = setOnClickListener {
    elasticAnimation(0.92f, 0.92f, 180).doAction(); onClick()
}

// ---------------------------------------------------------------- live dot

/** Android Ripple Background, inflated from XML (it only reads its settings from attributes). */
fun Context.livePulse(): com.skyfishjy.library.RippleBackground =
    (LayoutInflater.from(this).inflate(R.layout.live_pulse, null) as com.skyfishjy.library.RippleBackground).also { r ->
        r.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { if (Motion.entry) r.startRippleAnimation() }
            override fun onViewDetachedFromWindow(v: View) { r.stopRippleAnimation() }
        })
    }

fun Context.liveChip(text: String, dark: Boolean): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
    addView(livePulse(), LinearLayout.LayoutParams(dp(22), dp(22)).apply { rightMargin = dp(6) })
    addView(text(text, TA.label))
}

// ---------------------------------------------------------------- slide to lock

/**
 * Material Slider as a slide-to-confirm: drag to the end to lock; let go early and it springs back.
 * The label underneath shimmers (Facebook Shimmer).
 */
fun Context.slideToLock(label: String, onConfirm: () -> Unit): View {
    val frame = card(dark = false, padH = 0, padV = 0)
    val inner = FrameLayout(this)
    val shimmer = ShimmerFrameLayout(this).apply {
        setShimmer(Shimmer.AlphaHighlightBuilder().setDuration(2200).setBaseAlpha(0.7f).setHighlightAlpha(1f).setAutoStart(Motion.entry).build())
        addView(text(label, TA.titleMedium, TA.variant).apply { gravity = Gravity.CENTER })
    }
    inner.addView(shimmer, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER).apply { leftMargin = dp(48) })
    val slider = Slider(this).apply {
        valueFrom = 0f; valueTo = 100f; value = 0f
        labelBehavior = com.google.android.material.slider.LabelFormatter.LABEL_GONE
        thumbRadius = dp(24); trackHeight = dp(56); haloRadius = 0; isTickVisible = false; trackStopIndicatorSize = 0
        trackActiveTintList = ColorStateList.valueOf(0x220066FF); trackInactiveTintList = ColorStateList.valueOf(0)
        thumbTintList = ColorStateList.valueOf(context.color(TA.primary)); thumbElevation = dp(2).toFloat()
        // thumb = Material shape + the Material Symbols arrow on top
        val knob = com.google.android.material.shape.MaterialShapeDrawable().apply {
            fillColor = ColorStateList.valueOf(context.color(TA.primary))
            setShapeAppearanceModel(com.google.android.material.shape.ShapeAppearanceModel.builder().setAllCornerSizes(dp(16).toFloat()).build())
        }
        val arrow = androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_arrow_forward)!!.mutate().apply { setTint(0xFFFFFFFF.toInt()) }
        setCustomThumbDrawable(android.graphics.drawable.LayerDrawable(arrayOf(knob, arrow)).apply {
            setLayerInset(1, dp(14), dp(14), dp(14), dp(14)); setBounds(0, 0, dp(52), dp(52))
        })
        var fired = false
        addOnChangeListener { _, v, _ -> shimmer.alpha = 1f - v / 100f }
        addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(s: Slider) {}
            override fun onStopTrackingTouch(s: Slider) {
                if (s.value >= 92f && !fired) { fired = true; s.value = 100f; s.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM); onConfirm() }
                else android.animation.ValueAnimator.ofFloat(s.value, 0f).apply {
                    duration = 360; addUpdateListener { s.value = it.animatedValue as Float }
                }.start()
            }
        })
        contentDescription = label
    }
    inner.addView(slider, FrameLayout.LayoutParams(MATCH_PARENT, dp(64), Gravity.CENTER_VERTICAL))
    frame.body.addView(inner, LinearLayout.LayoutParams(MATCH_PARENT, dp(64)))
    frame.layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    return frame
}

// ---------------------------------------------------------------- motion (AndroidViewAnimations)

/** Static renders turn entry animations off. */
object Motion { var entry = true }

fun staggerIn(views: List<View>) {
    if (!Motion.entry) return
    // Snappy: a short fade, everything visible within ~250 ms
    views.forEachIndexed { i, v -> v.alpha = 0f; YoYo.with(Techniques.FadeIn).duration(160).delay(i * 18L).playOn(v) }
}

fun View.shake() { if (Motion.entry) YoYo.with(Techniques.Shake).duration(360).playOn(this) }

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
    isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(dp(fadeDp)); clipToPadding = false
    addView(content, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
}

/** Scroll area that bottom-aligns short content. */
fun Context.bottomScroll(content: LinearLayout): ScrollView = scroller(content, 36).apply {
    isFillViewport = true; content.gravity = Gravity.BOTTOM
}

fun Context.divider(dark: Boolean) = com.google.android.material.divider.MaterialDivider(this).apply {
    dividerColor = if (dark) 0x1FFFFFFF else 0x141A1A1A
}

@Suppress("unused") @StyleRes private val keep = R.style.Theme_Darkbox
