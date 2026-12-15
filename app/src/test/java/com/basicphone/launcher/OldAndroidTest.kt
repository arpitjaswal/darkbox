package com.basicphone.launcher

import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.basicphone.launcher.Kit.app
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The oldest supported versions: Android 9 (minSdk) and 10. Every screen and the service must run there too. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [28, 29])
class OldAndroidTest {
    @Before fun setUp() { Motion.entry = false; Apps.reset(); Kit.install("com.ubercab", "Uber") }

    @Test fun setupAndHomeRender() {
        val a = Robolectric.buildActivity(StartActivity::class.java).setup().get()
        Kit.click(a.window.decorView, "Get started"); Kit.click(a.window.decorView, "Continue")
        assertTrue(Kit.texts(a.window.decorView).contains("How tight?"))
    }

    @Test fun sessionAndServiceStart() {
        Kit.makeOwner(); Prefs.save(app, listOf("com.ubercab"), Prefs.Exit.FRIEND, Prefs.Layout.BOTH, "482913")
        SessionActivity.beginSession(app)
        val a = Robolectric.buildActivity(SessionActivity::class.java).setup().get()
        assertTrue(Kit.texts(a.window.decorView).contains("Use friend key"))
        Robolectric.buildService(SessionService::class.java).create()      // startForeground path
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(Session.isActive(app))
    }
}
