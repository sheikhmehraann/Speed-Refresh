package com.speedrefresh.app.data

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences

data class InstalledAppInfo(
    val packageName: String,
    val label: String
)

class PerAppStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("speed_refresh_per_app", Context.MODE_PRIVATE)

    fun getAll(): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        for ((key, value) in prefs.all) {
            if (value is Int && value > 0) {
                result[key] = value
            }
        }
        return result
    }

    fun getRate(packageName: String): Int? {
        val rate = prefs.getInt(packageName, 0)
        return if (rate > 0) rate else null
    }

    fun setRate(packageName: String, rate: Int?) {
        val editor = prefs.edit()
        if (rate == null || rate <= 0) {
            editor.remove(packageName)
        } else {
            editor.putInt(packageName, rate)
        }
        editor.apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    companion object {
        fun queryLaunchableApps(context: Context): List<InstalledAppInfo> {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolved = pm.queryIntentActivities(intent, 0)
            val seen = HashSet<String>()
            val list = ArrayList<InstalledAppInfo>(resolved.size)
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || !seen.add(pkg)) continue
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                list.add(InstalledAppInfo(packageName = pkg, label = label))
            }
            list.sortBy { it.label.lowercase() }
            return list
        }
    }
}
