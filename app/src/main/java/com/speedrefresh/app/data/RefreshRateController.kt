package com.speedrefresh.app.data

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Display
import com.speedrefresh.app.BuildConfig
import com.speedrefresh.app.IShellService
import com.speedrefresh.app.service.ShizukuShellService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.DataOutputStream
import java.io.InputStreamReader
import java.util.UUID
import kotlin.math.roundToInt

data class DisplayRefreshInfo(
    val systemRates: List<Int>,
    val displayRates: List<Int>,
    val activeRate: Int,
    val modeCount: Int
)

data class BackendStatus(
    val hasRoot: Boolean = false,
    val shizukuRunning: Boolean = false,
    val shizukuGranted: Boolean = false,
    val canWriteSettings: Boolean = false,
    val hasWriteSecureSettings: Boolean = false
)

class RefreshRateController(private val context: Context) {

    private val rootMutex = Mutex()
    private var rootProcess: Process? = null
    private var rootWriter: DataOutputStream? = null
    private var rootReader: BufferedReader? = null

    private val shizukuMutex = Mutex()
    private var cachedShellService: IShellService? = null
    private var activeConnection: ServiceConnection? = null
    private var selfPermissionsGranted = false

    private val displayManager = context.getSystemService(DisplayManager::class.java)
    private var displayListener: DisplayManager.DisplayListener? = null

    private val serviceArgs = Shizuku.UserServiceArgs(
        ComponentName(context.packageName, ShizukuShellService::class.java.name)
    )
        .daemon(false)
        .processNameSuffix("shell")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)

    fun queryDisplayInfo(): DisplayRefreshInfo {
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val modes = display?.supportedModes ?: emptyArray()

        val uniqueRates = mutableListOf<Int>()
        for (mode in modes) {
            val hz = mode.refreshRate.roundToInt()
            if (hz > 0 && hz !in uniqueRates) {
                uniqueRates.add(hz)
            }
        }

        val systemRates = if (uniqueRates.size <= 1) {
            listOf(40, 60, 90, 120, 144)
        } else {
            uniqueRates
        }

        val activeRate = display?.mode?.refreshRate?.roundToInt()
            ?: systemRates.lastOrNull()
            ?: 60

        return DisplayRefreshInfo(
            systemRates = systemRates,
            displayRates = systemRates.sorted(),
            activeRate = activeRate,
            modeCount = modes.size
        )
    }

    fun registerDisplayListener(onChanged: (DisplayRefreshInfo) -> Unit) {
        if (displayListener != null) return
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {}
            override fun onDisplayRemoved(displayId: Int) {}
            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) {
                    onChanged(queryDisplayInfo())
                }
            }
        }
        displayListener = listener
        displayManager?.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
    }

    fun unregisterDisplayListener() {
        val listener = displayListener ?: return
        displayListener = null
        displayManager?.unregisterDisplayListener(listener)
    }

    suspend fun checkBackendStatus(): BackendStatus = withContext(Dispatchers.IO) {
        val hasRoot = ensureRootShell()
        val shizukuRunning = try {
            Shizuku.pingBinder()
        } catch (_: Exception) {
            false
        }
        val shizukuGranted = shizukuRunning && try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) {
            false
        }
        if (shizukuGranted) {
            val service = getOrBindShizukuService()
            if (service != null && !selfPermissionsGranted) {
                grantSelfSettingsPermissionsViaShizuku(service)
            }
        } else if (hasRoot && !selfPermissionsGranted) {
            grantSelfSettingsPermissionsViaRoot()
        }

        val canWrite = Settings.System.canWrite(context)
        val hasSecure = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

        BackendStatus(
            hasRoot = hasRoot,
            shizukuRunning = shizukuRunning,
            shizukuGranted = shizukuGranted,
            canWriteSettings = canWrite,
            hasWriteSecureSettings = hasSecure
        )
    }

    fun requestShizukuPermission(requestCode: Int = 1001) {
        try {
            if (Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED
            ) {
                Shizuku.requestPermission(requestCode)
            }
        } catch (_: Exception) {
        }
    }

    suspend fun applyRefreshRate(
        rate: Int,
        systemRates: List<Int>,
        backend: BackendMode
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val modeIndex = systemRates.indexOf(rate).coerceAtLeast(0)
        val onePlusValue = when {
            rate >= 120 -> 2
            rate >= 90 -> 1
            else -> 0
        }

        val wroteInProcess = tryWriteSettingsInProcess(rate, onePlusValue)

        val script = buildString {
            append("service call SurfaceFlinger 1035 i32 ").append(modeIndex)
            if (!wroteInProcess) {
                append("; (")
                append("settings put system user_refresh_rate ").append(rate).append("; ")
                append("settings put system peak_refresh_rate ").append(rate).append("; ")
                append("settings put system min_refresh_rate ").append(rate).append("; ")
                append("settings put secure miui_refresh_rate ").append(rate).append("; ")
                append("settings put global oneplus_screen_refresh_rate ").append(onePlusValue)
                append(") </dev/null >/dev/null 2>&1 &")
            }
        }

        when (backend) {
            BackendMode.ROOT -> executeRootFast(script)
            BackendMode.SHIZUKU -> executeShizukuFast(script)
            BackendMode.ADB -> applyDirectSettings(rate, onePlusValue)
        }
    }

    fun release() {
        unregisterDisplayListener()
        closeRootShell()
        val conn = activeConnection ?: return
        activeConnection = null
        cachedShellService = null
        try {
            Shizuku.unbindUserService(serviceArgs, conn, true)
        } catch (_: Exception) {
        }
    }

    private suspend fun grantSelfSettingsPermissionsViaRoot() {
        val pkg = context.packageName
        val cmd = "pm grant $pkg android.permission.WRITE_SECURE_SETTINGS >/dev/null 2>&1; " +
            "appops set $pkg WRITE_SETTINGS allow >/dev/null 2>&1"
        if (executeRootFast(cmd).isSuccess) {
            selfPermissionsGranted = true
        }
    }

    private fun grantSelfSettingsPermissionsViaShizuku(service: IShellService) {
        val pkg = context.packageName
        val cmd = "pm grant $pkg android.permission.WRITE_SECURE_SETTINGS >/dev/null 2>&1; " +
            "appops set $pkg WRITE_SETTINGS allow >/dev/null 2>&1"
        try {
            if (service.runCommand(cmd)) {
                selfPermissionsGranted = true
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun ensureRootShell(): Boolean = rootMutex.withLock {
        val existing = rootProcess
        if (existing != null && existing.isAlive) {
            return true
        }
        return openRootShellLocked()
    }

    private fun openRootShellLocked(): Boolean {
        closeRootShellLocked()
        return try {
            val process = ProcessBuilder("su").redirectErrorStream(true).start()
            val writer = DataOutputStream(process.outputStream)
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val marker = "__SU_OK_${UUID.randomUUID()}__"
            writer.writeBytes("id && echo $marker\n")
            writer.flush()
            var ok = false
            while (true) {
                val line = reader.readLine() ?: break
                if (line.contains(marker)) {
                    ok = true
                    break
                }
            }
            if (ok) {
                rootProcess = process
                rootWriter = writer
                rootReader = reader
                true
            } else {
                process.destroy()
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun closeRootShell() {
        closeRootShellLocked()
    }

    private fun closeRootShellLocked() {
        try {
            rootWriter?.close()
        } catch (_: Exception) {
        }
        try {
            rootReader?.close()
        } catch (_: Exception) {
        }
        try {
            rootProcess?.destroy()
        } catch (_: Exception) {
        }
        rootProcess = null
        rootWriter = null
        rootReader = null
    }

    private suspend fun executeRootFast(script: String): Result<Unit> = rootMutex.withLock {
        if (rootProcess == null || rootProcess?.isAlive != true) {
            if (!openRootShellLocked()) {
                return Result.failure(IllegalStateException("Root access denied"))
            }
        }
        return try {
            val writer = rootWriter ?: return Result.failure(IllegalStateException("Root shell unavailable"))
            val reader = rootReader ?: return Result.failure(IllegalStateException("Root shell unavailable"))
            val marker = "__DONE_${UUID.randomUUID()}__"
            writer.writeBytes("$script\necho $marker\n")
            writer.flush()
            while (true) {
                val line = reader.readLine() ?: break
                if (line.contains(marker)) break
            }
            Result.success(Unit)
        } catch (e: Exception) {
            closeRootShellLocked()
            Result.failure(e)
        }
    }

    private suspend fun getOrBindShizukuService(): IShellService? = shizukuMutex.withLock {
        val existing = cachedShellService
        if (existing != null && existing.asBinder().pingBinder()) {
            return existing
        }

        val deferred = CompletableDeferred<IShellService?>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val iface = IShellService.Stub.asInterface(service)
                cachedShellService = iface
                if (!deferred.isCompleted) {
                    deferred.complete(iface)
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                cachedShellService = null
                activeConnection = null
                if (!deferred.isCompleted) {
                    deferred.complete(null)
                }
            }
        }

        activeConnection = connection
        Shizuku.bindUserService(serviceArgs, connection)
        withTimeoutOrNull(4000L) { deferred.await() }
    }

    private suspend fun executeShizukuFast(script: String): Result<Unit> {
        val running = try {
            Shizuku.pingBinder()
        } catch (_: Exception) {
            false
        }
        if (!running) {
            return Result.failure(IllegalStateException("Shizuku service is not running"))
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            return Result.failure(SecurityException("Shizuku permission not granted"))
        }

        return try {
            val service = getOrBindShizukuService()
                ?: return Result.failure(IllegalStateException("Timed out binding Shizuku service"))
            if (service.runCommand(script)) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Shizuku command execution failed"))
            }
        } catch (e: Exception) {
            cachedShellService = null
            Result.failure(e)
        }
    }

    private fun tryWriteSettingsInProcess(rate: Int, onePlusValue: Int): Boolean {
        val resolver = context.contentResolver
        val hasSecure = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasSecure) return false
        return try {
            Settings.System.putInt(resolver, "user_refresh_rate", rate)
            Settings.System.putFloat(resolver, "peak_refresh_rate", rate.toFloat())
            Settings.System.putFloat(resolver, "min_refresh_rate", rate.toFloat())
            Settings.Secure.putInt(resolver, "miui_refresh_rate", rate)
            Settings.Global.putInt(resolver, "oneplus_screen_refresh_rate", onePlusValue)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun applyDirectSettings(rate: Int, onePlusValue: Int): Result<Unit> {
        val resolver = context.contentResolver
        val canWriteSystem = Settings.System.canWrite(context)
        val hasSecure = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

        if (!canWriteSystem && !hasSecure) {
            return Result.failure(
                SecurityException("Grant Modify System Settings or WRITE_SECURE_SETTINGS via ADB")
            )
        }

        return try {
            Settings.System.putInt(resolver, "user_refresh_rate", rate)
            Settings.System.putFloat(resolver, "peak_refresh_rate", rate.toFloat())
            Settings.System.putFloat(resolver, "min_refresh_rate", rate.toFloat())
            if (hasSecure) {
                Settings.Secure.putInt(resolver, "miui_refresh_rate", rate)
                Settings.Global.putInt(resolver, "oneplus_screen_refresh_rate", onePlusValue)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
