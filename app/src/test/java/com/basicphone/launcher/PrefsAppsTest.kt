package com.basicphone.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.basicphone.launcher.Kit.app
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrefsAppsTest {
    @org.junit.Before fun fresh() = Apps.reset()
    @Test fun defaultsBeforeSetup() {
        assertFalse(Prefs.setupDone(app)); assertNull(Prefs.apps(app))
        assertEquals(Prefs.Exit.FRIEND, Prefs.exit(app)); assertEquals(Prefs.Layout.BOTH, Prefs.layout(app))
        assertFalse(Prefs.hasKey(app))
    }

    @Test fun saveKeepsOrderAndCapsAtSix() {
        Prefs.save(app, (1..8).map { "p$it" }, Prefs.Exit.COOLDOWN, Prefs.Layout.NAMES, null)
        assertTrue(Prefs.setupDone(app))
        assertEquals((1..6).map { "p$it" }, Prefs.apps(app))
        assertEquals(Prefs.Exit.COOLDOWN, Prefs.exit(app)); assertEquals(Prefs.Layout.NAMES, Prefs.layout(app))
    }

    @Test fun keyIsStoredOnlyAsAFingerprint() {
        Prefs.save(app, listOf("a"), Prefs.Exit.FRIEND, Prefs.Layout.BOTH, "482913")
        assertTrue(Prefs.checkKey(app, "482913")); assertFalse(Prefs.checkKey(app, "482914"))
        val stored = app.createDeviceProtectedStorageContext().getSharedPreferences("prefs", 0).all.values.map { it.toString() }
        assertFalse("key must not be stored in plain text", stored.any { it.contains("482913") })
    }

    @Test fun savingWithoutANewKeyKeepsTheOldOne() {
        Prefs.save(app, listOf("a"), Prefs.Exit.FRIEND, Prefs.Layout.BOTH, "482913")
        Prefs.save(app, listOf("a", "b"), Prefs.Exit.FRIEND, Prefs.Layout.ICONS, null)
        assertTrue(Prefs.checkKey(app, "482913"))
    }

    @Test fun newKeysAreSixDigits() {
        repeat(200) { assertTrue(Prefs.newKey().matches(Regex("[1-9]\\d{5}"))) }
    }

    @Test fun allowedSkipsUninstalledAppsAndDarkboxItself() {
        Kit.install("com.ubercab", "Uber"); Kit.install("com.example.notes", "Notes")
        Prefs.save(app, listOf("com.ubercab", "com.gone.app", app.packageName, "com.example.notes"), Prefs.Exit.NONE, Prefs.Layout.BOTH, null)
        assertEquals(listOf("com.ubercab", "com.example.notes"), Apps.allowed(app))
    }

    @Test fun suggestionsAreInstalledEssentialsOnly() {
        Kit.install("com.ubercab", "Uber"); Kit.install("com.google.android.apps.maps", "Maps"); Kit.install("com.instagram.android", "Instagram")
        val sug = Apps.suggested(app)
        assertTrue("com.ubercab" in sug); assertTrue("com.google.android.apps.maps" in sug)
        assertFalse("com.instagram.android" in sug)
        assertFalse("com.phonepe.app" in sug)       // not installed
    }

    @Test fun candidatesPutEssentialsFirstThenAToZ() {
        Kit.install("com.zebra", "Zebra"); Kit.install("com.apple", "apple"); Kit.install("com.ubercab", "Uber")
        val names = Apps.candidates(app).map { it.pkg }
        assertEquals("com.ubercab", names.first())
        assertTrue(names.indexOf("com.apple") < names.indexOf("com.zebra"))
        assertFalse(app.packageName in names)
    }
}
