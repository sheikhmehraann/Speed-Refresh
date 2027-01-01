package com.speedrefresh.app.data

import android.content.Context
import android.content.SharedPreferences

enum class BackendMode {
    ROOT,
    SHIZUKU,
    ADB
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED")
}

enum class PaletteStyle(val label: String) {
    TONAL_SPOT("Tonal Spot"),
    NEUTRAL("Neutral"),
    VIBRANT("Vibrant"),
    EXPRESSIVE("Expressive"),
    RAINBOW("Rainbow"),
    FRUIT_SALAD("Fruit Salad"),
    MONOCHROME("Monochrome"),
    FIDELITY("Fidelity"),
    CONTENT("Content")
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

    var keyColor: Int
        get() = prefs.getInt("key_color", 0)
        set(value) {
            prefs.edit().putInt("key_color", value).apply()
        }

    var paletteStyle: PaletteStyle
        get() {
            val name = prefs.getString("palette_style", PaletteStyle.TONAL_SPOT.name)
            return PaletteStyle.entries.firstOrNull { it.name == name } ?: PaletteStyle.TONAL_SPOT
        }
        set(value) {
            prefs.edit().putString("palette_style", value.name).apply()
        }

    var floatingBottomBar: Boolean
        get() = prefs.getBoolean("floating_bottom_bar", true)
        set(value) {
            prefs.edit().putBoolean("floating_bottom_bar", value).apply()
        }

    var cardCornerRadius: Int
        get() = prefs.getInt("card_corner_radius", 18)
        set(value) {
            prefs.edit().putInt("card_corner_radius", value).apply()
        }

    var autoApplyOnLaunch: Boolean
        get() = prefs.getBoolean("auto_apply_on_launch", false)
        set(value) {
            prefs.edit().putBoolean("auto_apply_on_launch", value).apply()
        }

    var lastSelectedRate: Int
        get() = prefs.getInt("last_selected_rate", -1)
        set(value) {
            prefs.edit().putInt("last_selected_rate", value).apply()
        }
}
