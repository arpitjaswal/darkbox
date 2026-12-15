package com.basicphone.launcher

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Screens are plain functions of their data, so they can be rendered in tests. */
object Screens {
    data class AppItem(val pkg: String, val label: String, val role: String, val icon: Drawable?)

    fun duration(ms: Long): String {
        val m = ms / 60_000
        return if (m < 60) "${m}m" else if (m % 60 == 0L) "${m / 60}h" else "${m / 60}h ${m % 60}m"
    }

    // ================================================================ START (light glass)
    data class StartModel(val owner: Boolean, val apps: List<AppItem>, val sessions: Int, val totalMs: Long)

    fun start(c: Context, m: StartModel, layout: Prefs.Layout, onLayout: (Prefs.Layout) -> Unit,
              onStart: () -> Unit, onRemove: () -> Unit): View {
        val (root, outer, _) = c.screen(dark = false)
        outer.setPadding(0, outer.paddingTop, 0, outer.paddingBottom)
        val col = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(20), c.dp(4), c.dp(20), c.dp(20)) }
        outer.addView(c.scroller(col), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        val enter = mutableListOf<View>()

        // top bar
        val top = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(c.label("Darkbox", 18f, T.bold(), tracking = -0.01f), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        if (m.sessions > 0) top.addView(c.label("${m.sessions} sessions · ${duration(m.totalMs)}", 12f, T.medium(), T.SECONDARY).apply {
            setPadding(c.dp(12), c.dp(7), c.dp(12), c.dp(7)); background = GlassDrawable(c, false, 10f, 1.2f)
        })
        col.addView(top); enter += top
        col.gap(18)

        // hero
        val hero = c.glass(dark = false, padH = 22, padV = 22, radius = 20f, strength = 1.1f, iridescent = true)
        hero.addView(c.caps(if (m.owner) "Focus session" else "Setup needed", if (m.owner) T.SECONDARY else T.WARN))
        hero.addView(ChromaticText(c, "45:00", 84f, T.PRIMARY, dark = false, tracking = -0.04f),
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = c.dp(6) })
        hero.addView(c.label("Just the essentials. No way out.", 20f, T.semibold(), tracking = -0.01f).apply { setPadding(0, c.dp(2), 0, 0) })
        hero.addView(c.label("Calls, texts, payments, rides and maps keep working. Everything else is locked until the timer ends.",
            15f, T.regular(), T.SECONDARY).apply { setLineSpacing(0f, 1.45f); setPadding(0, c.dp(10), 0, 0) })
        col.addView(hero, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)); enter += hero

        // what still works
        col.gap(22)
        val worksLabel = c.caps("What still works", T.SECONDARY).apply { setPadding(c.dp(4), 0, 0, c.dp(10)) }
        col.addView(worksLabel); enter += worksLabel
        val list = c.glass(dark = false, padH = 14, padV = 4, radius = 16f)
        m.apps.forEachIndexed { i, app ->
            if (i > 0) list.addView(c.hairline(0x141A1A1A, 54))
            val row = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, c.dp(10), 0, c.dp(10)) }
            row.addView(c.appTile(app.icon, 40, false))
            val texts = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(14), 0, 0, 0) }
            texts.addView(c.label(app.label, 16f, T.semibold()))
            texts.addView(c.label(app.role, 13f, T.regular(), T.SECONDARY).apply { setPadding(0, c.dp(3), 0, 0) })
            row.addView(texts)
            list.addView(row)
        }
        col.addView(list, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)); enter += list

        // layout choice
        col.gap(22)
        val lay = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        lay.addView(c.caps("Inside the session, show", T.SECONDARY).apply { setPadding(c.dp(4), 0, 0, c.dp(10)) })
        lay.addView(Segmented(c, Prefs.Layout.entries.map { it to it.title }, layout, onLayout))
        col.addView(lay); enter += lay

        // bottom bar
        val bar = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(20), c.dp(10), c.dp(20), 0) }
        if (m.owner) {
            bar.addView(SlideToConfirm(c, "Slide to lock for 45 min", onStart))
            bar.addView(c.linkButton("Remove device owner", T.MUTED) { onRemove() })
        } else {
            val card = c.glass(dark = false, padH = 18, padV = 16, radius = 16f, strength = 1.2f)
            card.addView(c.label("One-time setup", 16f, T.semibold()))
            card.addView(c.label("Darkbox has to be device owner before it can lock anything. Run this once from adb:",
                14f, T.regular(), T.SECONDARY).apply { setPadding(0, c.dp(6), 0, c.dp(10)); setLineSpacing(0f, 1.35f) })
            card.addView(c.label("adb shell dpm set-device-owner ${c.packageName}/.AdminReceiver", 12f, android.graphics.Typeface.MONOSPACE).apply {
                setTextIsSelectable(true); setPadding(c.dp(12), c.dp(10), c.dp(12), c.dp(10)); background = rounded(0x0F1A1A1A, c.dp(10).toFloat())
            })
            bar.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        outer.addView(bar); enter += bar
        staggerIn(enter)
        return root
    }

    // ================================================================ SESSION (dark glass)
    interface SessionActions { fun openApp(pkg: String) }

    val QUOTES = listOf(
        "Boredom is where ideas start.",
        "Nothing out there needs you right now.",
        "Look up. Notice something.",
        "The feed will still be there later.",
        "Calls, payments and rides still work.",
    )

    class SessionHandle(val dial: CooldownDial, private val quote: TextView, val background: LiquidBackground) {
        private var last = -1
        fun update(leftMs: Long) {
            dial.set(1f - leftMs.toFloat() / Session.LENGTH_MS, leftMs)
            val i = (leftMs / 20_000).toInt() % QUOTES.size
            if (i != last) {
                val first = last == -1; last = i
                if (first) { quote.text = QUOTES[i]; return }
                quote.animate().alpha(0f).translationY(-8f).setDuration(300).withEndAction {
                    quote.text = QUOTES[i]; quote.translationY = 8f
                    quote.animate().alpha(1f).translationY(0f).setDuration(480).setInterpolator(SPRING).start()
                }.start()
            }
        }
    }

    fun session(c: Context, apps: List<AppItem>, layout: Prefs.Layout, backAt: String, a: SessionActions): Pair<View, SessionHandle> {
        val (root, col, bg) = c.screen(dark = true)
        val enter = mutableListOf<View>()

        val top = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(c.liveChip("Locked in", dark = true), LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        top.addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
        top.addView(c.label("back at $backAt", 13f, T.medium(), T.ON_DARK3))
        col.addView(top); enter += top

        val dm = c.resources.displayMetrics
        val dialPx = minOf((dm.widthPixels * 0.68f).toInt(), (dm.heightPixels * 0.32f).toInt())
        val dial = CooldownDial(c)
        col.addView(dial, LinearLayout.LayoutParams(MATCH_PARENT, dialPx).apply { topMargin = c.dp(14) }); enter += dial
        val quote = c.label(QUOTES[0], 16f, T.medium(), T.ON_DARK2).apply { gravity = Gravity.CENTER; setPadding(c.dp(12), c.dp(14), c.dp(12), c.dp(4)) }
        col.addView(quote, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)); enter += quote

        val list = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        list.addView(c.caps("Available", T.ON_DARK3).apply { setPadding(c.dp(4), c.dp(12), 0, c.dp(12)) })
        when (layout) {
            Prefs.Layout.BOTH -> list.addView(stage(c, apps, 3, 64, true, a))
            Prefs.Layout.ICONS -> list.addView(stage(c, apps, 4, 64, false, a))
            Prefs.Layout.NAMES -> apps.forEachIndexed { i, app ->
                val row = LinearLayout(c).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GlassDrawable(c, true, 14f, 1f); setPadding(c.dp(20), 0, c.dp(18), 0)
                    pressable(0.985f) { a.openApp(app.pkg) }
                }
                row.addView(c.label(app.label, 18f, T.semibold(), T.ON_DARK), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                row.addView(c.label(app.role, 13f, T.medium(), T.ON_DARK3))
                list.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, c.dp(56)).apply { if (i > 0) topMargin = c.dp(8) })
            }
        }
        val sc = c.bottomScroll(list)
        col.addView(sc, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)); enter += sc

        val foot = c.label("Home, back and restart all lead here.", 12f, T.medium(), T.ON_DARK3).apply { gravity = Gravity.CENTER; setPadding(0, c.dp(12), 0, 0) }
        col.addView(foot, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        staggerIn(enter)
        return root to SessionHandle(dial, quote, bg)
    }

    /** Glass app tiles, named or not. Always fits `cols` per row. */
    private fun stage(c: Context, apps: List<AppItem>, cols: Int, maxDp: Int, named: Boolean, a: SessionActions): View {
        val grid = GridLayout(c).apply { columnCount = cols }
        val avail = c.resources.displayMetrics.widthPixels - c.dp(40)
        val cell = avail / cols
        val size = minOf(c.dp(maxDp), cell - c.dp(22))
        val sizeDp = (size / c.resources.displayMetrics.density).toInt()
        for (app in apps) {
            val tile = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, c.dp(8), 0, c.dp(10)); contentDescription = app.label
            }
            tile.addView(c.appTile(app.icon, sizeDp, true))
            if (named) tile.addView(c.label(app.label, 13f, T.medium(), T.ON_DARK2).apply {
                maxLines = 1; gravity = Gravity.CENTER; setPadding(c.dp(4), c.dp(8), c.dp(4), 0)
                ellipsize = android.text.TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            tile.pressable(0.94f) { a.openApp(app.pkg) }
            grid.addView(tile, GridLayout.LayoutParams().apply { width = cell })
        }
        return FrameLayout(c).apply { addView(grid, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER_HORIZONTAL)) }
    }

    // ================================================================ DONE (light glass)
    fun done(c: Context, sessions: Int, totalMs: Long, onAgain: () -> Unit, onClose: () -> Unit): View {
        val (root, col, _) = c.screen(dark = false)
        val enter = mutableListOf<View>()
        col.grow()
        val card = c.glass(dark = false, padH = 24, padV = 26, radius = 24f, strength = 1.1f, iridescent = true)
        val badge = FrameLayout(c).apply { background = rounded(T.ACCENT, c.dp(16).toFloat()) }
        badge.addView(Glyph(c, Glyph.Kind.CHECK, T.NEUTRAL, 3f), FrameLayout.LayoutParams(c.dp(30), c.dp(30), Gravity.CENTER))
        card.addView(badge, LinearLayout.LayoutParams(c.dp(56), c.dp(56)))
        card.addView(ChromaticText(c, "Done.", 56f, T.PRIMARY, dark = false), LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = c.dp(18) })
        card.addView(c.label("45 minutes, all yours.", 18f, T.medium(), T.SECONDARY).apply { setPadding(0, c.dp(4), 0, 0) })
        card.addView(c.hairline(0x141A1A1A).apply { (layoutParams as LinearLayout.LayoutParams).setMargins(0, c.dp(22), 0, c.dp(18)) })
        val stats = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
        fun stat(value: String, label: String) = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            addView(c.label(value, 26f, T.bold(), tracking = -0.02f))
            addView(c.caps(label, T.SECONDARY).apply { setPadding(0, c.dp(6), 0, 0) })
        }
        stats.addView(stat("$sessions", "Sessions"), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        stats.addView(stat(duration(totalMs), "Locked in"), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        card.addView(stats)
        col.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)); enter += card
        col.grow()
        val again = c.primaryButton("Another 45", onAgain)
        col.addView(again); enter += again
        val back = c.ghostButton("Back to phone", false) { onClose() }
        col.addView(back, LinearLayout.LayoutParams(MATCH_PARENT, c.dp(52)).apply { topMargin = c.dp(10) }); enter += back
        staggerIn(enter)
        return root
    }
}
