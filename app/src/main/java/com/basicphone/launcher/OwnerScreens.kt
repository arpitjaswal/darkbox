package com.basicphone.launcher

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.progressindicator.CircularProgressIndicator

/** The device-owner wizard's pages. Plain data in, view out, so every page is snapshot-tested. */
object OwnerScreens {
    /** One line of a page. [done] true shows a check, false a number; [action] makes the row tappable. */
    data class Item(val title: String, val body: String, val done: Boolean = false, val action: String? = null)

    enum class Tone { WAIT, OK, ERROR, INFO }

    data class Page(
        val step: Int, val total: Int, val title: String, val subtitle: String,
        val items: List<Item>, val primary: String, val primaryAction: String,
        val secondary: String? = null, val secondaryAction: String? = null,
        val status: String? = null, val tone: Tone = Tone.WAIT, val busy: Boolean = false, val back: Boolean = true,
    )

    fun page(base: Context, p: Page, act: (String) -> Unit, onBack: () -> Unit): View {
        val c = base.themed(false)
        val content = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        if (p.items.isNotEmpty()) {
            val card = c.card(dark = false, padH = 6, padV = 4)
            p.items.forEachIndexed { i, it ->
                if (i > 0) card.body.addView(c.divider(false).apply { dividerInsetStart = c.dp(58); dividerInsetEnd = c.dp(12) })
                card.body.addView(row(c, i + 1, it, act))
            }
            content.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        if (p.status != null) content.addView(status(c, p.status, p.tone), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = c.dp(14) })

        val primary = c.primaryButton(if (p.busy) "Working…" else p.primary, if (p.busy) 0 else R.drawable.ic_arrow_forward) { act(p.primaryAction) }
            .apply { isEnabled = !p.busy }
        val extra = if (p.secondary != null && p.secondaryAction != null)
            c.textButton(p.secondary) { act(p.secondaryAction) }.apply {
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = c.dp(6) }; isEnabled = !p.busy
            } else null
        return Screens.setupFrame(c, p.step, p.total, p.title, p.subtitle, c.scroller(content, 24), primary,
            if (p.back) onBack else null, extra)
    }

    private fun row(c: Context, n: Int, it: Item, act: (String) -> Unit): View {
        val r = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(c.dp(12), c.dp(12), c.dp(10), c.dp(12)); minimumHeight = c.dp(56)
        }
        val accent = c.color(TA.primary)
        val circle = { fill: Int -> GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(fill) } }
        val mark: View = if (it.done) ImageView(c).apply {
            setImageResource(R.drawable.ic_check); imageTintList = ColorStateList.valueOf(0xFFFFFFFF.toInt())
            background = circle(accent); setPadding(c.dp(6), c.dp(6), c.dp(6), c.dp(6)); contentDescription = "Done"
        } else TextView(c).apply {
            gravity = Gravity.CENTER; textSize = 14f; typeface = android.graphics.Typeface.create(typeface, 700, false)
            text = "$n"; setTextColor(accent); background = circle((accent and 0x00FFFFFF) or 0x1F000000); contentDescription = "Step $n"
        }
        r.addView(mark, LinearLayout.LayoutParams(c.dp(30), c.dp(30)))
        val t = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(16), 0, c.dp(8), 0) }
        t.addView(c.text(it.title, TA.titleMedium).apply { if (it.done) alpha = 0.6f })
        if (it.body.isNotEmpty()) t.addView(c.text(it.body, TA.bodyMedium, TA.variant).apply { setPadding(0, c.dp(3), 0, 0); setLineSpacing(0f, 1.15f) })
        r.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        if (it.action != null) {
            r.addView(ImageView(c).apply {
                setImageResource(R.drawable.ic_chevron_right); imageTintList = ColorStateList.valueOf(c.color(TA.variant))
            }, LinearLayout.LayoutParams(c.dp(22), c.dp(22)))
            val ta = c.obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground))
            r.background = ta.getDrawable(0); ta.recycle()
            r.setOnClickListener { _ -> act(it.action) }
        }
        return r
    }

    private fun status(c: Context, text: String, tone: Tone): View {
        val r = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(c.dp(6), 0, c.dp(6), 0) }
        val err = c.color(com.google.android.material.R.attr.colorError)
        when (tone) {
            Tone.WAIT -> r.addView(CircularProgressIndicator(c).apply {
                isIndeterminate = true; indicatorSize = c.dp(18); trackThickness = c.dp(2)
                if (!Motion.entry) { isIndeterminate = false; progress = 70 }   // tests: no endless animation
            }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            Tone.OK -> r.addView(ImageView(c).apply { setImageResource(R.drawable.ic_check); imageTintList = ColorStateList.valueOf(c.color(TA.primary)) },
                LinearLayout.LayoutParams(c.dp(20), c.dp(20)))
            Tone.ERROR -> r.addView(ImageView(c).apply { setImageResource(R.drawable.ic_close); imageTintList = ColorStateList.valueOf(err) },
                LinearLayout.LayoutParams(c.dp(20), c.dp(20)))
            Tone.INFO -> r.addView(ImageView(c).apply { setImageResource(R.drawable.ic_shield); imageTintList = ColorStateList.valueOf(c.color(TA.variant)) },
                LinearLayout.LayoutParams(c.dp(20), c.dp(20)))
        }
        r.addView(c.text(text, TA.bodyMedium, if (tone == Tone.ERROR) com.google.android.material.R.attr.colorError else TA.variant)
            .apply { setPadding(c.dp(12), 0, 0, 0); setLineSpacing(0f, 1.15f) }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        if (tone == Tone.ERROR) r.post { r.shake() }
        return r
    }
}
