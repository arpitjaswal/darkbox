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
    fun clock(ms: Long): String { val s = (ms + 999) / 1000; return "%d:%02d".format(s / 60, s % 60) }

    private fun Context.heightDp() = resources.displayMetrics.heightPixels / resources.displayMetrics.density

    // ================================================================ HOME (light glass, never scrolls)
    data class HomeModel(val owner: Boolean, val apps: List<AppItem>, val exit: Prefs.Exit, val sessions: Int, val totalMs: Long)

    fun exitLine(e: Prefs.Exit) = when (e) {
        Prefs.Exit.NONE -> "No way out until it ends."
        Prefs.Exit.FRIEND -> "Only your friend's key ends it early."
        Prefs.Exit.COOLDOWN -> "Leaving early costs a 10-minute wait."
    }

    /** Returns the root FrameLayout so the activity can lay a sheet over it. */
    fun home(c: Context, m: HomeModel, onStart: () -> Unit, onApps: () -> Unit, onMenu: () -> Unit): FrameLayout {
        val (root, col, _) = c.screen(dark = false)
        val enter = mutableListOf<View>()
        val short = c.heightDp() < 700

        // header: mark + wordmark, settings
        val top = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(BoxMark(c), LinearLayout.LayoutParams(c.dp(30), c.dp(30)))
        top.addView(c.label("darkbox", 21f, T.bold(), tracking = -0.035f).apply { setPadding(c.dp(10), 0, 0, c.dp(2)) },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        top.addView(c.iconButton(Glyph.Kind.SLIDERS, false, 42, onMenu).apply { contentDescription = "Settings" })
        col.addView(top); enter += top
        col.grow()

        // hero
        val hero = c.glass(dark = false, padH = 22, padV = if (short) 18 else 24)
        val chip = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        chip.addView(PulseDot(c, if (m.owner) T.ACCENT else T.WARN), LinearLayout.LayoutParams(c.dp(14), c.dp(14)).apply { rightMargin = c.dp(6) })
        chip.addView(c.caps(if (m.owner) "Ready" else "Setup needed", if (m.owner) T.SECONDARY else T.WARN))
        hero.addView(chip)
        val big = if (short) 72f else 92f
        hero.addView(ChromaticText(c, "45:00", big, T.PRIMARY, dark = false, tracking = -0.045f),
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = c.dp(4) })
        hero.addView(c.label(exitLine(m.exit), 18f, T.semibold(), tracking = -0.01f))
        hero.addView(c.hairline(0x141A1A1A).apply { (layoutParams as LinearLayout.LayoutParams).setMargins(0, c.dp(if (short) 16 else 22), 0, c.dp(14)) })

        // what's in the box: tap to change
        val box = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; pressable(0.985f, onApps) }
        val boxHead = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        boxHead.addView(c.caps("${m.apps.size} ${if (m.apps.size == 1) "app" else "apps"} in the box", T.SECONDARY), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        boxHead.addView(c.label("Edit", 13f, T.semibold(), T.ACCENT))
        boxHead.addView(Glyph(c, Glyph.Kind.CHEVRON, T.ACCENT, 2f), LinearLayout.LayoutParams(c.dp(16), c.dp(16)))
        box.addView(boxHead)
        val icons = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, c.dp(12), 0, 0) }
        val avail = c.resources.displayMetrics.widthPixels - c.dp(84)
        val tile = minOf(44, ((avail / Prefs.MAX_APPS - c.dp(8)) / c.resources.displayMetrics.density).toInt())
        m.apps.take(Prefs.MAX_APPS).forEach { a ->
            icons.addView(c.appTile(a.icon, tile, false).apply {
                contentDescription = a.label
                (layoutParams as LinearLayout.LayoutParams).rightMargin = c.dp(8)
            })
        }
        box.addView(icons)
        hero.addView(box)
        col.addView(hero, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)); enter += hero

        if (m.sessions > 0) {
            val stats = c.label("${m.sessions} ${if (m.sessions == 1) "session" else "sessions"} · ${duration(m.totalMs)} in the box",
                13f, T.medium(), T.SECONDARY).apply { gravity = Gravity.CENTER; setPadding(0, c.dp(14), 0, 0) }
            col.addView(stats, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)); enter += stats
        }
        col.grow()

        // action
        val bar: View = if (m.owner) SlideToConfirm(c, "Slide to lock for 45 min", onStart) else {
            val card = c.glass(dark = false, padH = 18, padV = 16)
            card.addView(c.label("One-time setup", 16f, T.semibold()))
            card.addView(c.label("Darkbox has to be device owner before it can lock anything. Run once from a computer:",
                14f, T.regular(), T.SECONDARY).apply { setPadding(0, c.dp(6), 0, c.dp(10)); setLineSpacing(0f, 1.3f) })
            card.addView(c.label("adb shell dpm set-device-owner ${c.packageName}/.AdminReceiver", 12f, android.graphics.Typeface.MONOSPACE).apply {
                setTextIsSelectable(true); setPadding(c.dp(12), c.dp(10), c.dp(12), c.dp(10)); background = rounded(0x0F1A1A1A, c.dp(10).toFloat())
            })
            card
        }
        col.addView(bar); enter += bar
        staggerIn(enter)
        return root
    }

    /** Bottom sheet over any screen. Tapping outside closes it. */
    fun sheet(c: Context, title: String, rows: List<Triple<Glyph.Kind, String, () -> Unit>>, onDismiss: () -> Unit, danger: Int = -1): View {
        val scrim = FrameLayout(c).apply { setBackgroundColor(0x401A1A1A); setOnClickListener { onDismiss() } }
        val card = c.glass(dark = false, padH = 8, padV = 10, radius = 28f).apply {
            background = GlassDrawable(c, false, 28f, tint = 0xEBFFFFFF.toInt()); isClickable = true
        }
        card.addView(c.caps(title, T.SECONDARY).apply { setPadding(c.dp(16), c.dp(8), 0, c.dp(6)) })
        rows.forEachIndexed { i, (kind, text, act) ->
            val color = if (i == danger) 0xFFD93025.toInt() else T.PRIMARY
            val row = LinearLayout(c).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(c.dp(16), 0, c.dp(16), 0)
                pressable(0.98f, act)
            }
            row.addView(Glyph(c, kind, color, 2f), LinearLayout.LayoutParams(c.dp(22), c.dp(22)).apply { rightMargin = c.dp(14) })
            row.addView(c.label(text, 16f, T.medium(), color))
            card.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, c.dp(54)))
        }
        val wrap = FrameLayout(c).apply { setPadding(c.dp(12), 0, c.dp(12), c.dp(12)); fitSystemBars() }
        wrap.addView(card, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
        scrim.addView(wrap, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        if (Motion.entry) { card.translationY = c.dp(40).toFloat(); card.alpha = 0f; card.animate().translationY(0f).alpha(1f).setDuration(420).setInterpolator(SPRING).start() }
        return scrim
    }

    // ================================================================ SETUP (light glass, one choice per screen)

    /** Shared frame: back + progress, big title, content (fills), action at the bottom. */
    private fun setupFrame(c: Context, step: Int, total: Int, title: String, subtitle: String, content: View,
                           primary: TextView, onBack: (() -> Unit)?, extra: View? = null): View {
        val (root, col, _) = c.screen(dark = false)
        val enter = mutableListOf<View>()
        val top = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; minimumHeight = c.dp(42) }
        if (onBack != null) top.addView(c.iconButton(Glyph.Kind.BACK, false, 42, onBack).apply { contentDescription = "Back" })
        top.addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
        if (total > 0) {
            val dots = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            for (i in 1..total) dots.addView(View(c).apply { background = rounded(if (i <= step) T.ACCENT else 0x261A1A1A, 999f) },
                LinearLayout.LayoutParams(c.dp(if (i == step) 22 else 8), c.dp(8)).apply { leftMargin = c.dp(6) })
            top.addView(dots)
        }
        col.addView(top); enter += top
        val head = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(2), c.dp(22), c.dp(2), c.dp(18)) }
        head.addView(c.label(title, 30f, T.bold(), tracking = -0.03f).apply { setLineSpacing(0f, 1.05f) })
        head.addView(c.label(subtitle, 16f, T.regular(), T.SECONDARY).apply { setPadding(0, c.dp(10), 0, 0); setLineSpacing(0f, 1.35f) })
        col.addView(head); enter += head
        col.addView(content, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)); enter += content
        if (extra != null) { col.addView(extra); enter += extra }
        val lp = primary.layoutParams as LinearLayout.LayoutParams; lp.topMargin = c.dp(14)
        col.addView(primary, lp); enter += primary
        staggerIn(enter)
        return root
    }

    fun welcome(c: Context, onNext: () -> Unit): View {
        val content = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
        val short = c.heightDp() < 700 || c.resources.configuration.fontScale > 1.15f
        content.addView(BoxMark(c, glow = true), LinearLayout.LayoutParams(MATCH_PARENT, c.dp(if (short) 76 else 140)))
        content.gap(if (short) 12 else 20)
        val list = c.glass(dark = false, padH = 18, padV = 6)
        listOf(Glyph.Kind.CLOCK to "45 minutes, every time" to "Long enough to matter. Short enough to say yes to.",
            Glyph.Kind.CHECK to "Only the apps you pick" to "Calls, payments, rides. Up to six. No feeds.",
            Glyph.Kind.LOCK to "Nothing else, really" to "Home, back, notifications and restart all lead back to the timer.")
            .forEachIndexed { i, (h, body) ->
                if (i > 0) list.addView(c.hairline(0x141A1A1A, 46))
                val row = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = if (short) Gravity.CENTER_VERTICAL else Gravity.TOP; setPadding(0, c.dp(12), 0, c.dp(12)) }
                val ic = FrameLayout(c).apply { background = rounded(0x140066FF, 999f) }
                ic.addView(Glyph(c, h.first, T.ACCENT, 2f), FrameLayout.LayoutParams(c.dp(18), c.dp(18), Gravity.CENTER))
                row.addView(ic, LinearLayout.LayoutParams(c.dp(32), c.dp(32)))
                val t = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(14), c.dp(1), 0, 0) }
                t.addView(c.label(h.second, 16f, T.semibold()))
                if (!short) t.addView(c.label(body, 14f, T.regular(), T.SECONDARY).apply { setPadding(0, c.dp(3), 0, 0); setLineSpacing(0f, 1.3f) })
                row.addView(t); list.addView(row)
            }
        content.addView(list, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        return setupFrame(c, 0, 0, "Put your phone\nin a box.", "Set it up once. After that, one slide locks you in.",
            content, c.primaryButton("Get started", onNext), null)
    }

    fun pickApps(c: Context, step: Int, total: Int, candidates: List<AppItem>, selected: MutableList<String>,
                 layout: Prefs.Layout, onLayout: (Prefs.Layout) -> Unit, onBack: () -> Unit, onNext: () -> Unit): View {
        val next = c.primaryButton("Continue", onNext)
        val count = c.tag("", T.ACCENT, 0x140066FF)
        fun refresh() {
            count.text = "${selected.size} of ${Prefs.MAX_APPS}"
            next.isEnabled = selected.isNotEmpty(); next.alpha = if (selected.isEmpty()) 0.4f else 1f
        }
        val list = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, c.dp(8)) }
        val head = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(c.dp(4), 0, 0, c.dp(10)) }
        head.addView(c.caps("Suggested", T.SECONDARY), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)); head.addView(count)
        list.addView(head)
        val sug = candidates.filter { it.role.isNotEmpty() }; val rest = candidates.filter { it.role.isEmpty() }
        fun group(items: List<AppItem>) {
            if (items.isEmpty()) return
            val card = c.glass(dark = false, padH = 14, padV = 2)
            items.forEachIndexed { i, a ->
                if (i > 0) card.addView(c.hairline(0x121A1A1A, 52))
                val row = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, c.dp(9), 0, c.dp(9)) }
                row.addView(c.appTile(a.icon, 38, false))
                val t = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(14), 0, c.dp(8), 0) }
                t.addView(c.label(a.label, 16f, T.semibold()).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                if (a.role.isNotEmpty()) t.addView(c.label(a.role, 13f, T.regular(), T.SECONDARY).apply { setPadding(0, c.dp(2), 0, 0) })
                row.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                val mark = CheckMark(c, a.pkg in selected)
                row.addView(mark, LinearLayout.LayoutParams(c.dp(24), c.dp(24)))
                row.pressable(0.99f) {
                    if (a.pkg in selected) { selected.remove(a.pkg); mark.on = false }
                    else if (selected.size >= Prefs.MAX_APPS) { count.shake() }
                    else { selected.add(a.pkg); mark.on = true }
                    refresh()
                }
                card.addView(row)
            }
            list.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        group(sug)
        if (rest.isNotEmpty()) {
            list.addView(c.caps("Everything else", T.SECONDARY).apply { setPadding(c.dp(4), c.dp(22), 0, c.dp(10)) })
            group(rest)
        }
        refresh()
        val show = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(0, c.dp(10), 0, 0) }
        show.addView(c.caps("Inside the box, show", T.SECONDARY).apply { setPadding(c.dp(4), 0, 0, c.dp(8)) })
        show.addView(Segmented(c, Prefs.Layout.entries.map { it to it.title }, layout, onLayout))
        return setupFrame(c, step, total, "What still works?", "Pick up to ${Prefs.MAX_APPS}. Tools, not feeds. Incoming calls always ring.",
            c.scroller(list, 24), next, onBack, show)
    }

    fun pickExit(c: Context, step: Int, total: Int, exit: Prefs.Exit, onPick: (Prefs.Exit) -> Unit, onBack: () -> Unit, onNext: () -> Unit): View {
        val content = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        val marks = mutableListOf<CheckMark>(); val rings = mutableListOf<android.graphics.drawable.GradientDrawable>()
        Prefs.Exit.entries.forEachIndexed { i, e ->
            val frame = FrameLayout(c)
            val card = c.glass(dark = false, padH = 18, padV = 16)
            val row = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
            val t = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
            val titleRow = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            titleRow.addView(c.label(e.title, 18f, T.semibold(), tracking = -0.01f))
            e.tag?.let { titleRow.addView(c.tag(it, if (e == Prefs.Exit.FRIEND) T.ACCENT else T.SECONDARY, if (e == Prefs.Exit.FRIEND) 0x140066FF else 0x121A1A1A),
                LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { leftMargin = c.dp(8) }) }
            t.addView(titleRow)
            t.addView(c.label(e.body, 14f, T.regular(), T.SECONDARY).apply { setPadding(0, c.dp(6), 0, 0); setLineSpacing(0f, 1.3f) })
            row.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            val mark = CheckMark(c, e == exit); marks += mark
            row.addView(mark, LinearLayout.LayoutParams(c.dp(24), c.dp(24)).apply { leftMargin = c.dp(12) })
            card.addView(row)
            frame.addView(card, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            val ring = rounded(0, c.dp(22).toFloat(), T.ACCENT, c.dp(2)).apply { alpha = if (e == exit) 255 else 0 }
            card.foreground = ring; rings += ring
            frame.pressable(0.985f) {
                marks.forEachIndexed { j, m -> m.on = j == i }
                rings.forEachIndexed { j, r -> r.alpha = if (j == i) 255 else 0 }
                onPick(e)
            }
            content.addView(frame, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { if (i > 0) topMargin = c.dp(12) })
        }
        content.setPadding(0, 0, 0, c.dp(8))
        return setupFrame(c, step, total, "How tight?", "Decide now, while you're calm. You can't change it during a session.",
            c.scroller(content, 24), c.primaryButton("Continue", onNext), onBack)
    }

    fun friendKey(c: Context, step: Int, total: Int, key: String, onShare: () -> Unit, onBack: () -> Unit, onNext: () -> Unit): View {
        val content = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        val card = c.glass(dark = false, padH = 22, padV = 22)
        card.addView(c.caps("Friend key", T.SECONDARY))
        card.addView(ChromaticText(c, key.chunked(3).joinToString(" "), 52f, T.PRIMARY, dark = false, tracking = 0.02f),
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = c.dp(8) })
        card.addView(c.label("Darkbox only keeps a fingerprint of this key. Once you continue, it can't be shown again.",
            14f, T.regular(), T.SECONDARY).apply { setPadding(0, c.dp(12), 0, 0); setLineSpacing(0f, 1.3f) })
        content.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        content.gap(14)
        val share = FrameLayout(c)
        share.addView(c.pillButton(Glyph.Kind.ARROW, "Send it to a friend", false, onClick = onShare), FrameLayout.LayoutParams(WRAP_CONTENT, c.dp(48), Gravity.CENTER_HORIZONTAL))
        content.addView(share, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        content.gap(14)
        content.addView(c.label("Need out mid-session? Call them. They read you the key, you type it in. Three wrong tries lock the keypad for 5 minutes.",
            14f, T.regular(), T.MUTED).apply { setLineSpacing(0f, 1.3f); setPadding(c.dp(4), 0, c.dp(4), 0) })
        return setupFrame(c, step, total, "Give this to\nsomeone you trust.", "A friend, a partner, a parent. Not a note on your own phone.",
            content, c.primaryButton("I've shared it", onNext), onBack)
    }

    // ================================================================ SESSION (dark glass)
    interface SessionActions {
        fun openApp(pkg: String)
        fun useKey() {}
        fun requestExit() {}
        fun cancelExit() {}
        fun leaveNow() {}
    }

    sealed class ExitState {
        object None : ExitState()
        object Friend : ExitState()
        object CoolIdle : ExitState()
        data class CoolWait(val ms: Long) : ExitState()
        object CoolOpen : ExitState()
    }

    val QUOTES = listOf(
        "Boredom is where ideas start.",
        "Nothing out there needs you right now.",
        "Look up. Notice something.",
        "The feed will still be there later.",
        "The urge passes. It always does.",
    )

    /** The bottom line of the box: the only way out, if you chose one. */
    class ExitBar(c: Context, private val a: SessionActions) : FrameLayout(c) {
        private var shown: Class<*>? = null
        private var waitText: TextView? = null
        fun set(s: ExitState) {
            if (s is ExitState.CoolWait && shown == ExitState.CoolWait::class.java) { waitText?.text = "Exit opens in ${clock(s.ms)}"; return }
            if (shown == s.javaClass) return
            shown = s.javaClass; removeAllViews(); waitText = null
            val c = context
            val center = LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER)
            when (s) {
                ExitState.None -> addView(LinearLayout(c).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    addView(Glyph(c, Glyph.Kind.LOCK, T.ON_DARK3, 1.8f), LinearLayout.LayoutParams(c.dp(16), c.dp(16)).apply { rightMargin = c.dp(6) })
                    addView(c.label("No way out. Home, back and restart lead here.", 12f, T.medium(), T.ON_DARK3))
                }, center)
                ExitState.Friend -> addView(c.pillButton(Glyph.Kind.KEY, "Use friend key", true) { a.useKey() }, center)
                ExitState.CoolIdle -> addView(c.pillButton(Glyph.Kind.CLOCK, "Start 10-min cool-down", true) { a.requestExit() }, center)
                is ExitState.CoolWait -> addView(LinearLayout(c).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    addView(c.pillButton(Glyph.Kind.CLOCK, "", true) {}.also { p ->
                        p.isClickable = false; val t = p.getChildAt(1) as TextView; t.text = "Exit opens in ${clock(s.ms)}"; waitText = t
                    })
                    addView(c.label("Stay in", 15f, T.semibold(), T.ON_DARK2).apply { setPadding(c.dp(18), c.dp(12), c.dp(8), c.dp(12)); pressable { a.cancelExit() } })
                }, center)
                ExitState.CoolOpen -> addView(LinearLayout(c).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    addView(c.pillButton(Glyph.Kind.ARROW, "Leave now", true, solid = true) { a.leaveNow() })
                    addView(c.label("Stay in", 15f, T.semibold(), T.ON_DARK2).apply { setPadding(c.dp(18), c.dp(12), c.dp(8), c.dp(12)); pressable { a.cancelExit() } })
                }, center)
            }
        }
    }

    class SessionHandle(val dial: CooldownDial, private val quote: TextView, val background: LiquidBackground, val exit: ExitBar) {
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

    fun session(c: Context, apps: List<AppItem>, layout: Prefs.Layout, backAt: String, exit: ExitState, a: SessionActions): Pair<FrameLayout, SessionHandle> {
        val (root, col, bg) = c.screen(dark = true)
        val enter = mutableListOf<View>()

        val top = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(c.liveChip("Locked in", dark = true), LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        top.addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
        top.addView(c.label("back at $backAt", 13f, T.medium(), T.ON_DARK3))
        col.addView(top); enter += top

        val dm = c.resources.displayMetrics
        val dialPx = minOf((dm.widthPixels * 0.68f).toInt(), (dm.heightPixels * 0.30f).toInt())
        val dial = CooldownDial(c)
        col.addView(dial, LinearLayout.LayoutParams(MATCH_PARENT, dialPx).apply { topMargin = c.dp(14) }); enter += dial
        val quote = c.label(QUOTES[0], 16f, T.medium(), T.ON_DARK2).apply { gravity = Gravity.CENTER; setPadding(c.dp(12), c.dp(14), c.dp(12), c.dp(4)) }
        col.addView(quote, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)); enter += quote

        val list = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        list.addView(c.caps("In the box", T.ON_DARK3).apply { setPadding(c.dp(4), c.dp(12), 0, c.dp(12)) })
        when (layout) {
            Prefs.Layout.BOTH -> list.addView(stage(c, apps, 3, 64, true, a))
            Prefs.Layout.ICONS -> list.addView(stage(c, apps, 4, 64, false, a))
            Prefs.Layout.NAMES -> apps.forEachIndexed { i, app ->
                val row = LinearLayout(c).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GlassDrawable(c, true, 18f); glassShadow(6f); setPadding(c.dp(20), 0, c.dp(18), 0)
                    pressable(0.985f) { a.openApp(app.pkg) }
                }
                row.addView(c.label(app.label, 18f, T.semibold(), T.ON_DARK), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                row.addView(c.label(app.role, 13f, T.medium(), T.ON_DARK3))
                list.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, c.dp(56)).apply { if (i > 0) topMargin = c.dp(8) })
            }
        }
        val sc = c.bottomScroll(list)
        col.addView(sc, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)); enter += sc

        val bar = ExitBar(c, a).apply { set(exit); minimumHeight = c.dp(48) }
        col.addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = c.dp(12) }); enter += bar
        staggerIn(enter)
        return root to SessionHandle(dial, quote, bg, bar)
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

    /**
     * Friend-key keypad, drawn by the app (no system keyboard inside the box).
     * `check` gets the 6 digits and returns null when right, or the message to show.
     * `locked` returns a message while the keypad is locked out, else null.
     */
    class Keypad(c: Context, private val locked: () -> String?, private val check: (String) -> String?, private val onClose: () -> Unit) : FrameLayout(c) {
        private val digits = StringBuilder()
        private val dots = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        private val msg = c.label("", 14f, T.medium(), T.ON_DARK2).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.25f) }
        private val keys = mutableListOf<View>()
        init {
            setBackgroundColor(0xB3111114.toInt()); isClickable = true
            val card = c.glass(dark = true, padH = 22, padV = 22, radius = 30f)
            val head = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            head.addView(c.label("Friend key", 22f, T.bold(), T.ON_DARK, -0.02f), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            head.addView(c.iconButton(Glyph.Kind.CLOSE, true, 38) { onClose() }.apply { contentDescription = "Close" })
            card.addView(head)
            card.addView(msg, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = c.dp(10) })
            card.addView(dots, LinearLayout.LayoutParams(MATCH_PARENT, c.dp(20)).apply { topMargin = c.dp(20); bottomMargin = c.dp(20) })
            val grid = GridLayout(c).apply { columnCount = 3 }
            val labels = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "del")
            val kw = (resources.displayMetrics.widthPixels - c.dp(24 + 44)) / 3
            for (l in labels) {
                val cell = FrameLayout(c).apply { setPadding(c.dp(5), c.dp(5), c.dp(5), c.dp(5)) }
                if (l.isNotEmpty()) {
                    val key = FrameLayout(c).apply {
                        if (l != "del") background = GlassDrawable(c, true, 999f)
                        contentDescription = if (l == "del") "Delete" else l
                        pressable(0.92f) { press(l) }
                    }
                    if (l == "del") key.addView(Glyph(c, Glyph.Kind.DEL, T.ON_DARK2, 1.8f), LayoutParams(c.dp(26), c.dp(26), Gravity.CENTER))
                    else key.addView(c.label(l, 26f, T.medium(), T.ON_DARK).apply { gravity = Gravity.CENTER }, LayoutParams(MATCH_PARENT, MATCH_PARENT))
                    keys += key
                    cell.addView(key, LayoutParams(MATCH_PARENT, c.dp(58)))
                }
                grid.addView(cell, GridLayout.LayoutParams().apply { width = kw })
            }
            card.addView(FrameLayout(c).apply { addView(grid, LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER_HORIZONTAL)) })
            val wrap = FrameLayout(c).apply { setPadding(c.dp(12), 0, c.dp(12), c.dp(12)); fitSystemBars() }
            wrap.addView(card, LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
            addView(wrap, LayoutParams(MATCH_PARENT, MATCH_PARENT))
            refresh(null)
            if (Motion.entry) { card.translationY = c.dp(60).toFloat(); card.alpha = 0f; card.animate().translationY(0f).alpha(1f).setDuration(480).setInterpolator(SPRING).start() }
        }
        private fun refresh(error: String?) {
            val lock = locked()
            msg.text = lock ?: error ?: "Call your friend. They read you the 6 digits."
            msg.setTextColor(if (lock != null || error != null) 0xFFFF8A80.toInt() else T.ON_DARK2)
            keys.forEach { it.isEnabled = lock == null; it.alpha = if (lock == null) 1f else 0.35f }
            dots.removeAllViews()
            for (i in 0 until 6) dots.addView(View(context).apply {
                background = if (i < digits.length) oval(T.ON_DARK) else rounded(0, 999f, T.ON_DARK3, context.dp(1.5))
            }, LinearLayout.LayoutParams(context.dp(14), context.dp(14)).apply { leftMargin = context.dp(7); rightMargin = context.dp(7) })
        }
        fun tick() { if (digits.isEmpty()) refresh(null) }
        private fun press(l: String) {
            if (locked() != null) return
            if (l == "del") { if (digits.isNotEmpty()) digits.setLength(digits.length - 1); refresh(null); return }
            if (digits.length >= 6) return
            digits.append(l); refresh(null)
            if (digits.length == 6) {
                val res = check(digits.toString())
                if (res != null) { digits.setLength(0); dots.shake(); refresh(res) }
            }
        }
    }

    // ================================================================ DONE (light glass)
    fun done(c: Context, early: Boolean, spentMs: Long, sessions: Int, totalMs: Long, onAgain: () -> Unit, onClose: () -> Unit): View {
        val (root, col, _) = c.screen(dark = false)
        val enter = mutableListOf<View>()
        col.grow()
        val card = c.glass(dark = false, padH = 24, padV = 26)
        val badge = FrameLayout(c).apply { background = rounded(if (early) T.SECONDARY else T.ACCENT, 999f) }
        badge.addView(Glyph(c, if (early) Glyph.Kind.CLOCK else Glyph.Kind.CHECK, T.NEUTRAL, 3f), FrameLayout.LayoutParams(c.dp(30), c.dp(30), Gravity.CENTER))
        card.addView(badge, LinearLayout.LayoutParams(c.dp(56), c.dp(56)))
        card.addView(ChromaticText(c, if (early) "Out early." else "Done.", 52f, T.PRIMARY, dark = false), LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = c.dp(18) })
        card.addView(c.label(if (early) "You stayed ${duration(spentMs)}. That still counts for something." else "45 minutes, all yours.",
            18f, T.medium(), T.SECONDARY).apply { setPadding(0, c.dp(4), 0, 0); setLineSpacing(0f, 1.3f) })
        card.addView(c.hairline(0x141A1A1A).apply { (layoutParams as LinearLayout.LayoutParams).setMargins(0, c.dp(22), 0, c.dp(18)) })
        val stats = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
        fun stat(value: String, label: String) = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            addView(c.label(value, 26f, T.bold(), tracking = -0.02f))
            addView(c.caps(label, T.SECONDARY).apply { setPadding(0, c.dp(6), 0, 0) })
        }
        stats.addView(stat("$sessions", "Full sessions"), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        stats.addView(stat(duration(totalMs), "In the box"), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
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
