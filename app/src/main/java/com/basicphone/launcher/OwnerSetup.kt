package com.basicphone.launcher

import android.accounts.AccountManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.Settings
import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku
import java.util.concurrent.Executors

/**
 * Making Darkbox device owner on the phone itself, no computer.
 *
 * Shizuku (a free helper app) runs with adb's powers once the user starts it over Wireless debugging.
 * Darkbox asks it to run the same `dpm set-device-owner` a computer would. Everything Android-specific
 * sits behind [Shell], so the wizard's rules are tested with a fake.
 */
object OwnerSetup {
    const val SHIZUKU = "moe.shizuku.privileged.api"
    const val SHIZUKU_PLAY = "https://play.google.com/store/apps/details?id=$SHIZUKU"
    const val SHIZUKU_GITHUB = "https://github.com/RikkaApps/Shizuku/releases"
    const val REQUEST = 4501

    fun command(c: Context) = "dpm set-device-owner ${c.packageName}/${AdminReceiver::class.java.name}"

    /** What Darkbox needs from Shizuku. */
    interface Shell {
        fun installed(): Boolean
        fun running(): Boolean
        fun tooOld(): Boolean
        fun allowed(): Boolean
        /** The user said no and ticked "don't ask again" in Shizuku's prompt. */
        fun deniedForGood(): Boolean
        fun ask()
        /** Blocking. Exit code and stdout+stderr. */
        fun run(cmd: String): Pair<Int, String>
    }

    /** Swap in a fake for tests. */
    var shellFor: (Context) -> Shell = { ShizukuShell(it.applicationContext) }

    class ShizukuShell(private val c: Context) : Shell {
        override fun installed() = try { c.packageManager.getPackageInfo(SHIZUKU, 0); true } catch (e: PackageManager.NameNotFoundException) { false }
        override fun running() = try { Shizuku.pingBinder() } catch (e: Throwable) { false }
        override fun tooOld() = running() && Shizuku.isPreV11()
        override fun allowed() = running() && !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        override fun deniedForGood() = running() && !allowed() && Shizuku.shouldShowRequestPermissionRationale()
        override fun ask() = Shizuku.requestPermission(REQUEST)
        override fun run(cmd: String): Pair<Int, String> {
            val p = IShizukuService.Stub.asInterface(Shizuku.getBinder()).newProcess(arrayOf("sh", "-c", "$cmd 2>&1"), null, null)
            try { ParcelFileDescriptor.AutoCloseOutputStream(p.outputStream).close() } catch (_: Exception) {}
            val out = ParcelFileDescriptor.AutoCloseInputStream(p.inputStream).bufferedReader().use { it.readText() }
            return p.waitFor() to out
        }
    }

    // ------------------------------------------------------------------ what's in the way

    /** Something Android won't allow while setting a device owner: a signed-in account, or an extra user or profile. */
    data class Blocker(val title: String, val detail: String, val isUser: Boolean)

    private val ACCOUNT = Regex("""Account \{name=(.*?), type=(.*?)\}""")
    private val USER = Regex("""UserInfo\{(\d+):([^:}]*)""")

    fun parseAccounts(dumpsys: String): List<Pair<String, String>> =
        ACCOUNT.findAll(dumpsys).map { it.groupValues[1] to it.groupValues[2] }.distinct().toList()

    /** Users other than the main one (0): work profiles, Secure Folder, Second space, guests. */
    fun parseUsers(pmList: String): List<Pair<Int, String>> =
        USER.findAll(pmList).map { it.groupValues[1].toInt() to it.groupValues[2] }.filter { it.first != 0 }.distinct().toList()

    private val KNOWN = mapOf(
        "com.google" to "Google", "com.whatsapp" to "WhatsApp", "com.whatsapp.w4b" to "WhatsApp Business",
        "org.telegram.messenger" to "Telegram", "org.thoughtcrime.securesms" to "Signal", "com.osp.app.signin" to "Samsung account",
        "com.xiaomi" to "Xiaomi account", "com.microsoft.workaccount" to "Microsoft", "com.facebook.auth.login" to "Facebook",
        "com.skype.contacts.sync" to "Skype", "com.truecaller.account" to "Truecaller", "com.oneplus.account" to "OnePlus account",
    )

    /** "Google", "WhatsApp"... from the account type, via the app that owns it. */
    fun accountApp(c: Context, type: String): String {
        KNOWN[type]?.let { return it }
        return try {
            val pkg = AccountManager.get(c).authenticatorTypes.firstOrNull { it.type == type }?.packageName ?: return type
            c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) { type }
    }

    /** Ask the phone (through Shizuku) what still has to go. Blocking. */
    fun blockers(c: Context, shell: Shell): List<Blocker> {
        val accounts = parseAccounts(shell.run("dumpsys account").second).map { (name, type) ->
            Blocker(accountApp(c, type), name, isUser = false)
        }
        val users = parseUsers(shell.run("pm list users").second).map { (id, name) ->
            Blocker(name.ifBlank { "User $id" }, "Extra user or profile. Remove it for now in Settings.", isUser = true)
        }
        return accounts + users
    }

    // ------------------------------------------------------------------ result

    /** Null when it worked; otherwise what to tell a normal person. */
    fun explain(exit: Int, out: String): String? {
        val o = out.lowercase()
        return when {
            "success" in o && exit == 0 -> null
            "already some accounts" in o || "accounts on the device" in o ->
                "An account is still signed in. Remove it, then try again."
            "several users" in o || "users on the device" in o ->
                "An extra user or profile is still on the phone. Remove it, then try again."
            "already set" in o || "device owner is already" in o || "already has a device owner" in o ->
                "Another app is already device owner on this phone. Remove it first."
            "manage_device_admins" in o || "neither user 2000" in o ->
                "Your phone blocks this by default. In Developer options, turn on “USB debugging (Security settings)”, then try again."
            "unknown admin" in o ->
                "Android couldn't find Darkbox's admin part. Reinstall Darkbox and try again."
            "already provisioned" in o ->
                "This phone only allows it from a computer or right after a reset."
            else -> "Android said: " + (out.trim().lines().lastOrNull { it.isNotBlank() }?.take(160) ?: "nothing (code $exit)")
        }
    }

    // ------------------------------------------------------------------ where we are

    enum class Stage { INTRO, GET, START, ALLOW, ACCOUNTS, ACTIVATE, DONE }

    /** The wizard's position comes from the phone's real state, so leaving and coming back always lands on the right step. */
    fun stage(owner: Boolean, introSeen: Boolean, s: Shell, blockers: List<Blocker>?): Stage = when {
        owner -> Stage.DONE
        !introSeen -> Stage.INTRO
        !s.installed() -> Stage.GET
        !s.running() -> Stage.START
        s.tooOld() -> Stage.GET
        !s.allowed() -> Stage.ALLOW
        blockers == null || blockers.isNotEmpty() -> Stage.ACCOUNTS
        else -> Stage.ACTIVATE
    }

    private fun global(c: Context, key: String) = try { Settings.Global.getInt(c.contentResolver, key, 0) == 1 } catch (e: Exception) { false }
    fun devOptionsOn(c: Context) = global(c, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)
    fun wirelessDebuggingOn(c: Context) = global(c, "adb_wifi_enabled")
    fun hasWirelessDebugging() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    /**
     * Once owner: switch debugging off again. Setting the no-debugging restriction turns adb and Wireless
     * debugging off; clearing it right away leaves them off but lets the user turn them on later if they want.
     */
    fun turnOffDebugging(c: Context) {
        try {
            val dpm = Lockdown.dpm(c); val admin = Lockdown.admin(c)
            dpm.addUserRestriction(admin, android.os.UserManager.DISALLOW_DEBUGGING_FEATURES)
            dpm.clearUserRestriction(admin, android.os.UserManager.DISALLOW_DEBUGGING_FEATURES)
        } catch (_: Exception) {}
    }

    /** Runs shell work off the main thread, one job at a time. Tests swap in a direct runner. */
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "owner-setup").apply { isDaemon = true } }
    var runner: (Runnable) -> Unit = { worker.execute(it) }
    fun <T> background(a: android.app.Activity, work: () -> T, done: (Result<T>) -> Unit) = runner(Runnable {
        val r = try { Result.success(work()) } catch (e: Throwable) { Result.failure(e) }
        a.runOnUiThread { if (!a.isFinishing && !a.isDestroyed) done(r) }
    })
}
