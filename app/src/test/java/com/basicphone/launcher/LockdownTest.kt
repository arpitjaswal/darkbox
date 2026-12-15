package com.basicphone.launcher

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.UserManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.basicphone.launcher.Kit.app
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** Device-owner policy, checked against Robolectric's DevicePolicyManager. */
@RunWith(AndroidJUnit4::class)
class LockdownTest {
    private val dpm get() = app.getSystemService(DevicePolicyManager::class.java)
    private val admin get() = Lockdown.admin(app)

    @Before fun setUp() {
        Kit.install("com.ubercab", "Uber"); Kit.install("com.instagram.android", "Instagram")
        Prefs.save(app, listOf("com.ubercab"), Prefs.Exit.NONE, Prefs.Layout.BOTH, null)
    }

    @Test fun doesNothingWithoutDeviceOwner() {
        assertFalse(Lockdown.isOwner(app))
        Lockdown.begin(app)      // must not throw, must not touch anything
        assertNotEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            app.packageManager.getComponentEnabledSetting(Lockdown.homeAlias(app)))
    }

    @Test fun beginSealsThePhone() {
        Kit.makeOwner(); Lockdown.begin(app)
        val allowed = dpm.getLockTaskPackages(admin).toList()
        assertTrue("picked app", "com.ubercab" in allowed)
        assertTrue("Darkbox itself", app.packageName in allowed)
        assertTrue("calls keep working", "com.android.server.telecom" in allowed)
        assertFalse("apps you didn't pick", "com.instagram.android" in allowed)
        assertFalse("Settings", "com.android.settings" in allowed)

        val features = dpm.getLockTaskFeatures(admin)
        assertEquals(0, features and DevicePolicyManager.LOCK_TASK_FEATURE_NOTIFICATIONS)
        assertEquals(0, features and DevicePolicyManager.LOCK_TASK_FEATURE_OVERVIEW)
        assertEquals(0, features and DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS)

        val r = app.getSystemService(UserManager::class.java)
        for (k in listOf(UserManager.DISALLOW_FACTORY_RESET, UserManager.DISALLOW_SAFE_BOOT, UserManager.DISALLOW_INSTALL_APPS,
                UserManager.DISALLOW_UNINSTALL_APPS, UserManager.DISALLOW_DEBUGGING_FEATURES, UserManager.DISALLOW_CONFIG_DATE_TIME))
            assertTrue(k, r.hasUserRestriction(k))

        assertTrue(dpm.isUninstallBlocked(admin, app.packageName))
        assertNotEquals(0, dpm.getKeyguardDisabledFeatures(admin))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            app.packageManager.getComponentEnabledSetting(Lockdown.homeAlias(app)))
    }

    @Test fun endOpensItAgain() {
        Kit.makeOwner(); Lockdown.begin(app); Lockdown.end(app)
        assertTrue(dpm.getLockTaskPackages(admin).isEmpty())
        val r = app.getSystemService(UserManager::class.java)
        assertFalse(r.hasUserRestriction(UserManager.DISALLOW_FACTORY_RESET))
        assertFalse(r.hasUserRestriction(UserManager.DISALLOW_INSTALL_APPS))
        assertEquals(DevicePolicyManager.KEYGUARD_DISABLE_FEATURES_NONE, dpm.getKeyguardDisabledFeatures(admin))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            app.packageManager.getComponentEnabledSetting(Lockdown.homeAlias(app)))
    }

    @Test fun cannotRemoveDeviceOwnerDuringASession() {
        Kit.makeOwner(); Session.start(app)
        Lockdown.removeCompletely(app)
        assertTrue(Lockdown.isOwner(app))
    }

    @Test fun removeDeviceOwnerBetweenSessions() {
        Kit.makeOwner(); Lockdown.begin(app); Lockdown.removeCompletely(app)
        // (Robolectric's clearDeviceOwnerApp is a no-op, so the owner flag itself can't be checked here)
        assertFalse("can be uninstalled", dpm.isUninstallBlocked(admin, app.packageName))
        assertTrue(dpm.getLockTaskPackages(admin).isEmpty())
    }
}
