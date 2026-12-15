package com.basicphone.launcher

import android.content.Context
import android.graphics.drawable.Drawable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.text.style.TypefaceSpan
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

    // ================================================================ START: the hallway (cream)
    data class StartModel(val owner: Boolean, val apps: List<AppItem>, val sessions: Int, val totalMs: Long)

    fun start(c: Context, m: StartModel, layout: Prefs.Layout, onLayout: (Prefs.Layout) -> Unit,
              onStart: () -> Unit, onRemove: () -> Unit): View {
        val (root, outer) = c.screen(T.CREAM)
        outer.setPadding(0, outer.paddingTop, 0, outer.paddingBottom)
        val col = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(20), c.dp(4), c.dp(20), c.dp(20)) }
        outer.addView(c.scroller(col), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        // top bar
        val top = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(c.label("Darkbox", 22f, T.serif(c)), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        if (m.sessions > 0) top.addView(c.label("${m.sessions} · ${duration(m.totalMs)}", 12f, T.semibold(c), T.INK2).apply {
            setPadding(c.dp(12), c.dp(7), c.dp(12), c.dp(7)); background = pill(T.CREAM_PRESSED)
        })
        col.addView(top)
        col.gap(20)

        // hero card
        val hero = c.card(light = true, padH = 22, padV = 22)
        hero.addView(
            if (m.owner) c.statusPill("Ready", T.ACCENT, T.ACCENT_SOFT, pulse = false)
            else c.statusPill("Needs setup", T.AMBER, T.AMBER_SOFT, pulse = false),
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        hero.addView(View(c), LinearLayout.LayoutParams(1, c.dp(16)))
        val title = SpannableString("45 minutes\nin the dark.").apply {
            setSpan(TypefaceSpan(T.italic(c)), 11, length, 0); setSpan(ForegroundColorSpan(T.INK2), 11, length, 0)
        }
        hero.addView(c.label(title, 40f, T.serif(c), tracking = -0.01f).apply { setLineSpacing(0f, 1.02f) })
        hero.addView(View(c), LinearLayout.LayoutParams(1, c.dp(12)))
        hero.addView(c.label("Calls, texts, payments, rides and maps. Everything else is gone until the timer runs out. There's no early exit.",
            15f, T.regular(c), T.INK2).apply { setLineSpacing(0f, 1.4f) })
        hero.addView(View(c), LinearLayout.LayoutParams(1, c.dp(18)))
        val stackRow = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        stackRow.addView(c.avatarStack(m.apps.take(5).map { it.icon }, 34, T.CREAM_CARD))
        stackRow.addView(c.label("${m.apps.size} apps stay on", 14f, T.medium(c), T.INK2).apply { setPadding(c.dp(12), 0, 0, 0) })
        hero.addView(stackRow)
        col.addView(hero, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // what still works
        col.gap(26)
        col.addView(c.overline("What still works", T.INK3).apply { setPadding(c.dp(6), 0, 0, c.dp(10)) })
        val list = c.card(light = true, padH = 16, padV = 6)
        m.apps.forEachIndexed { i, app ->
            if (i > 0) list.addView(c.hairline(T.DIVIDER_L, 56))
            val row = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, c.dp(10), 0, c.dp(10)) }
            row.addView(c.appAvatar(app.icon, 40))
            val texts = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(16), 0, 0, 0) }
            texts.addView(c.label(app.label, 16f, T.semibold(c)))
            texts.addView(c.label(app.role, 13f, T.regular(c), T.INK2).apply { setPadding(0, c.dp(3), 0, 0) })
            row.addView(texts)
            list.addView(row)
        }
        col.addView(list, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // layout choice
        col.gap(26)
        col.addView(c.overline("Inside the box, show", T.INK3).apply { setPadding(c.dp(6), 0, 0, c.dp(10)) })
        col.addView(Segmented(c, Prefs.Layout.entries.map { it to it.title }, layout, onLayout))

        // bottom bar
        val bar = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(20), c.dp(10), c.dp(20), 0) }
        if (m.owner) {
            bar.addView(SlideToConfirm(c, "Slide to lock for 45 min", onStart))
            bar.addView(c.textButton("Remove device owner", T.INK3) { onRemove() }.apply { textSize = 12f; setPadding(0, c.dp(12), 0, c.dp(2)) })
        } else {
            val card = c.card(light = true, padH = 18, padV = 16)
            card.addView(c.label("One-time setup needed", 16f, T.semibold(c)))
            card.addView(c.label("Darkbox needs to be device owner before it can lock anything. Run once (see README):",
                14f, T.regular(c), T.INK2).apply { setPadding(0, c.dp(6), 0, c.dp(10)); setLineSpacing(0f, 1.3f) })
            card.addView(c.label("adb shell dpm set-device-owner ${c.packageName}/.AdminReceiver", 12f, T.medium(c)).apply {
                setTextIsSelectable(true); setPadding(c.dp(12), c.dp(10), c.dp(12), c.dp(10)); background = pill(T.CREAM_PRESSED, radius = c.dp(12).toFloat())
            })
            bar.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        outer.addView(bar)
        return root
    }

    // ================================================================ SESSION: the room (warm dark)
    interface SessionActions { fun openApp(pkg: String) }

    val QUOTES = listOf(
        "Boredom is where ideas start.",
        "Nothing out there needs you right now.",
        "Look up. Notice something.",
        "The feed will still be there. You might not.",
        "Calls, payments and rides still work.",
    )

    class SessionHandle(val dial: CooldownDial, private val quote: TextView) {
        private var last = -1
        fun update(leftMs: Long) {
            dial.set(1f - leftMs.toFloat() / Session.LENGTH_MS, leftMs)
            val i = (leftMs / 20_000).toInt() % QUOTES.size
            if (i != last) {
                val first = last == -1; last = i
                if (first) { quote.text = QUOTES[i]; return }
                quote.animate().alpha(0f).setDuration(300).withEndAction {
                    quote.text = QUOTES[i]; quote.animate().alpha(1f).setDuration(600).start()
                }.start()
            }
        }
    }

    fun session(c: Context, apps: List<AppItem>, layout: Prefs.Layout, backAt: String, a: SessionActions): Pair<View, SessionHandle> {
        val (root, col) = c.screen(T.ROOM)

        // top bar: live pill + back time
        val top = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(c.statusPill("Locked in", T.ACCENT, T.ACCENT_SOFT), LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        top.addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
        top.addView(c.label("back at $backAt", 13f, T.medium(c), T.CTEXT3))
        col.addView(top)

        // dial: scales with the screen
        val dm = c.resources.displayMetrics
        val dialPx = minOf((dm.widthPixels * 0.66f).toInt(), (dm.heightPixels * 0.31f).toInt())
        val dial = CooldownDial(c)
        col.addView(dial, LinearLayout.LayoutParams(MATCH_PARENT, dialPx).apply { topMargin = c.dp(14) })
        val quote = c.label(QUOTES[0], 18f, T.italic(c), T.CTEXT2).apply { gravity = Gravity.CENTER; setPadding(c.dp(12), c.dp(14), c.dp(12), c.dp(6)) }
        col.addView(quote, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // apps: bottom-anchored, scroll if needed
        val list = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        list.addView(c.overline("Available", T.CTEXT3).apply { setPadding(c.dp(4), c.dp(12), 0, c.dp(12)) })
        when (layout) {
            Prefs.Layout.BOTH -> list.addView(stage(c, apps, 3, 60, true, a))
            Prefs.Layout.ICONS -> list.addView(stage(c, apps, 4, 60, false, a))
            Prefs.Layout.NAMES -> apps.forEachIndexed { i, app ->
                val row = LinearLayout(c).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = pill(T.SURF1); setPadding(c.dp(22), 0, c.dp(20), 0)
                    pressable(0.98f) { a.openApp(app.pkg) }
                }
                row.addView(c.label(app.label, 22f, T.serif(c), T.CTEXT), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                row.addView(c.label(app.role, 13f, T.medium(c), T.CTEXT3))
                list.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, c.dp(58)).apply { if (i > 0) topMargin = c.dp(8) })
            }
        }
        col.addView(c.bottomScroll(list), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        // footer
        col.addView(c.hairline(T.DIVIDER_D).apply { (layoutParams as LinearLayout.LayoutParams).topMargin = c.dp(12) })
        col.addView(c.label("Home, back and restart all lead here.", 12f, T.medium(c), T.CTEXT3).apply {
            gravity = Gravity.CENTER; setPadding(0, c.dp(12), 0, 0)
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        return root to SessionHandle(dial, quote)
    }

    /** Grid of circular app faces, optionally named underneath. Always fits `cols` per row. */
    private fun stage(c: Context, apps: List<AppItem>, cols: Int, maxDp: Int, named: Boolean, a: SessionActions): View {
        val grid = GridLayout(c).apply { columnCount = cols }
        val avail = c.resources.displayMetrics.widthPixels - c.dp(40)
        val cell = avail / cols
        val size = minOf(c.dp(maxDp), cell - c.dp(20))
        val sizeDp = (size / c.resources.displayMetrics.density).toInt()
        for (app in apps) {
            val tile = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, c.dp(8), 0, c.dp(10)); contentDescription = app.label
            }
            tile.addView(c.appAvatar(app.icon, sizeDp, T.SURF2))
            if (named) tile.addView(c.label(app.label, 13f, T.semibold(c), T.CTEXT).apply {
                maxLines = 1; gravity = Gravity.CENTER; setPadding(c.dp(4), c.dp(8), c.dp(4), 0)
                ellipsize = android.text.TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            tile.pressable(0.94f) { a.openApp(app.pkg) }
            grid.addView(tile, GridLayout.LayoutParams().apply { width = cell })
        }
        return FrameLayout(c).apply { addView(grid, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER_HORIZONTAL)) }
    }

    // ================================================================ DONE: back in the hallway
    fun done(c: Context, sessions: Int, totalMs: Long, onAgain: () -> Unit, onClose: () -> Unit): View {
        val (root, col) = c.screen(T.CREAM)
        col.setPadding(c.dp(20), c.dp(16), c.dp(20), c.dp(16))
        col.grow()
        val badge = FrameLayout(c).apply { background = oval(T.ACCENT_SOFT) }
        badge.addView(PulseDot(c, T.ACCENT), FrameLayout.LayoutParams(c.dp(44), c.dp(44), Gravity.CENTER))
        col.addView(badge, LinearLayout.LayoutParams(c.dp(84), c.dp(84)))
        col.gap(24)
        col.addView(c.label("Done.", 64f, T.serif(c), tracking = -0.01f))
        col.addView(c.label("45 minutes, all yours.", 22f, T.italic(c), T.INK2).apply { setPadding(0, c.dp(6), 0, 0) })
        col.gap(28)
        val stats = c.card(light = true, padH = 20, padV = 18).apply { orientation = LinearLayout.HORIZONTAL }
        fun stat(value: String, label: String) = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            addView(c.label(value, 28f, T.serif(c)))
            addView(c.overline(label, T.INK3).apply { setPadding(0, c.dp(6), 0, 0) })
        }
        stats.addView(stat("$sessions", "Sessions"), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        stats.addView(View(c).apply { setBackgroundColor(T.DIVIDER_L) }, LinearLayout.LayoutParams(1, MATCH_PARENT).apply { rightMargin = c.dp(20) })
        stats.addView(stat(duration(totalMs), "In the dark"), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        col.addView(stats, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        col.grow()
        col.addView(c.pillButton("Another 45", T.ACCENT, T.ACCENT_INK, onAgain))
        col.addView(c.textButton("Back to phone", T.INK2) { onClose() })
        return root
    }
}
