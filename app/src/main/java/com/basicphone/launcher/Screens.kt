package com.basicphone.launcher

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.progressindicator.CircularProgressIndicator
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.Position
import nl.dionsegijn.konfetti.core.emitter.Emitter
import nl.dionsegijn.konfetti.xml.KonfettiView
import java.util.concurrent.TimeUnit

/** Screens are plain functions of their data, so they can be rendered in tests. */
object Screens {
    data class AppItem(val pkg: String, val label: String, val role: String, val icon: Drawable?)

    fun duration(ms: Long): String {
        val m = ms / 60_000
        return if (m < 60) "${m}m" else if (m % 60 == 0L) "${m / 60}h" else "${m / 60}h ${m % 60}m"
    }
    fun clock(ms: Long): String { val s = (ms + 999) / 1000; return "%d:%02d".format(s / 60, s % 60) }

    private fun Context.heightDp() = resources.displayMetrics.heightPixels / resources.displayMetrics.density
    private fun Context.short() = heightDp() < 700 || resources.configuration.fontScale > 1.15f

    // ================================================================ HOME (light, never scrolls)
    data class HomeModel(val owner: Boolean, val apps: List<AppItem>, val exit: Prefs.Exit, val sessions: Int, val totalMs: Long)

    fun exitLine(e: Prefs.Exit) = when (e) {
        Prefs.Exit.NONE -> "No way out until it ends."
        Prefs.Exit.FRIEND -> "Only your friend's key ends it early."
        Prefs.Exit.COOLDOWN -> "Leaving early costs a 10-minute wait."
    }

    fun home(base: Context, m: HomeModel, onStart: () -> Unit, onApps: () -> Unit, onMenu: (View) -> Unit,
             onSetup: () -> Unit = {}, onAdb: () -> Unit = {}): FrameLayout {
        val c = base.themed(false)
        val (root, col, _) = c.screen(dark = false)
        val enter = mutableListOf<View>()

        val top = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(BoxMark(c), LinearLayout.LayoutParams(c.dp(30), c.dp(30)))
        top.addView(c.text("darkbox", TA.title).apply { letterSpacing = -0.03f; typeface = android.graphics.Typeface.create(typeface, 700, false); setPadding(c.dp(10), 0, 0, c.dp(2)) },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        lateinit var menu: MaterialButton
        menu = c.iconButton(R.drawable.ic_tune, "Settings") { onMenu(menu) }
        top.addView(menu)
        col.addView(top); enter += top
        col.grow()

        val hero = c.card(dark = false, padH = 22, padV = if (c.short()) 18 else 24)
        hero.body.addView(c.liveChip(if (m.owner) "Ready" else "Setup needed", false))
        hero.body.addView(c.text("45:00", TA.display).apply {
            textSize = if (c.short()) 72f else 92f; letterSpacing = -0.04f
            typeface = android.graphics.Typeface.create(typeface, 700, false); setPadding(0, c.dp(6), 0, c.dp(4))
        })
        hero.body.addView(c.text(exitLine(m.exit), TA.titleMedium))
        hero.body.addView(c.divider(false), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(0, c.dp(if (c.short()) 14 else 20), 0, c.dp(4)) })

        val box = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        val boxHead = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        boxHead.addView(c.text("${m.apps.size} ${if (m.apps.size == 1) "app" else "apps"} in the box", TA.label, TA.variant), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        boxHead.addView(c.textButton("Edit", R.drawable.ic_chevron_right) { onApps() }.apply { iconGravity = MaterialButton.ICON_GRAVITY_END })
        box.addView(boxHead)
        val icons = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
        val avail = c.resources.displayMetrics.widthPixels - c.dp(84)
        val tile = minOf(44, ((avail / Prefs.MAX_APPS - c.dp(8)) / c.resources.displayMetrics.density).toInt())
        m.apps.take(Prefs.MAX_APPS).forEach { a ->
            icons.addView(c.appTile(a.icon, tile, false, a.label) { onApps() }.apply { (layoutParams as LinearLayout.LayoutParams).rightMargin = c.dp(8) })
        }
        box.addView(icons)
        hero.body.addView(box)
        col.addView(hero, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)); enter += hero

        if (m.sessions > 0) {
            val stats = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, c.dp(12), 0, 0) }
            stats.addView(c.chip("${m.sessions} ${if (m.sessions == 1) "session" else "sessions"}", R.drawable.ic_check))
            stats.addView(c.chip(duration(m.totalMs), R.drawable.ic_schedule), LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { leftMargin = c.dp(8) })
            col.addView(stats, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)); enter += stats
        }
        col.grow()

        val bar: View = if (m.owner) c.slideToLock("Slide to lock for 45 min", onStart) else {
            val card = c.card(dark = false, padH = 18, padV = 16)
            card.body.addView(c.text("One-time setup", TA.titleMedium))
            card.body.addView(c.text("Darkbox needs one deep permission before it can lock anything. About 5 minutes, right on this phone.", TA.bodyMedium, TA.variant)
                .apply { setPadding(0, c.dp(6), 0, c.dp(12)); setLineSpacing(0f, 1.2f) })
            card.body.addView(c.primaryButton("Set it up", R.drawable.ic_arrow_forward, onSetup))
            card.body.addView(c.textButton("I have a computer", onClick = onAdb).apply {
                layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = c.dp(2) }
            })
            card
        }
        col.addView(bar); enter += bar
        staggerIn(enter)
        return root
    }

    // ================================================================ SETUP (light, one choice per screen)

    internal fun setupFrame(c: Context, step: Int, total: Int, title: String, subtitle: String, content: View,
                           primary: MaterialButton, onBack: (() -> Unit)?, extra: View? = null): View {
        val (root, col, _) = c.screen(dark = false)
        val enter = mutableListOf<View>()
        val top = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; minimumHeight = c.dp(48) }
        if (onBack != null) top.addView(c.iconButton(R.drawable.ic_arrow_back, "Back") { onBack() })
        top.addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
        if (total > 0) {
            val bar = com.google.android.material.progressindicator.LinearProgressIndicator(c).apply {
                max = total * 100; isIndeterminate = false; progress = step * 100; trackCornerRadius = c.dp(4); trackThickness = c.dp(6)
                // show where you are right away: no fill-up from zero each time a step opens
                addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> (v as android.widget.ProgressBar).progressDrawable?.jumpToCurrentState() }
            }
            top.addView(bar, LinearLayout.LayoutParams(c.dp(96), WRAP_CONTENT))
            top.addView(c.text("$step of $total", TA.labelSmall, TA.variant).apply { setPadding(c.dp(10), 0, 0, 0) })
        }
        col.addView(top); enter += top
        val head = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(2), c.dp(20), c.dp(2), c.dp(18)) }
        head.addView(c.text(title, TA.headline).apply { typeface = android.graphics.Typeface.create(typeface, 700, false); letterSpacing = -0.02f })
        head.addView(c.text(subtitle, TA.body, TA.variant).apply { setPadding(0, c.dp(10), 0, 0); setLineSpacing(0f, 1.2f) })
        col.addView(head); enter += head
        col.addView(content, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)); enter += content
        if (extra != null) { col.addView(extra); enter += extra }
        (primary.layoutParams as LinearLayout.LayoutParams).topMargin = c.dp(14)
        col.addView(primary); enter += primary
        staggerIn(enter)
        return root
    }

    fun welcome(base: Context, onNext: () -> Unit): View {
        val c = base.themed(false)
        val content = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
        content.addView(BoxMark(c, glow = true), LinearLayout.LayoutParams(MATCH_PARENT, c.dp(if (c.short()) 76 else 140)))
        content.gap(if (c.short()) 12 else 20)
        val list = c.card(dark = false, padH = 18, padV = 6)
        listOf(Triple(R.drawable.ic_schedule, "45 minutes, every time", "Long enough to matter. Short enough to say yes to."),
            Triple(R.drawable.ic_apps, "Only the apps you pick", "Calls, payments, rides. Up to six. No feeds."),
            Triple(R.drawable.ic_lock, "Nothing else, really", "Home, back, notifications and restart all lead back to the timer."))
            .forEachIndexed { i, (icon, h, body) ->
                if (i > 0) list.body.addView(c.divider(false))
                val row = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, c.dp(12), 0, c.dp(12)) }
                row.addView(ImageView(c).apply { setImageResource(icon); imageTintList = android.content.res.ColorStateList.valueOf(c.color(TA.primary)) },
                    LinearLayout.LayoutParams(c.dp(24), c.dp(24)))
                val t = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(16), 0, 0, 0) }
                t.addView(c.text(h, TA.titleMedium))
                if (!c.short()) t.addView(c.text(body, TA.bodyMedium, TA.variant).apply { setPadding(0, c.dp(3), 0, 0) })
                row.addView(t); list.body.addView(row)
            }
        content.addView(list, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        return setupFrame(c, 0, 0, "Put your phone\nin a box.", "Set it up once. After that, one slide locks you in.",
            content, c.primaryButton("Get started", R.drawable.ic_arrow_forward, onNext), null)
    }

    /** How the picker gets icons. Default: use the item's own drawable (tests); the app passes the async cache. */
    fun interface IconLoader { fun load(item: AppItem, into: ImageView) }
    private val ownIcon = IconLoader { a, iv -> iv.setImageDrawable(a.icon) }

    fun pickApps(base: Context, step: Int, total: Int, candidates: List<AppItem>, selected: MutableList<String>,
                 layout: Prefs.Layout, onLayout: (Prefs.Layout) -> Unit, onBack: () -> Unit, onNext: () -> Unit,
                 icons: IconLoader = ownIcon): View {
        val c = base.themed(false)
        val next = c.primaryButton("Continue", onClick = onNext)
        val count = c.chip("")
        fun refresh() { count.text = "${selected.size} of ${Prefs.MAX_APPS}"; next.isEnabled = selected.isNotEmpty() }

        val box = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        val head = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(c.dp(4), 0, 0, c.dp(6)) }
        head.addView(c.text("Suggested", TA.label, TA.variant), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)); head.addView(count)
        box.addView(head)
        val list = androidx.recyclerview.widget.RecyclerView(c).apply {
            layoutManager = androidx.recyclerview.widget.LinearLayoutManager(c)
            itemAnimator = null; setHasFixedSize(true); clipToPadding = false; setPadding(0, 0, 0, c.dp(8))
            isVerticalFadingEdgeEnabled = true; setFadingEdgeLength(c.dp(24)); overScrollMode = View.OVER_SCROLL_NEVER
            adapter = AppPickerAdapter(c, candidates, selected, icons) { ok -> if (!ok) count.shake(); refresh() }
        }
        box.addView(list, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        refresh()
        val show = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(0, c.dp(10), 0, 0) }
        show.addView(c.text("Inside the box, show", TA.label, TA.variant).apply { setPadding(c.dp(4), 0, 0, c.dp(6)) })
        show.addView(c.segmented(Prefs.Layout.entries.map { it to it.title }, layout, onLayout), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        return setupFrame(c, step, total, "What still works?", "Pick up to ${Prefs.MAX_APPS}. Tools, not feeds. Incoming calls always ring.",
            box, next, onBack, show)
    }

    /**
     * RecyclerView adapter for the picker: only visible rows exist, icons load lazily.
     * Rows are grouped into two rounded blocks ("Suggested" and "Everything else").
     */
    private class AppPickerAdapter(
        private val c: Context, items: List<AppItem>, private val selected: MutableList<String>,
        private val icons: IconLoader, private val changed: (Boolean) -> Unit,
    ) : androidx.recyclerview.widget.RecyclerView.Adapter<androidx.recyclerview.widget.RecyclerView.ViewHolder>() {
        private sealed class Row { class Header(val text: String) : Row(); class App(val item: AppItem, val first: Boolean, val last: Boolean) : Row() }
        private val rows: List<Row> = buildList {
            val sug = items.filter { it.role.isNotEmpty() }; val rest = items.filter { it.role.isEmpty() }
            sug.forEachIndexed { i, a -> add(Row.App(a, i == 0, i == sug.lastIndex)) }
            if (rest.isNotEmpty()) { add(Row.Header("Everything else")); rest.forEachIndexed { i, a -> add(Row.App(a, i == 0, i == rest.lastIndex)) } }
        }
        private val r = c.dp(22).toFloat()
        override fun getItemCount() = rows.size
        override fun getItemViewType(pos: Int) = if (rows[pos] is Row.Header) 0 else 1
        override fun getItemId(pos: Int) = pos.toLong()

        private class AppHolder(val root: FrameLayout, val tile: MaterialCardView, val label: TextView, val role: TextView,
                                val check: MaterialCheckBox, val divider: View) : androidx.recyclerview.widget.RecyclerView.ViewHolder(root)
        private class HeadHolder(val t: TextView) : androidx.recyclerview.widget.RecyclerView.ViewHolder(t)

        override fun onCreateViewHolder(parent: android.view.ViewGroup, type: Int): androidx.recyclerview.widget.RecyclerView.ViewHolder {
            if (type == 0) return HeadHolder(c.text("", TA.label, TA.variant).apply {
                setPadding(c.dp(4), c.dp(20), 0, c.dp(8)); layoutParams = android.view.ViewGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            })
            val root = FrameLayout(c).apply { layoutParams = android.view.ViewGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT) }
            val row = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(c.dp(14), c.dp(8), c.dp(14), c.dp(8)) }
            val tile = c.appTile(null, 38, false, "")
            row.addView(tile)
            val t = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(c.dp(14), 0, c.dp(8), 0) }
            val label = c.text("", TA.titleMedium).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
            val role = c.text("", TA.bodyMedium, TA.variant).apply { setPadding(0, c.dp(2), 0, 0) }
            t.addView(label); t.addView(role)
            row.addView(t, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            val check = MaterialCheckBox(c).apply { isClickable = false; isFocusable = false }
            row.addView(check)
            root.addView(row, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            val div = c.divider(false)
            root.addView(div, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM).apply { leftMargin = c.dp(66); rightMargin = c.dp(14) })
            return AppHolder(root, tile, label, role, check, div)
        }

        override fun onBindViewHolder(h: androidx.recyclerview.widget.RecyclerView.ViewHolder, pos: Int) {
            when (val row = rows[pos]) {
                is Row.Header -> (h as HeadHolder).t.text = row.text
                is Row.App -> {
                    h as AppHolder; val a = row.item
                    h.label.text = a.label; h.role.text = a.role; h.role.visibility = if (a.role.isEmpty()) View.GONE else View.VISIBLE
                    h.check.isChecked = a.pkg in selected; h.check.contentDescription = a.label
                    h.divider.visibility = if (row.last) View.GONE else View.VISIBLE
                    h.root.background = com.google.android.material.shape.MaterialShapeDrawable(
                        com.google.android.material.shape.ShapeAppearanceModel.builder()
                            .setTopLeftCornerSize(if (row.first) r else 0f).setTopRightCornerSize(if (row.first) r else 0f)
                            .setBottomLeftCornerSize(if (row.last) r else 0f).setBottomRightCornerSize(if (row.last) r else 0f).build()
                    ).apply { fillColor = android.content.res.ColorStateList.valueOf(0xB8FFFFFF.toInt()) }
                    icons.load(a, h.tile.image)
                    h.root.setOnClickListener {
                        val ok = when {
                            a.pkg in selected -> { selected.remove(a.pkg); true }
                            selected.size >= Prefs.MAX_APPS -> false
                            else -> { selected.add(a.pkg); true }
                        }
                        h.check.isChecked = a.pkg in selected
                        changed(ok)
                    }
                }
            }
        }
    }

    fun pickExit(base: Context, step: Int, total: Int, exit: Prefs.Exit, onPick: (Prefs.Exit) -> Unit, onBack: () -> Unit, onNext: () -> Unit): View {
        val c = base.themed(false)
        val content = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, c.dp(8)) }
        val cards = mutableListOf<MaterialCardView>()
        Prefs.Exit.entries.forEachIndexed { i, e ->
            // Material checkable card: the check icon and the accent stroke come from the library
            val card = c.card(dark = false, padH = 18, padV = 16).apply {
                isCheckable = true; isChecked = e == exit
                setStrokeColor(android.content.res.ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(c.color(TA.primary), 0x8CFFFFFF.toInt())))
                checkedIconTint = android.content.res.ColorStateList.valueOf(c.color(TA.primary))
                strokeWidth = c.dp(2)
            }
            cards += card
            val titleRow = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            titleRow.addView(c.text(e.title, TA.title))
            e.tag?.let { titleRow.addView(c.chip(it).apply { chipMinHeight = c.dp(26).toFloat(); textSize = 12f },
                LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { leftMargin = c.dp(10) }) }
            card.body.addView(titleRow)
            card.body.addView(c.text(e.body, TA.bodyMedium, TA.variant).apply { setPadding(0, c.dp(6), c.dp(28), 0); setLineSpacing(0f, 1.2f) })
            card.setOnClickListener { cards.forEachIndexed { j, k -> k.isChecked = j == i }; onPick(e) }
            content.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { if (i > 0) topMargin = c.dp(12) })
        }
        return setupFrame(c, step, total, "How tight?", "Decide now, while you're calm. You can't change it during a session.",
            c.scroller(content, 24), c.primaryButton("Continue", onClick = onNext), onBack)
    }

    fun friendKey(base: Context, step: Int, total: Int, key: String, onShare: () -> Unit, onBack: () -> Unit, onNext: () -> Unit): View {
        val c = base.themed(false)
        val content = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        val card = c.card(dark = false, padH = 22, padV = 22)
        card.body.addView(c.chip("Friend key", R.drawable.ic_key), LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        card.body.addView(c.text(key.chunked(3).joinToString(" "), TA.display).apply {
            typeface = android.graphics.Typeface.create(typeface, 700, false); letterSpacing = 0.02f; setPadding(0, c.dp(10), 0, 0)
        })
        card.body.addView(c.text("Darkbox only keeps a fingerprint of this key. Once you continue, it can't be shown again.", TA.bodyMedium, TA.variant)
            .apply { setPadding(0, c.dp(12), 0, 0); setLineSpacing(0f, 1.2f) })
        card.body.addView(c.tonalButton("Send it to a friend", R.drawable.ic_arrow_forward, onShare),
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = c.dp(14) })
        content.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        content.addView(c.text("Need out mid-session? Call them. They read you the key, you type it in. Three wrong tries lock the keypad for 5 minutes.",
            TA.bodyMedium, TA.variant).apply { setPadding(c.dp(4), c.dp(16), c.dp(4), 0); setLineSpacing(0f, 1.2f) })
        return setupFrame(c, step, total, "Give this to\nsomeone you trust.", "A friend, a partner, a parent. Not a note on your own phone.",
            content, c.primaryButton("I've shared it", onClick = onNext), onBack)
    }

    // ================================================================ SESSION (dark)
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
        private var wait: com.google.android.material.chip.Chip? = null
        fun set(s: ExitState) {
            if (s is ExitState.CoolWait && shown == ExitState.CoolWait::class.java) { wait?.text = "Exit opens in ${clock(s.ms)}"; return }
            if (shown == s.javaClass) return
            shown = s.javaClass; removeAllViews(); wait = null
            val c = context
            val center = LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER)
            fun row(vararg v: View) = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; v.forEach { addView(it) } }
            when (s) {
                ExitState.None -> addView(c.chip("No way out. Home, back and restart lead here.", R.drawable.ic_lock), center)
                ExitState.Friend -> addView(c.tonalButton("Use friend key", R.drawable.ic_key) { a.useKey() }, center)
                ExitState.CoolIdle -> addView(c.tonalButton("Start 10-min cool-down", R.drawable.ic_schedule) { a.requestExit() }, center)
                is ExitState.CoolWait -> addView(row(c.chip("Exit opens in ${clock(s.ms)}", R.drawable.ic_schedule).also { wait = it },
                    c.textButton("Stay in") { a.cancelExit() }), center)
                ExitState.CoolOpen -> addView(row(c.primaryButton("Leave now", R.drawable.ic_logout) { a.leaveNow() }.apply { layoutParams = LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT) },
                    c.textButton("Stay in") { a.cancelExit() }), center)
            }
        }
    }

    class SessionHandle(private val ring: CircularProgressIndicator, private val digits: TextView, private val quote: TextView,
                        val background: LiquidBackground, val exit: ExitBar) {
        private var last = -1
        fun update(leftMs: Long) {
            ring.setProgressCompat(((1f - leftMs.toFloat() / Session.LENGTH_MS) * 1000).toInt(), false)
            val t = clock(leftMs); if (digits.text.toString() != t) digits.text = t   // only relayout once a second
            val i = (leftMs / 20_000).toInt() % QUOTES.size
            if (i != last) {
                val first = last == -1; last = i
                quote.text = QUOTES[i]
                if (!first && Motion.entry) com.daimajia.androidanimations.library.YoYo.with(com.daimajia.androidanimations.library.Techniques.FadeIn).duration(600).playOn(quote)
            }
        }
    }

    fun session(base: Context, apps: List<AppItem>, layout: Prefs.Layout, backAt: String, exit: ExitState, a: SessionActions): Pair<FrameLayout, SessionHandle> {
        val c = base.themed(true)
        val (root, col, bg) = c.screen(dark = true)
        val enter = mutableListOf<View>()

        val top = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(c.liveChip("Locked in", dark = true))
        top.addView(View(c), LinearLayout.LayoutParams(0, 1, 1f))
        top.addView(c.text("back at $backAt", TA.label, TA.variant))
        col.addView(top); enter += top

        // countdown: Material circular progress indicator around the time
        val dm = c.resources.displayMetrics
        val dialPx = minOf((dm.widthPixels * 0.66f).toInt(), (dm.heightPixels * 0.30f).toInt())
        val dial = FrameLayout(c)
        val ring = CircularProgressIndicator(c).apply {
            isIndeterminate = false; max = 1000; indicatorSize = dialPx; trackThickness = c.dp(8); trackCornerRadius = c.dp(4)
            setIndicatorColor(0xFF8AB4FF.toInt()); trackColor = 0x1FFFFFFF
        }
        dial.addView(ring, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
        val center = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        val digits = c.text("45:00", TA.display).apply {
            textSize = (dialPx / dm.density) * 0.24f; typeface = android.graphics.Typeface.create(typeface, 700, false); letterSpacing = -0.03f
            fontFeatureSettings = "tnum"
        }
        center.addView(digits)
        center.addView(c.text("LEFT", TA.labelSmall, TA.variant).apply { letterSpacing = 0.2f; setPadding(0, c.dp(4), 0, 0) })
        dial.addView(center, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
        col.addView(dial, LinearLayout.LayoutParams(MATCH_PARENT, dialPx).apply { topMargin = c.dp(16) }); enter += dial
        val quote = c.text(QUOTES[0], TA.titleMedium, TA.variant).apply { gravity = Gravity.CENTER; setPadding(c.dp(12), c.dp(16), c.dp(12), c.dp(4)) }
        col.addView(quote, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)); enter += quote

        val list = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        list.addView(c.text("In the box", TA.label, TA.variant).apply { setPadding(c.dp(4), c.dp(12), 0, c.dp(12)) })
        when (layout) {
            Prefs.Layout.BOTH -> list.addView(stage(c, apps, 3, 64, true, a))
            Prefs.Layout.ICONS -> list.addView(stage(c, apps, 4, 64, false, a))
            Prefs.Layout.NAMES -> apps.forEachIndexed { i, app ->
                val row = c.card(dark = true, padH = 20, padV = 0)
                val inner = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; minimumHeight = c.dp(56) }
                inner.addView(c.text(app.label, TA.titleMedium), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                inner.addView(c.text(app.role, TA.labelSmall, TA.variant))
                row.body.addView(inner)
                row.elastic { a.openApp(app.pkg) }
                list.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { if (i > 0) topMargin = c.dp(8) })
            }
        }
        val sc = c.bottomScroll(list)
        col.addView(sc, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)); enter += sc

        val bar = ExitBar(c, a).apply { set(exit); minimumHeight = c.dp(52) }
        col.addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = c.dp(10) }); enter += bar
        staggerIn(enter)
        return root to SessionHandle(ring, digits, quote, bg, bar)
    }

    private fun stage(c: Context, apps: List<AppItem>, cols: Int, maxDp: Int, named: Boolean, a: SessionActions): View {
        val grid = GridLayout(c).apply { columnCount = cols }
        val avail = c.resources.displayMetrics.widthPixels - c.dp(40)
        val cell = avail / cols
        val size = minOf(c.dp(maxDp), cell - c.dp(22))
        val sizeDp = (size / c.resources.displayMetrics.density).toInt()
        for (app in apps) {
            val tile = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, c.dp(8), 0, c.dp(10)) }
            tile.addView(c.appTile(app.icon, sizeDp, true, app.label) { a.openApp(app.pkg) })
            if (named) tile.addView(c.text(app.label, TA.labelSmall, TA.variant).apply {
                maxLines = 1; gravity = Gravity.CENTER; setPadding(c.dp(4), c.dp(8), c.dp(4), 0); ellipsize = android.text.TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            grid.addView(tile, GridLayout.LayoutParams().apply { width = cell })
        }
        return FrameLayout(c).apply { addView(grid, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER_HORIZONTAL)) }
    }

    /**
     * Friend-key keypad: Material buttons in a grid, shown in a Material bottom sheet by the activity.
     * `check` gets the 6 digits and returns null when right, or the message to show.
     */
    class Keypad(base: Context, private val locked: () -> String?, private val check: (String) -> String?, private val onClose: () -> Unit) : LinearLayout(base.themed(true)) {
        private val digits = StringBuilder()
        private val dots = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER }
        private val msg = context.text("", TA.bodyMedium, TA.variant).apply { gravity = Gravity.CENTER }
        private val keys = mutableListOf<MaterialButton>()
        init {
            val c = context
            orientation = VERTICAL; setPadding(c.dp(22), c.dp(8), c.dp(22), c.dp(22))
            setBackgroundColor(0xFF1A1A20.toInt())
            val head = LinearLayout(c).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            head.addView(c.text("Friend key", TA.headlineSmall), LayoutParams(0, WRAP_CONTENT, 1f))
            head.addView(c.iconButton(R.drawable.ic_close, "Close") { onClose() })
            addView(head)
            addView(msg, LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = c.dp(6) })
            addView(dots, LayoutParams(MATCH_PARENT, c.dp(20)).apply { topMargin = c.dp(20); bottomMargin = c.dp(20) })
            val grid = GridLayout(c).apply { columnCount = 3 }
            val kw = (resources.displayMetrics.widthPixels - c.dp(44)) / 3
            for (l in listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "del")) {
                val cell = FrameLayout(c).apply { setPadding(c.dp(5), c.dp(2), c.dp(5), c.dp(2)) }
                if (l.isNotEmpty()) {
                    val key = if (l == "del") c.iconButton(R.drawable.ic_backspace, "Delete") { press(l) }.apply { minimumHeight = c.dp(60) }
                    else MaterialButton(c, null, R.attr.dbKeyButton).apply { text = l; setOnClickListener { press(l) } }
                    keys += key
                    cell.addView(key, FrameLayout.LayoutParams(MATCH_PARENT, c.dp(64)))
                }
                grid.addView(cell, GridLayout.LayoutParams().apply { width = kw })
            }
            addView(grid, LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { gravity = Gravity.CENTER_HORIZONTAL })
            refresh(null)
        }
        private fun refresh(error: String?) {
            val lock = locked()
            msg.text = lock ?: error ?: "Call your friend. They read you the 6 digits."
            msg.setTextColor(if (lock != null || error != null) 0xFFFF8A80.toInt() else context.color(TA.variant))
            keys.forEach { it.isEnabled = lock == null }
            dots.removeAllViews()
            for (i in 0 until 6) dots.addView(View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (i < digits.length) setColor(0xFFF5F5F7.toInt()) else setStroke(context.dp(1.5), 0x73F5F5F7)
                }
            }, LayoutParams(context.dp(14), context.dp(14)).apply { leftMargin = context.dp(7); rightMargin = context.dp(7) })
        }
        fun tick() { if (digits.isEmpty()) refresh(null) }
        private fun press(l: String) {
            if (locked() != null) return
            if (l == "del") { if (digits.isNotEmpty()) digits.setLength(digits.length - 1); refresh(null); return }
            if (digits.length >= 6) return
            digits.append(l); refresh(null)
            if (digits.length == 6) {
                val res = check(digits.toString())
                if (res != null) { digits.setLength(0); refresh(res); dots.shake() }
            }
        }
    }

    // ================================================================ DONE (light)
    fun done(base: Context, early: Boolean, spentMs: Long, sessions: Int, totalMs: Long, onAgain: () -> Unit, onClose: () -> Unit): View {
        val c = base.themed(false)
        val (root, col, _) = c.screen(dark = false)
        val enter = mutableListOf<View>()
        col.grow()
        val card = c.card(dark = false, padH = 24, padV = 26)
        card.body.addView(c.chip(if (early) "Ended early" else "Session complete", if (early) R.drawable.ic_schedule else R.drawable.ic_check), LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        card.body.addView(c.text(if (early) "Out early." else "Done.", TA.display).apply {
            typeface = android.graphics.Typeface.create(typeface, 700, false); setPadding(0, c.dp(14), 0, 0)
        })
        card.body.addView(c.text(if (early) "You stayed ${duration(spentMs)}. That still counts for something." else "45 minutes, all yours.", TA.title, TA.variant)
            .apply { setPadding(0, c.dp(6), 0, 0) })
        card.body.addView(c.divider(false), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(0, c.dp(22), 0, c.dp(18)) })
        val stats = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
        fun stat(value: String, label: String) = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            addView(c.text(value, TA.headline).apply { typeface = android.graphics.Typeface.create(typeface, 700, false) })
            addView(c.text(label, TA.labelSmall, TA.variant).apply { setPadding(0, c.dp(4), 0, 0) })
        }
        stats.addView(stat("$sessions", "Full sessions"), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        stats.addView(stat(duration(totalMs), "In the box"), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        card.body.addView(stats)
        col.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)); enter += card
        col.grow()
        val again = c.primaryButton("Another 45", onClick = onAgain)
        col.addView(again); enter += again
        val back = c.outlinedButton("Back to phone") { onClose() }
        col.addView(back, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = c.dp(8) }); enter += back
        staggerIn(enter)

        // Konfetti for a full session
        if (!early) {
            val konfetti = KonfettiView(c)
            root.addView(konfetti, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            if (Motion.entry) konfetti.post {
                konfetti.start(Party(speed = 0f, maxSpeed = 30f, damping = 0.9f, spread = 360,
                    colors = listOf(0x0066FF, 0x8A5CFF, 0xFF5FA2, 0xFFB86B, 0x4FE3D0),
                    emitter = Emitter(duration = 120, TimeUnit.MILLISECONDS).max(120), position = Position.Relative(0.5, 0.32)))
            }
        }
        return root
    }
}
