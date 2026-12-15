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

    @Test fun start() = paparazzi.snapshot(Screens.start(paparazzi.context, Screens.StartModel(true, apps, 12, 9 * 3_600_000L), Prefs.Layout.BOTH, {}, {}, {}))
    @Test fun startNoOwner() = paparazzi.snapshot(Screens.start(paparazzi.context, Screens.StartModel(false, apps, 0, 0), Prefs.Layout.BOTH, {}, {}, {}))
    @Test fun session() {
        val (v, h) = Screens.session(paparazzi.context, apps, Prefs.Layout.BOTH, "7:42 pm", noop)
        h.dial.setStatic(1f - 1_722_000f / Session.LENGTH_MS, 1_722_000, 0.7f)
        paparazzi.snapshot(v)
    }
    @Test fun sessionAnimated() {
        val (v, h) = Screens.session(paparazzi.context, apps, Prefs.Layout.BOTH, "7:42 pm", noop)
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 6000; interpolator = LinearInterpolator()
            addUpdateListener { h.update(1_722_000L - ((it.animatedValue as Float) * 6000).toLong()) }
            start()
        }
        paparazzi.gif(v, start = 0L, end = 6000L, fps = 20)
    }
    @Test fun sessionIcons() {
        val (v, h) = Screens.session(paparazzi.context, apps, Prefs.Layout.ICONS, "7:42 pm", noop)
        h.dial.setStatic(0.36f, 1_722_000, 0.7f); paparazzi.snapshot(v)
    }
    @Test fun sessionNames() {
        val (v, h) = Screens.session(paparazzi.context, apps, Prefs.Layout.NAMES, "7:42 pm", noop)
        h.dial.setStatic(0.36f, 1_722_000, 0.7f); paparazzi.snapshot(v)
    }
    @Test fun done() = paparazzi.snapshot(Screens.done(paparazzi.context, 13, 9 * 3_600_000L + 45 * 60_000L, {}, {}))
}
