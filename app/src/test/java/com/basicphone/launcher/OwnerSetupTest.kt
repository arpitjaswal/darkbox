package com.basicphone.launcher

import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.basicphone.launcher.Kit.app
import com.basicphone.launcher.OwnerSetup.Stage
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

/** A Shizuku stand-in: the test flips its state the way a user would. */
class FakeShell : OwnerSetup.Shell {
    var installed = false; var running = false; var old = false; var allowed = false; var denied = false
    var accounts = ""          // dumpsys account output
    var users = "Users:\n\tUserInfo{0:Owner:c13} running\n"
    var dpmOut = "Success: Device owner set to package ComponentInfo{com.basicphone.launcher/com.basicphone.launcher.AdminReceiver}"
    var dpmCode = 0
    var asked = 0
    val ran = mutableListOf<String>()
    var onDpm: () -> Unit = {}
    override fun installed() = installed
    override fun running() = running
    override fun tooOld() = old
    override fun allowed() = allowed
    override fun deniedForGood() = denied
    override fun ask() { asked++ }
    override fun run(cmd: String): Pair<Int, String> {
        ran += cmd
        return when {
            cmd == "dumpsys account" -> 0 to accounts
            cmd == "pm list users" -> 0 to users
            cmd.startsWith("dpm set-device-owner") -> { onDpm(); dpmCode to dpmOut }
            else -> 1 to "unknown"
        }
    }
}

@RunWith(AndroidJUnit4::class)
class OwnerSetupTest {
    private val shell = FakeShell()
    @Before fun setUp() {
        Motion.entry = false
        OwnerSetup.shellFor = { shell }
        OwnerSetup.runner = { it.run() }             // shell work runs inline in tests
    }
    @After fun tearDown() { OwnerSetup.shellFor = { OwnerSetup.ShizukuShell(it.applicationContext) } }

    private val dumpsys = """
        Accounts: 2
          Account {name=me@gmail.com, type=com.google}
          Account {name=+91 98765 43210, type=com.whatsapp}
        Active Sessions: 0
          Account {name=me@gmail.com, type=com.google}
    """.trimIndent()

    // ---------------------------------------------------------------- parsing

    @Test fun readsAccountsOnceEach() {
        assertEquals(listOf("me@gmail.com" to "com.google", "+91 98765 43210" to "com.whatsapp"), OwnerSetup.parseAccounts(dumpsys))
        assertEquals(emptyList<Pair<String, String>>(), OwnerSetup.parseAccounts("Accounts: 0\n"))
    }

    @Test fun readsExtraUsersButNotTheMainOne() {
        val out = "Users:\n\tUserInfo{0:Owner:c13} running\n\tUserInfo{10:Work profile:1030} running\n\tUserInfo{150:Secure Folder:...}\n"
        assertEquals(listOf(10 to "Work profile", 150 to "Secure Folder"), OwnerSetup.parseUsers(out))
        assertTrue(OwnerSetup.parseUsers("Users:\n\tUserInfo{0:Owner:c13} running\n").isEmpty())
    }

    @Test fun namesAccountsByTheirApp() {
        assertEquals("Google", OwnerSetup.accountApp(app, "com.google"))
        assertEquals("WhatsApp", OwnerSetup.accountApp(app, "com.whatsapp"))
        assertEquals("com.example.unknown", OwnerSetup.accountApp(app, "com.example.unknown"))
    }

    @Test fun explainsWhatAndroidSaysInPlainWords() {
        assertNull(OwnerSetup.explain(0, shell.dpmOut))
        assertTrue(OwnerSetup.explain(255, "java.lang.IllegalStateException: Not allowed to set the device owner because there are already some accounts on the device")!!.contains("account"))
        assertTrue(OwnerSetup.explain(255, "Not allowed to set the device owner because there are already several users on the device")!!.contains("extra user"))
        assertTrue(OwnerSetup.explain(255, "Trying to set the device owner (x), but device owner (y) is already set.")!!.contains("Another app"))
        assertTrue(OwnerSetup.explain(255, "java.lang.SecurityException: Neither user 2000 nor current process has android.permission.MANAGE_DEVICE_ADMINS.")!!.contains("USB debugging (Security settings)"))
        assertTrue(OwnerSetup.explain(255, "Error: Unknown admin: ComponentInfo{x}")!!.contains("Reinstall"))
        assertEquals("Android said: something odd", OwnerSetup.explain(1, "\nsomething odd\n"))
    }

    @Test fun commandPointsAtDarkboxAdmin() =
        assertEquals("dpm set-device-owner com.basicphone.launcher/com.basicphone.launcher.AdminReceiver", OwnerSetup.command(app))

    // ---------------------------------------------------------------- where the wizard is

    @Test fun stageFollowsThePhone() {
        val s = shell
        assertEquals(Stage.INTRO, OwnerSetup.stage(false, false, s, null))
        assertEquals(Stage.GET, OwnerSetup.stage(false, true, s, null))
        s.installed = true; assertEquals(Stage.START, OwnerSetup.stage(false, true, s, null))
        s.running = true; s.old = true; assertEquals(Stage.GET, OwnerSetup.stage(false, true, s, null))
        s.old = false; assertEquals(Stage.ALLOW, OwnerSetup.stage(false, true, s, null))
        s.allowed = true; assertEquals(Stage.ACCOUNTS, OwnerSetup.stage(false, true, s, null))
        assertEquals(Stage.ACCOUNTS, OwnerSetup.stage(false, true, s, listOf(OwnerSetup.Blocker("Google", "me", false))))
        assertEquals(Stage.ACTIVATE, OwnerSetup.stage(false, true, s, emptyList()))
        assertEquals(Stage.DONE, OwnerSetup.stage(true, false, s, null))
    }

    // ---------------------------------------------------------------- the real activity

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
    private fun texts(a: android.app.Activity) = Kit.texts(a.window.decorView)
    private fun click(a: android.app.Activity, t: String) { Kit.click(a.window.decorView, t); idle() }

    @Test fun walksAllTheWayToDeviceOwner() {
        val c = Robolectric.buildActivity(OwnerActivity::class.java).setup()
        val a = c.get()
        assertTrue(texts(a).contains("Make it\nunbreakable."))
        click(a, "Let's do it")

        assertTrue(texts(a).contains("Get Shizuku"))
        click(a, "Open Google Play")
        assertTrue(shadowOf(a).nextStartedActivity.dataString!!.contains(OwnerSetup.SHIZUKU))

        // installed it, came back
        shell.installed = true; c.pause().resume(); idle()
        assertTrue(texts(a).contains("Start Shizuku"))
        assertTrue(texts(a).contains("Waiting for Shizuku…"))

        // started it in Shizuku: the poll notices without leaving the page
        shell.running = true; shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2))
        assertTrue(texts(a).contains("Let Darkbox in"))
        click(a, "Continue")
        assertEquals(1, shell.asked)

        // allowed: it checks accounts and lists them by app
        shell.accounts = dumpsys; shell.allowed = true; a.render(); idle()
        assertTrue(texts(a).contains("Sign out for a minute"))
        assertTrue(texts(a).containsAll(listOf("Google", "me@gmail.com", "WhatsApp")))
        click(a, "Open accounts")
        assertEquals(android.provider.Settings.ACTION_SYNC_SETTINGS, shadowOf(a).nextStartedActivity.action)

        // signed out, came back: straight to the last step
        shell.accounts = "Accounts: 0\n"; c.pause().resume(); idle()
        assertTrue(texts(a).contains("Last step"))

        shell.onDpm = { Kit.makeOwner() }
        click(a, "Make Darkbox device owner")
        assertTrue(shell.ran.last().startsWith("dpm set-device-owner"))
        assertTrue(texts(a).contains("Darkbox is set."))
        assertTrue(texts(a).contains("Sign back in"))
        assertTrue(Lockdown.isOwner(app))
    }

    @Test fun anAccountThatCameBackIsExplainedAndListed() {
        shell.installed = true; shell.running = true; shell.allowed = true
        val a = Robolectric.buildActivity(OwnerActivity::class.java).setup().get()
        click(a, "Let's do it")
        assertTrue(texts(a).contains("Last step"))

        // WhatsApp signed itself back in meanwhile
        shell.dpmCode = 255; shell.dpmOut = "java.lang.IllegalStateException: Not allowed to set the device owner because there are already some accounts on the device"
        shell.onDpm = { shell.accounts = "Account {name=+91 1, type=com.whatsapp}" }
        click(a, "Make Darkbox device owner")
        assertFalse(Lockdown.isOwner(app))
        assertTrue(texts(a).contains("Sign out for a minute"))
        assertTrue(texts(a).contains("WhatsApp"))
        assertTrue(texts(a).any { it.startsWith("An account is still signed in") })
    }

    @Test fun extraProfileSendsYouToUsers() {
        shell.installed = true; shell.running = true; shell.allowed = true
        shell.users += "\tUserInfo{10:Work profile:1030} running\n"
        val a = Robolectric.buildActivity(OwnerActivity::class.java).setup().get()
        click(a, "Let's do it")
        assertTrue(texts(a).contains("Work profile"))
        click(a, "Open users & profiles")
        assertEquals("android.settings.USER_SETTINGS", shadowOf(a).nextStartedActivity.action)
    }

    @Test fun saidNoInShizukuPointsToItsSettings() {
        shell.installed = true; shell.running = true; shell.denied = true
        val a = Robolectric.buildActivity(OwnerActivity::class.java).setup().get()
        click(a, "Let's do it")
        assertTrue(texts(a).any { it.contains("Authorized applications") })
        assertEquals(0, shell.asked)
    }

    @Test fun computerRouteShowsTheCommand() {
        val a = Robolectric.buildActivity(OwnerActivity::class.java).setup().get()
        click(a, "I have a computer")
        val d = org.robolectric.shadows.ShadowDialog.getLatestDialog()!!.window!!.decorView
        assertTrue(Kit.texts(d).any { it.contains("adb shell dpm set-device-owner com.basicphone.launcher/") })
    }

    @Test fun alreadyOwnerShowsDone() {
        Kit.makeOwner()
        val a = Robolectric.buildActivity(OwnerActivity::class.java).setup().get()
        assertTrue(texts(a).contains("Darkbox is set."))
        click(a, "Done")
        assertTrue(a.isFinishing)
    }
}
