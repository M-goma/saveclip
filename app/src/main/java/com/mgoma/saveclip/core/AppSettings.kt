package com.mgoma.saveclip.core

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** User settings. Backed by SharedPreferences and observable from Compose. */
object AppSettings {
    const val THEME_SYSTEM = 0
    const val THEME_LIGHT = 1
    const val THEME_DARK = 2

    private lateinit var prefs: SharedPreferences

    var quality by mutableStateOf("best")
        private set
    var wifiOnly by mutableStateOf(false)
        private set
    var theme by mutableIntStateOf(THEME_SYSTEM)
        private set
    var onboarded by mutableStateOf(true)
        private set

    fun init(ctx: Context) {
        prefs = ctx.getSharedPreferences("saveclip", Context.MODE_PRIVATE)
        quality = prefs.getString("default_quality", "best") ?: "best"
        wifiOnly = prefs.getBoolean("wifi_only", false)
        theme = prefs.getInt("theme", THEME_SYSTEM)
        onboarded = prefs.getBoolean("onboarded", false)
    }

    fun updateQuality(id: String) { quality = id; prefs.edit().putString("default_quality", id).apply() }
    fun updateWifiOnly(v: Boolean) { wifiOnly = v; prefs.edit().putBoolean("wifi_only", v).apply() }
    fun updateTheme(v: Int) { theme = v; prefs.edit().putInt("theme", v).apply() }
    fun finishOnboarding() { onboarded = true; prefs.edit().putBoolean("onboarded", true).apply() }

    var lastUpdateCheck: Long
        get() = prefs.getLong("last_app_update_check", 0L)
        set(v) { prefs.edit().putLong("last_app_update_check", v).apply() }
}
