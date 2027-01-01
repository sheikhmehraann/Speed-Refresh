package com.mehraann.grefresh.data

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.IBinder
import android.provider.Settings
import android.view.Display
import com.mehraann.grefresh.BuildConfig
import com.mehraann.grefresh.IShellService
import com.mehraann.grefresh.service.ShizukuShellService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.io.DataOutputStream
import kotlin.math.roundToInt

data class DisplayRefreshInfo(
    val systemRates: List<Int>,
    val displayRates: List<Int>,
    val activeRate: Int,
    val peakSetting: String,
    val minSetting: String,
    val modeCount: Int
)

data class BackendStatus(
    val hasRoot: Boolean,
    val shizukuRunning: Boolean,
    val shizukuGranted: Boolean,
    val canWriteSettings: Boolean,
    val hasWriteSecureSettings: Boolean
)

class RefreshRateController(private val context: Context) {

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

        val peak = readSystemSetting("peak_refresh_rate")
        val min = readSystemSetting("min_refresh_rate")

        return DisplayRefreshInfo(
            systemRates = systemRates,
            displayRates = systemRates.sorted(),
            activeRate = activeRate,
            peakSetting = peak,
            minSetting = min,
            modeCount = modes.size
        )
    }

    private fun readSystemSetting(key: String): String {
        return try {
            Settings.System.getString(context.contentResolver, key) ?: "auto"
        } catch (_: Exception) {
            "auto"
        }
    }

    fun checkBackendStatus(): BackendStatus {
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

        return BackendStatus(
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

        val commands = arrayOf(
            "service call SurfaceFlinger 1035 i32 $modeIndex",
            "settings put system user_refresh_rate $rate",
            "settings put system peak_refresh_rate $rate",
            "settings put system min_refresh_rate $rate",
            "settings put secure miui_refresh_rate $rate",
            "settings put global oneplus_screen_refresh_rate $onePlusValue"
        )

        when (backend) {
            BackendMode.ROOT -> executeRoot(commands)
            BackendMode.SHIZUKU -> executeShizuku(commands)
            BackendMode.ADB -> applyDirectSettings(rate, onePlusValue)
        }
    }

    suspend fun resetToDefault(backend: BackendMode): Result<Unit> = withContext(Dispatchers.IO) {
        val commands = arrayOf(
            "service call SurfaceFlinger 1035 i32 0",
            "settings delete system user_refresh_rate",
            "settings delete system peak_refresh_rate",
            "settings delete system min_refresh_rate",
            "settings delete secure miui_refresh_rate",
            "settings delete global oneplus_screen_refresh_rate"
        )

        when (backend) {
            BackendMode.ROOT -> executeRoot(commands)
            BackendMode.SHIZUKU -> executeShizuku(commands)
            BackendMode.ADB -> resetDirectSettings()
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

    private fun executeRoot(commands: Array<String>): Result<Unit> {
        return try {
            val process = Runtime.getRuntime().exec("su")
            DataOutputStream(process.outputStream).use { out ->
                for (cmd in commands) {
                    out.writeBytes(cmd)
                    out.writeBytes("\n")
                }
                out.writeBytes("exit\n")
                out.flush()
            }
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

    private suspend fun executeShizuku(commands: Array<String>): Result<Unit> {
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

        val args = Shizuku.UserServiceArgs(
            ComponentName(context.packageName, ShizukuShellService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)

        val deferred = CompletableDeferred<IShellService?>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                deferred.complete(IShellService.Stub.asInterface(service))
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                if (!deferred.isCompleted) {
                    deferred.complete(null)
                }
            }
        }

        return try {
            Shizuku.bindUserService(args, connection)
            val service = withTimeoutOrNull(4000L) { deferred.await() }
                ?: return Result.failure(IllegalStateException("Timed out binding Shizuku service"))
            val ok = service.runCommands(commands)
            try {
                Shizuku.unbindUserService(args, connection, true)
            } catch (_: Exception) {
            }
            if (ok) Result.success(Unit)
            else Result.failure(IllegalStateException("Shizuku command execution failed"))
        } catch (e: Exception) {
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

    private fun resetDirectSettings(): Result<Unit> {
        val resolver = context.contentResolver
        return try {
            if (Settings.System.canWrite(context)) {
                Settings.System.putString(resolver, "user_refresh_rate", null)
                Settings.System.putString(resolver, "peak_refresh_rate", null)
                Settings.System.putString(resolver, "min_refresh_rate", null)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
