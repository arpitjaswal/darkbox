package com.basicphone.launcher

import android.app.admin.DevicePolicyManager
import android.app.admin.DevicePolicyManager.*
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager

/** Device Owner policies. begin() seals the phone for a session, end() opens it again. */
object Lockdown {
    fun dpm(c: Context): DevicePolicyManager = c.getSystemService(DevicePolicyManager::class.java)
    fun admin(c: Context) = ComponentName(c, AdminReceiver::class.java)
    fun isOwner(c: Context) = dpm(c).isDeviceOwnerApp(c.packageName)
    /** HOME-handling alias of SessionActivity. Enabled only during a session, so your normal launcher stays default. */
    fun homeAlias(c: Context) = ComponentName(c.packageName, "${c.packageName}.SessionHome")

    /** Hidden helpers allowed in lock-task so calls, permission prompts, Google sign-in and alarms work. Never shown. */
    private val SUPPORT = listOf(
        "com.android.server.telecom", "com.android.phone", "com.android.incallui",
        "com.google.android.dialer", "com.android.dialer", "com.samsung.android.incallui", "com.samsung.android.dialer",
        "com.android.contacts", "com.google.android.contacts", "com.samsung.android.app.contacts",
        "com.google.android.gms", "com.google.android.permissioncontroller", "com.android.permissioncontroller",
        "com.android.cellbroadcastreceiver", "com.google.android.cellbroadcastreceiver",
        "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage", // alarms can still be dismissed
    )

    private val RESTRICTIONS = listOf(
        UserManager.DISALLOW_FACTORY_RESET,
        UserManager.DISALLOW_SAFE_BOOT,
        UserManager.DISALLOW_ADD_USER,
        UserManager.DISALLOW_UNINSTALL_APPS,
        UserManager.DISALLOW_INSTALL_APPS,
        UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY,
        UserManager.DISALLOW_CONFIG_DATE_TIME,
        UserManager.DISALLOW_DEBUGGING_FEATURES,   // no adb, no developer options
        UserManager.DISALLOW_USB_FILE_TRANSFER,
        UserManager.DISALLOW_MOUNT_PHYSICAL_MEDIA,
    )

    fun begin(c: Context) {
        if (!isOwner(c)) return
        val d = dpm(c); val a = admin(c)
        c.packageManager.setComponentEnabledSetting(homeAlias(c),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        d.setLockTaskPackages(a, (Apps.allowed(c) + c.packageName + SUPPORT).distinct().toTypedArray())
        // Status icons + keyguard only. No notifications, no Quick Settings, no Recents, no power menu.
        d.setLockTaskFeatures(a, LOCK_TASK_FEATURE_SYSTEM_INFO or LOCK_TASK_FEATURE_HOME or LOCK_TASK_FEATURE_KEYGUARD)
        RESTRICTIONS.forEach { d.addUserRestriction(a, it) }
        if (Build.VERSION.SDK_INT >= 30) d.setAutoTimeEnabled(a, true)
        d.setUninstallBlocked(a, c.packageName, true)
        d.setStatusBarDisabled(a, true)
        d.setKeyguardDisabledFeatures(a, KEYGUARD_DISABLE_SECURE_NOTIFICATIONS or KEYGUARD_DISABLE_UNREDACTED_NOTIFICATIONS or
            KEYGUARD_DISABLE_SECURE_CAMERA or KEYGUARD_DISABLE_WIDGETS_ALL)
        val home = IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_HOME); addCategory(Intent.CATEGORY_DEFAULT) }
        d.addPersistentPreferredActivity(a, home, homeAlias(c))
    }

    fun end(c: Context) {
        if (!isOwner(c)) return
        val d = dpm(c); val a = admin(c)
        RESTRICTIONS.forEach { d.clearUserRestriction(a, it) }
        d.setStatusBarDisabled(a, false)
        d.setKeyguardDisabledFeatures(a, KEYGUARD_DISABLE_FEATURES_NONE)
        d.clearPackagePersistentPreferredActivities(a, c.packageName)
        d.setLockTaskPackages(a, arrayOf())   // empties the allowlist → lock-task ends everywhere
        c.packageManager.setComponentEnabledSetting(homeAlias(c),
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
    }

    /** Give up device owner so the app can be uninstalled. Only offered between sessions. */
    fun removeCompletely(c: Context) {
        if (!isOwner(c) || Session.isActive(c)) return
        end(c)
        dpm(c).setUninstallBlocked(admin(c), c.packageName, false)
        @Suppress("DEPRECATION") dpm(c).clearDeviceOwnerApp(c.packageName)
    }
}
