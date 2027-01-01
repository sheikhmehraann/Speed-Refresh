package com.speedrefresh.app.data

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.IBinder
import android.os.Parcel

object TranssionBinderBridge {

    private const val DISPLAY_SERVICE = "display"
    private const val DISPLAY_DESCRIPTOR = "android.hardware.display.IDisplayManager"
    private const val TRANSACTION_UPDATE_REFRESH_RATE_FOR_SCENE = 58

    @SuppressLint("PrivateApi")
    private fun getDisplayBinder(): IBinder? {
        return try {
            val serviceManager = Class.forName("android.os.ServiceManager")
            val getService = serviceManager.getMethod("getService", String::class.java)
            getService.invoke(null, DISPLAY_SERVICE) as? IBinder
        } catch (_: Exception) {
            null
        }
    }

    fun isAvailable(): Boolean = getDisplayBinder() != null

    fun applyScene(packageName: String, rate: Int): Result<Unit> {
        val binder = getDisplayBinder()
            ?: return Result.failure(IllegalStateException("Display binder service unavailable"))

        val memcBundle = Bundle().apply {
            putString("scene_name", "hdr_memc_scene")
            putString("hdr_memc_which_feature", "memc_feature")
            putInt("hdr_memc_state", if (rate > 0) 1 else 2)
            putInt("hdr_memc_refresh_rate", if (rate > 0) rate else -1)
            putBoolean("hdr_memc_force_rf", rate > 0)
            putString("pkg_name", packageName)
        }

        val memcResult = transactUpdateScene(binder, memcBundle)
        if (memcResult.isFailure) {
            return memcResult
        }

        val gameBundle = Bundle().apply {
            putString("scene_name", "game_scene")
            putInt("game_state", if (rate > 0) 1 else 0)
            if (rate > 0) {
                putInt("game_refresh_rate", rate)
            }
            putString("pkg_name", packageName)
        }
        transactUpdateScene(binder, gameBundle)

        if (rate >= 144) {
            val peakBundle = Bundle().apply {
                putString("scene_name", "auto_peak_144_scene")
                putInt("game_state", 1)
                putString("pkg_name", packageName)
            }
            transactUpdateScene(binder, peakBundle)
        } else if (rate > 0) {
            val restoreBundle = Bundle().apply {
                putString("scene_name", "auto_peak_144_scene")
                putInt("game_state", 2)
                putString("pkg_name", packageName)
            }
            transactUpdateScene(binder, restoreBundle)
        }

        return Result.success(Unit)
    }

    fun clearScene(packageName: String): Result<Unit> {
        val binder = getDisplayBinder()
            ?: return Result.failure(IllegalStateException("Display binder service unavailable"))

        val memcBundle = Bundle().apply {
            putString("scene_name", "hdr_memc_scene")
            putString("hdr_memc_which_feature", "memc_feature")
            putInt("hdr_memc_state", 2)
            putInt("hdr_memc_refresh_rate", -1)
            putBoolean("hdr_memc_force_rf", false)
            putString("pkg_name", packageName)
        }
        val result = transactUpdateScene(binder, memcBundle)

        val gameBundle = Bundle().apply {
            putString("scene_name", "game_scene")
            putInt("game_state", 0)
            putString("pkg_name", packageName)
        }
        transactUpdateScene(binder, gameBundle)

        val restoreBundle = Bundle().apply {
            putString("scene_name", "auto_peak_144_scene")
            putInt("game_state", 2)
            putString("pkg_name", packageName)
        }
        transactUpdateScene(binder, restoreBundle)

        return result
    }

    private fun transactUpdateScene(binder: IBinder, bundle: Bundle): Result<Unit> {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(DISPLAY_DESCRIPTOR)
            data.writeInt(1)
            bundle.writeToParcel(data, 0)
            val ok = binder.transact(TRANSACTION_UPDATE_REFRESH_RATE_FOR_SCENE, data, reply, 0)
            reply.readException()
            if (ok) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Binder transaction $TRANSACTION_UPDATE_REFRESH_RATE_FOR_SCENE failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            reply.recycle()
            data.recycle()
        }
    }
}
