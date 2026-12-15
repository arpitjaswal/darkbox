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

    fun start(c: Context, m: StartModel, onStart: () -> Unit, onRemove: () -> Unit): View {
        val (root, col) = c.screen()
        col.addView(c.label("DARKBOX", 12f, T.medium(c), T.INK2, 0.24f))
        col.gap(18)
        col.addView(c.label("45:00", 120f, T.display(c), tracking = -0.02f))
        val sub = SpannableString("minutes away. No way out.").apply {
            setSpan(ForegroundColorSpan(T.INK), 14, length, 0)
        }
        col.addView(c.label(sub, 26f, T.italic(c), T.INK2).apply { setPadding(0, c.dp(4), 0, 0) })

        col.addView(c.sectionLabel("Only these work"))
        val grid = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        for (app in m.apps) {
            val row = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, c.dp(7), 0, c.dp(7)) }
            row.addView(c.appIcon(app.icon, false), LinearLayout.LayoutParams(c.dp(28), c.dp(28)).apply { rightMargin = c.dp(14) })
            row.addView(c.label(app.label, 24f, T.display(c)))
            grid.addView(row)
        }
        col.addView(grid)

        col.grow()
        if (m.sessions > 0) col.addView(c.label("${m.sessions} session${if (m.sessions == 1) "" else "s"} · ${hours(m.totalMs)} in the dark",
            14f, T.regular(c), T.INK2).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, c.dp(16)) },
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        if (m.owner) {
            col.addView(SlideToConfirm(c, "slide to lock for 45 min", onStart))
            col.addView(c.ghostButton("Remove device owner", T.INK3) { onRemove() }.apply { textSize = 13f })
        } else {
            val card = LinearLayout(c).apply {
                orientation = LinearLayout.VERTICAL; setPadding(c.dp(18), c.dp(16), c.dp(18), c.dp(16))
                background = pill(T.SURFACE, radius = c.dp(18).toFloat())
            }
            card.addView(c.label("Needs device owner", 16f, T.medium(c), T.AMBER))
            card.addView(c.label("Without it Darkbox can't lock anything. Run once (see README):", 14f, T.regular(c), T.INK2).apply { setPadding(0, c.dp(6), 0, c.dp(8)) })
            card.addView(c.label("adb shell dpm set-device-owner ${c.packageName}/.AdminReceiver", 13f, T.medium(c)).apply { setTextIsSelectable(true) })
            col.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        return root
    }

    // ================================================================ SESSION (inside the box)
    interface SessionActions { fun openApp(pkg: String) }

    class SessionHandle(val dial: CooldownDial) {
        fun update(leftMs: Long) = dial.set(1f - leftMs.toFloat() / Session.LENGTH_MS, leftMs)
    }

    fun session(c: Context, apps: List<AppItem>, backAt: String, a: SessionActions): Pair<View, SessionHandle> {
        val (root, col) = c.screen()
        col.setPadding(c.dp(28), c.dp(28), c.dp(28), c.dp(28))
        val dial = CooldownDial(c)
        col.addView(dial, LinearLayout.LayoutParams(MATCH_PARENT, c.dp(280)))
        col.addView(c.label("back at $backAt", 20f, T.italic(c), T.INK2).apply { gravity = Gravity.CENTER; setPadding(0, c.dp(14), 0, 0) },
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        col.grow()
        for (app in apps) {
            val row = LinearLayout(c).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(0, c.dp(9), c.dp(28), c.dp(9))
            }
            if (app.icon != null) row.addView(c.appIcon(app.icon, false), LinearLayout.LayoutParams(c.dp(40), c.dp(40)).apply { rightMargin = c.dp(18) })
            row.addView(c.label(app.label, 38f, T.display(c), tracking = -0.01f))
            row.pressable(0.96f) { a.openApp(app.pkg) }
            col.addView(row, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        }
        return root to SessionHandle(dial)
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
