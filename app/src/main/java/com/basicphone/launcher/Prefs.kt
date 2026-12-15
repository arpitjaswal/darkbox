package com.basicphone.launcher

import android.content.Context

/** Look-only preferences. Only editable between sessions. */
object Prefs {
    enum class Layout(val title: String) { BOTH("Icons & names"), ICONS("Icons"), NAMES("Names") }

    private fun sp(c: Context) = c.createDeviceProtectedStorageContext().getSharedPreferences("prefs", Context.MODE_PRIVATE)
    fun layout(c: Context) = Layout.entries.getOrElse(sp(c).getInt("layout", 0)) { Layout.BOTH }
    fun setLayout(c: Context, l: Layout) = sp(c).edit().putInt("layout", l.ordinal).apply()
}
