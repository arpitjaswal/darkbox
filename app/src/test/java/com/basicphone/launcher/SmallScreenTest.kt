package com.basicphone.launcher

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Worst case: a short 360×640 dp phone with the system font at 130%, plus 7 allowed apps. */
class SmallScreenTest {
    @Before fun still() { Motion.entry = false }
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.NEXUS_5.copy(fontScale = 1.3f), theme = "android:Theme.Material.NoActionBar")
    private val apps by lazy {
        listOf("Phone" to 0xFF1E8E3E, "Messages" to 0xFF1A73E8, "Google Pay" to 0xFFEA4335, "PhonePe" to 0xFF5F259F,
            "Uber" to 0xFF202020, "Rapido" to 0xFFF9C935, "Maps" to 0xFF34A853)
            .map { (n, col) -> Screens.AppItem(n, n, "Essential", FakeIcon(col.toInt(), n.take(1))) }
    }
    private val noop = object : Screens.SessionActions { override fun openApp(pkg: String) {} }
    private fun shot(l: Prefs.Layout) {
        val (v, h) = Screens.session(paparazzi.context, apps, l, "7:42 pm", noop)
        h.dial.setStatic(0.36f, 1_722_000, 0.7f)
        paparazzi.snapshot(v)
    }
    @Test fun both() = shot(Prefs.Layout.BOTH)
    @Test fun icons() = shot(Prefs.Layout.ICONS)
    @Test fun names() = shot(Prefs.Layout.NAMES)
    @Test fun start() = paparazzi.snapshot(Screens.start(paparazzi.context, Screens.StartModel(true, apps, 3, 135 * 60_000L), Prefs.Layout.ICONS, {}, {}, {}))
}
