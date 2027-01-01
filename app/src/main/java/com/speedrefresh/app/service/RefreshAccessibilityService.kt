package com.speedrefresh.app.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.text.TextUtils
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.speedrefresh.app.data.AppPreferences
import com.speedrefresh.app.data.BackendMode
import com.speedrefresh.app.data.PerAppStore
import com.speedrefresh.app.data.TranssionBinderBridge
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.roundToInt

class RefreshAccessibilityService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var displayManager: DisplayManager? = null
    private var overlayView: View? = null
    private var overlayParams: WindowManager.LayoutParams? = null

    private lateinit var prefs: AppPreferences
    private lateinit var perAppStore: PerAppStore

    private var currentForegroundPkg: String = ""
    private var activeScenePkg: String = ""
    private var activeAppliedRate: Int = 0

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        applyForPackage(currentForegroundPkg.ifEmpty { packageName })
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)

        prefs = AppPreferences(this)
        perAppStore = PerAppStore(this)
        windowManager = getSystemService(WindowManager::class.java)
        displayManager = getSystemService(DisplayManager::class.java)

        getSharedPreferences("speed_refresh_prefs", Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(prefListener)
        getSharedPreferences("speed_refresh_per_app", Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(prefListener)

        attachOverlayWindow()
        applyForPackage(packageName)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return
        }
        val pkg = event.packageName?.toString()?.trim().orEmpty()
        if (pkg.isEmpty()) return

        if (isTransientSystemPackage(pkg) && perAppStore.getRate(pkg) == null) {
            return
        }

        if (pkg == currentForegroundPkg) {
            return
        }
        currentForegroundPkg = pkg
        applyForPackage(pkg)
    }

    override fun onInterrupt() {
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        try {
            getSharedPreferences("speed_refresh_prefs", Context.MODE_PRIVATE)
                .unregisterOnSharedPreferenceChangeListener(prefListener)
            getSharedPreferences("speed_refresh_per_app", Context.MODE_PRIVATE)
                .unregisterOnSharedPreferenceChangeListener(prefListener)
        } catch (_: Exception) {
        }
        if (activeScenePkg.isNotEmpty()) {
            TranssionBinderBridge.clearScene(activeScenePkg)
            activeScenePkg = ""
        }
        detachOverlayWindow()
    }

    private fun attachOverlayWindow() {
        val wm = windowManager ?: return
        if (overlayView != null) return

        val view = View(this)
        val params = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            preferredDisplayModeId = 0
        }

        try {
            wm.addView(view, params)
            overlayView = view
            overlayParams = params
        } catch (_: Exception) {
            overlayView = null
            overlayParams = null
        }
    }

    private fun detachOverlayWindow() {
        val view = overlayView ?: return
        overlayView = null
        overlayParams = null
        try {
            windowManager?.removeViewImmediate(view)
        } catch (_: Exception) {
        }
    }

    fun reapplyCurrent() {
        applyForPackage(currentForegroundPkg.ifEmpty { packageName })
    }

    private fun applyForPackage(pkg: String) {
        val perAppRate = perAppStore.getRate(pkg)
        val globalRate = if (prefs.backendMode == BackendMode.TRANSSION) {
            prefs.transsionGlobalRate
        } else {
            0
        }
        val targetRate = perAppRate ?: globalRate

        if (targetRate > 0) {
            val modeId = findModeIdForRate(targetRate)
            updateOverlayMode(modeId, targetRate)
            if (activeScenePkg != pkg || activeAppliedRate != targetRate) {
                TranssionBinderBridge.applyScene(pkg, targetRate, modeId)
                activeScenePkg = pkg
                activeAppliedRate = targetRate
            }
        } else {
            updateOverlayMode(0, 0)
            if (activeScenePkg.isNotEmpty()) {
                TranssionBinderBridge.clearScene(activeScenePkg)
                activeScenePkg = ""
                activeAppliedRate = 0
            }
        }
    }

    private fun updateOverlayMode(modeId: Int, targetRate: Int) {
        val view = overlayView ?: return
        val params = overlayParams ?: return
        val targetF = if (targetRate > 0) targetRate.toFloat() else 0f
        if (params.preferredDisplayModeId == modeId && params.preferredRefreshRate == targetF) {
            return
        }
        params.preferredDisplayModeId = modeId
        params.preferredRefreshRate = targetF
        setHiddenRefreshRange(params, targetF)
        try {
            windowManager?.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun setHiddenRefreshRange(params: WindowManager.LayoutParams, rate: Float) {
        try {
            val minField = WindowManager.LayoutParams::class.java.getField("preferredMinDisplayRefreshRate")
            minField.setFloat(params, rate)
        } catch (_: Exception) {
        }
        try {
            val maxField = WindowManager.LayoutParams::class.java.getField("preferredMaxDisplayRefreshRate")
            maxField.setFloat(params, rate)
        } catch (_: Exception) {
        }
    }

    private fun findModeIdForRate(targetRate: Int): Int {
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY) ?: return 0
        val modes = display.supportedModes
        if (modes.isEmpty()) return 0

        var bestId = 0
        var bestDiff = Float.MAX_VALUE
        for (mode in modes) {
            val diff = abs(mode.refreshRate - targetRate.toFloat())
            if (mode.refreshRate.roundToInt() == targetRate) {
                return mode.modeId
            }
            if (diff < bestDiff) {
                bestDiff = diff
                bestId = mode.modeId
            }
        }
        return bestId
    }

    private fun isTransientSystemPackage(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg.contains("inputmethod") ||
            pkg == "com.google.android.inputmethod.latin"
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<RefreshAccessibilityService>? = null

        fun requestReapply() {
            instanceRef?.get()?.reapplyCurrent()
        }

        fun isEnabled(context: Context): Boolean {
            if (instanceRef?.get() != null) return true
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val expected = ComponentName(context, RefreshAccessibilityService::class.java)
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val component = ComponentName.unflattenFromString(splitter.next())
                if (component == expected) {
                    return true
                }
            }
            return false
        }
    }
}
