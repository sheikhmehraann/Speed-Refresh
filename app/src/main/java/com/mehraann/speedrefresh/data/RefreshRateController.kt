package com.mehraann.speedrefresh.data

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.IBinder
import android.provider.Settings
import android.view.Display
import com.mehraann.speedrefresh.BuildConfig
import com.mehraann.speedrefresh.IShellService
import com.mehraann.speedrefresh.service.ShizukuShellService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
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

    private val shizukuMutex = Mutex()
    private var cachedShellService: IShellService? = null
    private var activeConnection: ServiceConnection? = null

    private val serviceArgs = Shizuku.UserServiceArgs(
        ComponentName(context.packageName, ShizukuShellService::class.java.name)
    )
        .daemon(false)
        .processNameSuffix("shell")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)

    fun queryDisplayInfo(): DisplayRefreshInfo {
        val displayManager = context.getSystemService(DisplayManager::class.java)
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

    suspend fun checkBackendStatus(): BackendStatus = withContext(Dispatchers.IO) {
        val hasRoot = checkRootAccess()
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

        val script = buildString {
            append("service call SurfaceFlinger 1035 i32 ").append(modeIndex).append("; ")
            append("settings put system user_refresh_rate ").append(rate).append("; ")
            append("settings put system peak_refresh_rate ").append(rate).append("; ")
            append("settings put system min_refresh_rate ").append(rate).append("; ")
            append("settings put secure miui_refresh_rate ").append(rate).append("; ")
            append("settings put global oneplus_screen_refresh_rate ").append(onePlusValue)
        }

        when (backend) {
            BackendMode.ROOT -> executeRoot(script)
            BackendMode.SHIZUKU -> executeShizuku(script)
            BackendMode.ADB -> applyDirectSettings(rate, onePlusValue)
        }
    }

    fun release() {
        val conn = activeConnection ?: return
        activeConnection = null
        cachedShellService = null
        try {
            Shizuku.unbindUserService(serviceArgs, conn, true)
        } catch (_: Exception) {
        }
    }

    private fun checkRootAccess(): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            process.waitFor() == 0
        } catch (_: Exception) {
            false
        }
    }

    private fun executeRoot(script: String): Result<Unit> {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", script))
            val code = process.waitFor()
            if (code == 0) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("su exited with code $code"))
            }
        } catch (e: Exception) {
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
        withTimeoutOrNull(3000L) { deferred.await() }
    }

    private suspend fun executeShizuku(script: String): Result<Unit> {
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
            if (canWriteSystem || hasSecure) {
                Settings.System.putInt(resolver, "user_refresh_rate", rate)
                Settings.System.putFloat(resolver, "peak_refresh_rate", rate.toFloat())
                Settings.System.putFloat(resolver, "min_refresh_rate", rate.toFloat())
            }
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
