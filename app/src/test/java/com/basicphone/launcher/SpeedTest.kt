package com.basicphone.launcher

import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import androidx.recyclerview.widget.RecyclerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.basicphone.launcher.Kit.app
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/** Guards for the things that made the app feel slow. */
@RunWith(AndroidJUnit4::class)
class SpeedTest {
    @Before fun setUp() { Motion.entry = false; Apps.reset() }

    @Test fun pickerOnlyBuildsVisibleRowsEvenWith300Apps() {
        val many = (1..300).map { Screens.AppItem("p$it", "App $it", if (it <= 5) "Essential" else "", null) }
        val v = Screens.pickApps(app, 1, 3, many, mutableListOf("p1"), Prefs.Layout.BOTH, {}, {}, {})
        val host = FrameLayout(app).apply { addView(v) }
        host.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY))
        host.layout(0, 0, 1080, 2400)
        val rv = Kit.all(host).filterIsInstance<RecyclerView>().single()
        assertEquals(301, rv.adapter!!.itemCount)            // 300 apps + one section header
        assertTrue("rows built: ${rv.childCount}", rv.childCount in 1..40)
    }

    @Test fun appListIsCachedAfterWarmUp() {
        Kit.install("com.ubercab", "Uber")
        Apps.warm(app)
        Thread.sleep(300)                                    // background thread
        val first = Apps.candidates(app)
        assertSame("second open reuses the cached list", first, Apps.candidates(app))
        assertTrue(first.all { it.icon == null })            // icons load lazily, not up front
    }

    @Test fun iconsLoadOffTheMainThreadAndLandOnTheRightRow() {
        Kit.install("com.ubercab", "Uber"); Kit.install("com.google.android.apps.maps", "Maps")
        val uber = android.graphics.drawable.ColorDrawable(0xFF000000.toInt()); val maps = android.graphics.drawable.ColorDrawable(0xFF00FF00.toInt())
        shadowOf(app.packageManager).setApplicationIcon("com.ubercab", uber)
        shadowOf(app.packageManager).setApplicationIcon("com.google.android.apps.maps", maps)

        val iv = android.widget.ImageView(app)
        Apps.loadIcon(app, "com.ubercab", iv)
        assertNull("not loaded on the main thread", iv.drawable)
        Thread.sleep(300); shadowOf(Looper.getMainLooper()).idle()
        assertSame(uber, iv.drawable)

        // a recycled row that moved on to Maps before Uber's icon arrived must end up with Maps
        Apps.reset()
        val row = android.widget.ImageView(app)
        Apps.loadIcon(app, "com.ubercab", row); Apps.loadIcon(app, "com.google.android.apps.maps", row)
        Thread.sleep(300); shadowOf(Looper.getMainLooper()).idle()
        assertSame(maps, row.drawable)

        // second time: straight from the cache, no waiting
        val again = android.widget.ImageView(app); Apps.loadIcon(app, "com.google.android.apps.maps", again)
        assertSame(maps, again.drawable)
    }

    @Test fun tappingAnAppInTheBoxOpensItImmediately() {
        var opened: String? = null
        val actions = object : Screens.SessionActions { override fun openApp(pkg: String) { opened = pkg } }
        val apps = listOf(Screens.AppItem("com.ubercab", "Uber", "Rides", null))
        val (v, _) = Screens.session(app, apps, Prefs.Layout.BOTH, "7:42 pm", Screens.ExitState.None, actions)
        Kit.all(v).first { it.contentDescription == "Uber" && it.hasOnClickListeners() }.performClick()
        assertEquals("no waiting for the bounce animation", "com.ubercab", opened)
    }

    @Test fun editOpensThePickerWithoutTouchingThePackageManagerAgain() {
        Kit.install("com.ubercab", "Uber")
        Prefs.save(app, listOf("com.ubercab"), Prefs.Exit.NONE, Prefs.Layout.BOTH, null)
        val a = Robolectric.buildActivity(StartActivity::class.java).setup().get()
        Thread.sleep(300)                                    // warm-up finished in the background
        val cached = Apps.candidates(app)
        Kit.click(a.window.decorView, "Edit")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
        assertTrue(Kit.texts(a.window.decorView).contains("What still works?"))
        assertSame(cached, Apps.candidates(app))
    }
}
