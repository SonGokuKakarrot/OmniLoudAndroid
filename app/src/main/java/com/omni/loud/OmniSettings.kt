package com.omni.loud

import android.content.Context

object OmniSettings {
    private const val PREF = "omni_loud_settings"
    private fun p(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
    fun get(c: Context, key: String, fallback: Float) = p(c).getFloat(key, fallback)
    fun set(c: Context, key: String, value: Float) { p(c).edit().putFloat(key, value).apply() }
    fun preset(c: Context, name: String) {
        val values = when (name) {
            "CALM" -> listOf(1.2f, 0f, 1f, 2f, 2f, 1f, 0f, 0f)
            "LOUD" -> listOf(1.7f, 2f, 1f, 2f, 3f, 2f, 1f, 0f)
            "MAX" -> listOf(2.2f, 3f, 2f, 2f, 4f, 3f, 2f, 0f)
            else -> listOf(1.7f, 2f, 1f, 2f, 3f, 2f, 1f, 0f)
        }
        val keys = listOf("gain", "eq0", "eq1", "eq2", "eq3", "eq4", "eq5", "gate")
        p(c).edit().apply { keys.forEachIndexed { i, k -> putFloat(k, values[i]) } }.apply()
    }
}
