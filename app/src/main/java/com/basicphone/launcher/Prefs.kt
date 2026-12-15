package com.basicphone.launcher

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

/** Choices made in setup. Only editable between sessions: StartActivity redirects into the box while one runs. */
object Prefs {
    enum class Layout(val title: String) { BOTH("Icons & names"), ICONS("Icons"), NAMES("Names") }

    /** How you get out early. */
    enum class Exit(val title: String, val body: String, val tag: String?) {
        NONE("No way out", "The timer is the only exit. Calls still ring through.", "Tightest"),
        FRIEND("Friend key", "A 6-digit key goes to someone you trust. Need out? Call them and ask.", "Recommended"),
        COOLDOWN("Cool-down", "Ask to leave, then stay locked for 10 more minutes. The urge usually passes.", null),
    }

    const val MAX_APPS = 6

    private fun sp(c: Context) = c.createDeviceProtectedStorageContext().getSharedPreferences("prefs", Context.MODE_PRIVATE)

    fun layout(c: Context) = Layout.entries.getOrElse(sp(c).getInt("layout", 0)) { Layout.BOTH }
    fun setLayout(c: Context, l: Layout) = sp(c).edit().putInt("layout", l.ordinal).apply()

    fun setupDone(c: Context) = sp(c).getBoolean("setup", false)

    /** Chosen apps in order, or null before setup. */
    fun apps(c: Context): List<String>? = sp(c).getString("apps", null)?.split(',')?.filter { it.isNotBlank() }

    fun exit(c: Context) = Exit.entries.getOrElse(sp(c).getInt("exit", Exit.FRIEND.ordinal)) { Exit.FRIEND }

    fun save(c: Context, apps: List<String>, exit: Exit, layout: Layout, key: String?) {
        val e = sp(c).edit().putBoolean("setup", true).putString("apps", apps.take(MAX_APPS).joinToString(","))
            .putInt("exit", exit.ordinal).putInt("layout", layout.ordinal)
        if (key != null) { val salt = newSalt(); e.putString("salt", salt).putString("key", hash(salt, key)) }
        e.commit()
    }

    fun hasKey(c: Context) = sp(c).getString("key", null) != null

    /** Only a salted fingerprint is kept; the key itself is shown once, at setup. */
    fun checkKey(c: Context, key: String): Boolean {
        val p = sp(c); val salt = p.getString("salt", null) ?: return false
        return MessageDigest.isEqual(hash(salt, key).toByteArray(), (p.getString("key", "") ?: "").toByteArray())
    }

    fun newKey(): String = (SecureRandom().nextInt(900_000) + 100_000).toString()
    private fun newSalt() = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
    private fun hash(salt: String, key: String) =
        MessageDigest.getInstance("SHA-256").digest((salt + key).toByteArray()).joinToString("") { "%02x".format(it) }
}
