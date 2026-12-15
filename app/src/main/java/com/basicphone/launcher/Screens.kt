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
import android.widget.LinearLayout
import android.widget.TextView

/** Screens are plain functions of their data, so they can be rendered in tests. */
object Screens {
    data class AppItem(val pkg: String, val label: String, val icon: Drawable?)

    fun hours(ms: Long): String {
        val m = ms / 60_000
        return if (m < 60) "$m min" else if (m % 60 == 0L) "${m / 60} h" else "${m / 60} h ${m % 60} min"
    }

    // ================================================================ START (outside a session)
    data class StartModel(val owner: Boolean, val apps: List<AppItem>, val sessions: Int, val totalMs: Long)

    fun start(c: Context, m: StartModel, layout: Prefs.Layout, onLayout: (Prefs.Layout) -> Unit,
              onStart: () -> Unit, onRemove: () -> Unit): View {
        val (root, outer) = c.screen()
        outer.setPadding(0, outer.paddingTop, 0, outer.paddingBottom)
        val col = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(28), 0, c.dp(28), c.dp(12)) }
        val scroll = android.widget.ScrollView(c).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(c.dp(32)); addView(col)
        }
        outer.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        col.addView(c.label("DARKBOX", 12f, T.medium(c), T.INK2, 0.24f))
        col.gap(14)
        col.addView(c.label("45:00", 104f, T.display(c), tracking = -0.02f))
        val sub = SpannableString("minutes away. No way out.").apply { setSpan(ForegroundColorSpan(T.INK), 14, length, 0) }
        col.addView(c.label(sub, 24f, T.italic(c), T.INK2).apply { setPadding(0, c.dp(4), 0, 0) })

        col.addView(c.sectionLabel("Only these work"))
        for (app in m.apps) {
            val row = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, c.dp(6), 0, c.dp(6)) }
            row.addView(c.appIcon(app.icon, false), LinearLayout.LayoutParams(c.dp(26), c.dp(26)).apply { rightMargin = c.dp(14) })
            row.addView(c.label(app.label, 22f, T.display(c)))
            col.addView(row)
        }

        col.addView(c.sectionLabel("Session screen shows"))
        col.addView(Segmented(c, Prefs.Layout.entries.map { it to it.title }, layout, onLayout))

        val bar = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(28), c.dp(12), c.dp(28), 0) }
        if (m.sessions > 0) bar.addView(c.label("${m.sessions} session${if (m.sessions == 1) "" else "s"} · ${hours(m.totalMs)} in the dark",
            14f, T.regular(c), T.INK2).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, c.dp(12)) },
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        if (m.owner) {
            bar.addView(SlideToConfirm(c, "slide to lock for 45 min", onStart))
            bar.addView(c.ghostButton("Remove device owner", T.INK3) { onRemove() }.apply { textSize = 13f; setPadding(0, c.dp(12), 0, 0) })
        } else {
            val card = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL; setPadding(c.dp(18), c.dp(16), c.dp(18), c.dp(16))
                background = pill(T.SURFACE, radius = c.dp(18).toFloat())
            }
            card.addView(c.label("Needs device owner", 16f, T.medium(c), T.AMBER))
            card.addView(c.label("Without it Darkbox can't lock anything. Run once (see README):", 14f, T.regular(c), T.INK2).apply { setPadding(0, c.dp(6), 0, c.dp(8)) })
            card.addView(c.label("adb shell dpm set-device-owner ${c.packageName}/.AdminReceiver", 13f, T.medium(c)).apply { setTextIsSelectable(true) })
            bar.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        outer.addView(bar)
        return root
    }

    // ================================================================ SESSION (inside the box)
    interface SessionActions { fun openApp(pkg: String) }

    class SessionHandle(val dial: CooldownDial) {
        fun update(leftMs: Long) = dial.set(1f - leftMs.toFloat() / Session.LENGTH_MS, leftMs)
    }

    fun session(c: Context, apps: List<AppItem>, layout: Prefs.Layout, backAt: String, a: SessionActions): Pair<View, SessionHandle> {
        val (root, col) = c.screen()
        col.setPadding(c.dp(24), c.dp(20), c.dp(24), c.dp(16))
        // Dial scales with the screen: at most 62% of the width or 30% of the height.
        val dm = c.resources.displayMetrics
        val dialPx = minOf((dm.widthPixels * 0.62f).toInt(), (dm.heightPixels * 0.30f).toInt())
        val dial = CooldownDial(c)
        col.addView(dial, LinearLayout.LayoutParams(MATCH_PARENT, dialPx))
        col.addView(c.label("back at $backAt", 18f, T.italic(c), T.INK2).apply { gravity = Gravity.CENTER; setPadding(0, c.dp(10), 0, c.dp(8)) },
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // Apps get all remaining space; they sit at the bottom and scroll if they don't fit.
        val list = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        when (layout) {
            Prefs.Layout.ICONS -> list.addView(iconGrid(c, apps, a))
            else -> for (app in apps) {
                val row = LinearLayout(c).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, c.dp(7), c.dp(24), c.dp(7)); minimumHeight = c.dp(56)
                }
                if (layout == Prefs.Layout.BOTH && app.icon != null)
                    row.addView(c.appIcon(app.icon, false), LinearLayout.LayoutParams(c.dp(36), c.dp(36)).apply { rightMargin = c.dp(16) })
                row.addView(c.label(app.label, if (layout == Prefs.Layout.NAMES) 34f else 30f, T.display(c), tracking = -0.01f).apply { maxLines = 1 })
                row.pressable(0.97f) { a.openApp(app.pkg) }
                list.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            }
        }
        col.addView(c.bottomScroll(list), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        return root to SessionHandle(dial)
    }

    /** Icons only: a centred grid, 4 per row, big touch targets. */
    private fun iconGrid(c: Context, apps: List<AppItem>, a: SessionActions): View {
        val cols = minOf(4, maxOf(1, apps.size))
        val grid = android.widget.GridLayout(c).apply { columnCount = cols }
        // Fit 4 per row on any width: cell = available / 4, icon = cell minus padding, capped at 64dp.
        val avail = c.resources.displayMetrics.widthPixels - c.dp(48)
        val pad = c.dp(10)
        val size = minOf(c.dp(64), avail / 4 - pad * 2)
        for (app in apps) {
            val cell = android.widget.FrameLayout(c).apply { setPadding(pad, pad, pad, pad); contentDescription = app.label }
            cell.addView(c.appIcon(app.icon, false), android.widget.FrameLayout.LayoutParams(size, size))
            cell.pressable(0.92f) { a.openApp(app.pkg) }
            grid.addView(cell)
        }
        return android.widget.FrameLayout(c).apply {
            addView(grid, android.widget.FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER_HORIZONTAL))
            setPadding(0, 0, 0, c.dp(12))
        }
    }

    // ================================================================ DONE
    fun done(c: Context, sessions: Int, totalMs: Long, onAgain: () -> Unit, onClose: () -> Unit): View {
        val (root, col) = c.screen()
        col.grow()
        col.addView(c.label("Done.", 96f, T.display(c), tracking = -0.02f))
        col.addView(c.label("45 minutes, all yours.", 26f, T.italic(c), T.INK2).apply { setPadding(0, c.dp(4), 0, 0) })
        col.gap(28)
        col.addView(c.label("$sessions session${if (sessions == 1) "" else "s"} · ${hours(totalMs)} in the dark", 15f, T.regular(c), T.INK2))
        col.grow()
        col.addView(c.primaryButton("Another 45", onAgain))
        col.addView(c.ghostButton("Back to phone") { onClose() })
        return root
    }
}
