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

        val gameBundle = Bundle().apply {
            putString("scene_name", "game_scene")
            putInt("game_state", if (rate > 0) 1 else 0)
            if (rate > 0) {
                putInt("game_refresh_rate", rate)
            }
            putString("pkg_name", packageName)
        }

        val gameResult = transactUpdateScene(binder, gameBundle)
        if (gameResult.isFailure) {
            return gameResult
        }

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

        val gameBundle = Bundle().apply {
            putString("scene_name", "game_scene")
            putInt("game_state", 0)
            putString("pkg_name", packageName)
        }
        val result = transactUpdateScene(binder, gameBundle)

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
