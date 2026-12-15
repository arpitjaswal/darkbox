package com.basicphone.launcher

import android.animation.ValueAnimator
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Stand-in launcher icon: a coloured squircle with a white glyph. */
class FakeIcon(private val bg: Int, private val glyph: String) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(c: Canvas) {
        val b = bounds; val r = b.width() * 0.3f
        p.color = bg; c.drawRoundRect(RectF(b), r, r, p)
        p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.textSize = b.height() * 0.5f; p.typeface = Typeface.DEFAULT_BOLD
        c.drawText(glyph, b.exactCenterX(), b.exactCenterY() - (p.descent() + p.ascent()) / 2, p)
    }
    override fun setAlpha(a: Int) { p.alpha = a }
    override fun setColorFilter(cf: ColorFilter?) { p.colorFilter = cf }
    @Deprecated("") override fun getOpacity() = PixelFormat.TRANSLUCENT
    override fun getConstantState(): ConstantState = object : ConstantState() {
        override fun newDrawable() = FakeIcon(bg, glyph)
        override fun getChangingConfigurations() = 0
    }
}

/** ./gradlew recordPaparazziDebug → app/src/test/snapshots */
class ScreensTest {
    @Before fun still() { Motion.entry = false }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, theme = "android:Theme.Material.NoActionBar")

    private val apps by lazy { listOf(
        Screens.AppItem("d", "Phone", "Calls", FakeIcon(0xFF1E8E3E.toInt(), "✆")),
        Screens.AppItem("s", "Messages", "Texts", FakeIcon(0xFF1A73E8.toInt(), "✉")),
        Screens.AppItem("g", "Google Pay", "Payments", FakeIcon(0xFFEA4335.toInt(), "G")),
        Screens.AppItem("u", "Uber", "Rides", FakeIcon(0xFF202020.toInt(), "U")),
        Screens.AppItem("m", "Maps", "Directions", FakeIcon(0xFF34A853.toInt(), "M")),
    ) }
    private val noop = object : Screens.SessionActions { override fun openApp(pkg: String) {} }

    private val home by lazy { Screens.HomeModel(true, apps, Prefs.Exit.FRIEND, 12, 9 * 3_600_000L) }
    private fun sess(l: Prefs.Layout = Prefs.Layout.BOTH, e: Screens.ExitState = Screens.ExitState.Friend) =
        Screens.session(paparazzi.context, apps, l, "7:42 pm", e, noop).also { it.second.dial.setStatic(1f - 1_722_000f / Session.LENGTH_MS, 1_722_000, 0.7f) }

    @Test fun home() = paparazzi.snapshot(Screens.home(paparazzi.context, home, {}, {}, {}))
    @Test fun homeNoOwner() = paparazzi.snapshot(Screens.home(paparazzi.context, home.copy(owner = false, sessions = 0, exit = Prefs.Exit.NONE), {}, {}, {}))
    @Test fun homeMenu() {
        val r = Screens.home(paparazzi.context, home, {}, {}, {})
        r.addView(Screens.sheet(paparazzi.context, "Settings", listOf(Triple(Glyph.Kind.CHECK, "Change apps") {}, Triple(Glyph.Kind.LOCK, "Change how tight") {},
            Triple(Glyph.Kind.CLOSE, "Remove device owner") {}), {}, danger = 2))
        paparazzi.snapshot(r)
    }
    @Test fun setupWelcome() = paparazzi.snapshot(Screens.welcome(paparazzi.context) {})
    @Test fun setupApps() {
        val more = apps + listOf("Spotify" to 0xFF1DB954, "Calendar" to 0xFF4285F4, "Instagram" to 0xFFC13584, "Notes" to 0xFFF5B400)
            .map { (n, col) -> Screens.AppItem(n, n, "", FakeIcon(col.toInt(), n.take(1))) }
        paparazzi.snapshot(Screens.pickApps(paparazzi.context, 1, 3, more, mutableListOf("d", "s", "g", "u"), Prefs.Layout.BOTH, {}, {}, {}))
    }
    @Test fun setupExit() = paparazzi.snapshot(Screens.pickExit(paparazzi.context, 2, 3, Prefs.Exit.FRIEND, {}, {}, {}))
    @Test fun setupKey() = paparazzi.snapshot(Screens.friendKey(paparazzi.context, 3, 3, "482913", {}, {}, {}))
    @Test fun session() = paparazzi.snapshot(sess().first)
    @Test fun sessionKeypad() {
        val (v, _) = sess()
        v.addView(Screens.Keypad(paparazzi.context, { null }, { "Wrong key. 2 tries left." }, {}))
        paparazzi.snapshot(v)
    }
    @Test fun sessionCooldown() = paparazzi.snapshot(sess(Prefs.Layout.ICONS, Screens.ExitState.CoolWait(432_000)).first)
    @Test fun sessionNoExit() = paparazzi.snapshot(sess(Prefs.Layout.NAMES, Screens.ExitState.None).first)
    @Test fun sessionAnimated() {
        val (v, h) = Screens.session(paparazzi.context, apps, Prefs.Layout.BOTH, "7:42 pm", Screens.ExitState.Friend, noop)
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 6000; interpolator = LinearInterpolator()
            addUpdateListener { h.update(1_722_000L - ((it.animatedValue as Float) * 6000).toLong()) }
            start()
        }
        paparazzi.gif(v, start = 0L, end = 6000L, fps = 20)
    }
    @Test fun done() = paparazzi.snapshot(Screens.done(paparazzi.context, false, Session.LENGTH_MS, 13, 9 * 3_600_000L + 45 * 60_000L, {}, {}))
    @Test fun doneEarly() = paparazzi.snapshot(Screens.done(paparazzi.context, true, 23 * 60_000L, 12, 9 * 3_600_000L + 23 * 60_000L, {}, {}))
}

/** The README logo: the BoxMark on its own. */
class BrandTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, theme = "android:Theme.Material.NoActionBar")
    @Test fun logo() {
        val f = android.widget.FrameLayout(paparazzi.context)
        f.addView(BoxMark(paparazzi.context, glow = true), android.widget.FrameLayout.LayoutParams(720, 720, android.view.Gravity.CENTER))
        paparazzi.snapshot(f)
    }
}
