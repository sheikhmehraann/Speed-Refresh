package com.mehraann.grefresh.data

import android.content.Context
import android.content.SharedPreferences

enum class BackendMode {
    ROOT,
    SHIZUKU,
    ADB
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED
}

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("speed_refresh_prefs", Context.MODE_PRIVATE)

    var backendMode: BackendMode
        get() {
            val name = prefs.getString("backend_mode", BackendMode.ROOT.name)
            return BackendMode.entries.firstOrNull { it.name == name } ?: BackendMode.ROOT
        }
        set(value) {
            prefs.edit().putString("backend_mode", value.name).apply()
        }

    var themeMode: ThemeMode
        get() {
            val name = prefs.getString("theme_mode", ThemeMode.SYSTEM.name)
            return ThemeMode.entries.firstOrNull { it.name == name } ?: ThemeMode.SYSTEM
        }
        set(value) {
            prefs.edit().putString("theme_mode", value.name).apply()
        }

    var hapticEnabled: Boolean
        get() = prefs.getBoolean("haptic_enabled", true)
        set(value) {
            prefs.edit().putBoolean("haptic_enabled", value).apply()
        }

    var lastSelectedRate: Int
        get() = prefs.getInt("last_selected_rate", -1)
        set(value) {
            prefs.edit().putInt("last_selected_rate", value).apply()
        }
}
