package com.basicphone.launcher

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Worst case: a short 360×640 dp phone with the system font at 130%, plus 7 allowed apps. */
class SmallScreenTest {
    @Before fun still() { Motion.entry = false }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.NEXUS_5.copy(fontScale = 1.3f), theme = "Theme.Darkbox")
    private val apps by lazy {
        listOf("Phone" to 0xFF1E8E3E, "Messages" to 0xFF1A73E8, "Google Pay" to 0xFFEA4335, "PhonePe" to 0xFF5F259F,
            "Uber" to 0xFF202020, "Rapido" to 0xFFF9C935, "Maps" to 0xFF34A853)
            .map { (n, col) -> Screens.AppItem(n, n, "Essential", FakeIcon(col.toInt(), n.take(1))) }
    }
    private val noop = object : Screens.SessionActions { override fun openApp(pkg: String) {} }
    private fun shot(l: Prefs.Layout) {
        val (v, h) = Screens.session(paparazzi.context, apps.take(6), l, "7:42 pm", Screens.ExitState.CoolIdle, noop)
        h.update(1_722_000)
        paparazzi.snapshot(v)
    }
    @Test fun both() = shot(Prefs.Layout.BOTH)
    @Test fun icons() = shot(Prefs.Layout.ICONS)
    @Test fun names() = shot(Prefs.Layout.NAMES)
    @Test fun home() = paparazzi.snapshot(Screens.home(paparazzi.context, Screens.HomeModel(true, apps.take(6), Prefs.Exit.COOLDOWN, 3, 135 * 60_000L), {}, {}, {}))
    @Test fun homeNoOwner() = paparazzi.snapshot(Screens.home(paparazzi.context, Screens.HomeModel(false, apps.take(6), Prefs.Exit.FRIEND, 0, 0), {}, {}, {}))
    @Test fun setupExit() = paparazzi.snapshot(Screens.pickExit(paparazzi.context, 2, 3, Prefs.Exit.COOLDOWN, {}, {}, {}))
    @Test fun welcome() = paparazzi.snapshot(Screens.welcome(paparazzi.context) {})
    @Test fun keypad() {
        val (v, h) = Screens.session(paparazzi.context, apps.take(6), Prefs.Layout.BOTH, "7:42 pm", Screens.ExitState.Friend, noop)
        h.update(1_722_000)
        v.addView(Screens.Keypad(paparazzi.context, { null }, { null }, {}), android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.BOTTOM)); paparazzi.snapshot(v)
    }
}
