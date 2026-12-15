package com.basicphone.launcher

import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.basicphone.launcher.Kit.advance
import com.basicphone.launcher.Kit.app
import com.basicphone.launcher.Kit.minutes
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog
import java.time.Duration

/** Drives the real activities: setup, home, the box, early exits, boot. */
@RunWith(AndroidJUnit4::class)
class FlowTest {
    @Before fun setUp() {
        Motion.entry = false
        Kit.install("com.ubercab", "Uber"); Kit.install("com.google.android.apps.maps", "Maps"); Kit.install("com.instagram.android", "Instagram")
    }
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    private fun root(a: android.app.Activity) = a.window.decorView

    // ---------------------------------------------------------------- setup

    @Test fun firstRunWalksThroughSetupAndSavesEverything() {
        val a = Robolectric.buildActivity(StartActivity::class.java).setup().get()
        Kit.click(root(a), "Get started")

        // apps: essentials pre-picked, add Instagram, layout Icons
        assertTrue(Kit.texts(root(a)).contains("What still works?"))
        assertTrue(Kit.texts(root(a)).contains("2 of 6"))
        Kit.find(root(a), "Instagram").let { (it.parent.parent as android.view.View).performClick() }
        assertTrue(Kit.texts(root(a)).contains("3 of 6"))
        Kit.click(root(a), "Icons")
        Kit.click(root(a), "Continue")

        // how tight: friend key is the default
        assertTrue(Kit.texts(root(a)).contains("How tight?"))
        Kit.click(root(a), "Continue")

        // friend key shown once, shared via the share sheet
        val key = Kit.texts(root(a)).first { it.matches(Regex("\\d{3} \\d{3}")) }.replace(" ", "")
        Kit.click(root(a), "Send it to a friend")
        val share = shadowOf(a).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, share.action)
        assertTrue(share.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!.getStringExtra(Intent.EXTRA_TEXT)!!.contains(key))
        Kit.click(root(a), "I've shared it")

        // home
        assertTrue(Prefs.setupDone(app))
        assertEquals(listOf("com.ubercab", "com.google.android.apps.maps", "com.instagram.android"), Prefs.apps(app))
        assertEquals(Prefs.Layout.ICONS, Prefs.layout(app))
        assertEquals(Prefs.Exit.FRIEND, Prefs.exit(app))
        assertTrue(Prefs.checkKey(app, key))
        assertTrue(Kit.texts(root(a)).contains("darkbox"))
        assertTrue(Kit.texts(root(a)).contains("3 apps in the box"))
        assertFalse("key never shown again", Kit.texts(root(a)).any { it.replace(" ", "") == key })
    }

    @Test fun cannotPickASeventhApp() {
        (1..8).forEach { Kit.install("com.example.app$it", "App $it") }
        val a = Robolectric.buildActivity(StartActivity::class.java).setup().get()
        Kit.click(root(a), "Get started")
        (1..8).forEach { i -> (Kit.find(root(a), "App $i").parent.parent as android.view.View).performClick() }
        assertTrue(Kit.texts(root(a)).contains("6 of 6"))
    }

    @Test fun choosingNoWayOutSkipsTheKeyStep() {
        val a = Robolectric.buildActivity(StartActivity::class.java).setup().get()
        Kit.click(root(a), "Get started"); Kit.click(root(a), "Continue")
        (Kit.find(root(a), "No way out").parent.parent.parent as android.view.View).performClick()
        Kit.click(root(a), "Continue")
        assertEquals(Prefs.Exit.NONE, Prefs.exit(app)); assertFalse(Prefs.hasKey(app))
        assertTrue(Kit.texts(root(a)).contains("No way out until it ends."))
    }

    @Test fun homeWithoutDeviceOwnerShowsSetupCommand() {
        Prefs.save(app, listOf("com.ubercab"), Prefs.Exit.NONE, Prefs.Layout.BOTH, null)
        val a = Robolectric.buildActivity(StartActivity::class.java).setup().get()
        assertTrue(Kit.texts(root(a)).contains("One-time setup"))
        assertTrue(Kit.texts(root(a)).any { it.contains("dpm set-device-owner") })
    }

    @Test fun openingDarkboxDuringASessionGoesStraightIntoTheBox() {
        Kit.makeOwner(); Prefs.save(app, listOf("com.ubercab"), Prefs.Exit.NONE, Prefs.Layout.BOTH, null); Session.start(app)
        val a = Robolectric.buildActivity(StartActivity::class.java).setup().get()
        assertTrue(a.isFinishing)
        assertEquals(SessionActivity::class.java.name, shadowOf(a).nextStartedActivity.component!!.className)
    }

    // ---------------------------------------------------------------- the box

    private fun startBox(exit: Prefs.Exit, key: String? = null): SessionActivity {
        Kit.makeOwner()
        Prefs.save(app, listOf("com.ubercab", "com.google.android.apps.maps"), exit, Prefs.Layout.BOTH, key)
        SessionActivity.beginSession(app)
        return Robolectric.buildActivity(SessionActivity::class.java).setup().get()
    }

    @Test fun slidingStartsALockedSession() {
        val a = startBox(Prefs.Exit.NONE)
        assertTrue(Session.isActive(app))
        val dpm = app.getSystemService(DevicePolicyManager::class.java)
        assertTrue("com.ubercab" in dpm.getLockTaskPackages(Lockdown.admin(app)))
        assertEquals(SessionService::class.java.name, shadowOf(app).nextStartedService.component!!.className)
        assertTrue(Kit.texts(root(a)).containsAll(listOf("Locked in", "45:00", "Uber", "Maps")))
        assertTrue(Kit.texts(root(a)).contains("No way out. Home, back and restart lead here."))
    }

    @Test fun backDoesNothingInTheBox() {
        val a = startBox(Prefs.Exit.NONE)
        @Suppress("DEPRECATION") a.onBackPressed()
        assertFalse(a.isFinishing); assertTrue(Session.isActive(app))
    }

    @Test fun timerReachingZeroOpensThePhone() {
        val a = startBox(Prefs.Exit.NONE)
        advance(minutes(45)); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
        idle()
        assertFalse(Session.isActive(app))
        assertEquals(1, Session.count(app))
        assertTrue(app.getSystemService(DevicePolicyManager::class.java).getLockTaskPackages(Lockdown.admin(app)).isEmpty())
        val done = Robolectric.buildActivity(SessionActivity::class.java, shadowOf(a).nextStartedActivity).setup().get()
        assertTrue(Kit.texts(root(done)).contains("Done."))
    }

    @Test fun countdownTicks() {
        val a = startBox(Prefs.Exit.NONE)
        advance(minutes(16).plusSeconds(18)); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
        assertTrue(Kit.texts(root(a)).contains("28:42"))
    }

    private fun keypad(): android.view.View = ShadowDialog.getLatestDialog()!!.window!!.decorView
    private fun type(code: String) = code.forEach { Kit.click(keypad(), it.toString()) }

    @Test fun rightFriendKeyEndsTheSessionEarly() {
        val a = startBox(Prefs.Exit.FRIEND, "482913")
        advance(minutes(20))
        Kit.click(root(a), "Use friend key"); idle()
        type("482913"); idle()
        assertFalse(Session.isActive(app))
        assertTrue(Session.lastWasEarly(app)); assertEquals(0, Session.count(app))
        assertTrue(app.getSystemService(DevicePolicyManager::class.java).getLockTaskPackages(Lockdown.admin(app)).isEmpty())
    }

    @Test fun wrongFriendKeyThreeTimesLocksTheKeypad() {
        val a = startBox(Prefs.Exit.FRIEND, "482913")
        Kit.click(root(a), "Use friend key"); idle()
        type("111111"); assertTrue(Kit.texts(keypad()).contains("Wrong key. 2 tries left."))
        type("222222"); assertTrue(Kit.texts(keypad()).contains("Wrong key. 1 try left."))
        type("333333")
        assertTrue(Kit.texts(keypad()).any { it.startsWith("Too many wrong tries") })
        assertFalse(Kit.find(keypad(), "4").isEnabled)
        assertTrue(Session.isActive(app))
    }

    @Test fun coolDownOnlyOpensAfterTenMinutes() {
        val a = startBox(Prefs.Exit.COOLDOWN)
        Kit.click(root(a), "Start 10-min cool-down")
        assertTrue(Kit.texts(root(a)).contains("Exit opens in 10:00"))
        a.leaveNow(); assertTrue("too early", Session.isActive(app))
        advance(minutes(10)); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
        Kit.click(root(a), "Leave now"); idle()
        assertFalse(Session.isActive(app)); assertTrue(Session.lastWasEarly(app))
    }

    @Test fun stayInCancelsTheCoolDown() {
        val a = startBox(Prefs.Exit.COOLDOWN)
        Kit.click(root(a), "Start 10-min cool-down"); Kit.click(root(a), "Stay in")
        assertNull(Session.exitWait(app))
        assertTrue(Kit.texts(root(a)).contains("Start 10-min cool-down"))
    }

    @Test fun noWayOutHasNoExitControls() {
        val a = startBox(Prefs.Exit.NONE)
        a.useKey(); a.requestExit()
        assertNull(ShadowDialog.getLatestDialog())
        assertNull(Session.exitWait(app))
    }

    // ---------------------------------------------------------------- reboot

    @Test fun rebootMidSessionGoesBackIntoTheBox() {
        Kit.makeOwner(); Prefs.save(app, listOf("com.ubercab"), Prefs.Exit.NONE, Prefs.Layout.BOTH, null)
        Session.start(app); advance(minutes(10)); Session.checkpoint(app)
        Lockdown.end(app)                                // as if policies were lost
        Kit.reboot(); advance(minutes(30))
        BootReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(35 * 60_000L, Session.remaining(app))
        assertTrue("com.ubercab" in app.getSystemService(DevicePolicyManager::class.java).getLockTaskPackages(Lockdown.admin(app)))
        assertEquals(SessionActivity::class.java.name, shadowOf(app).nextStartedActivity.component!!.className)
    }

    @Test fun bootWithoutASessionDoesNothing() {
        BootReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertNull(shadowOf(app).nextStartedActivity)
    }
}
