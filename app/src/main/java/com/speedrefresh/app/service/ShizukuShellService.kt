package com.speedrefresh.app.service

import com.speedrefresh.app.IShellService
import kotlin.system.exitProcess

class ShizukuShellService : IShellService.Stub() {

    override fun runCommand(command: String): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            process.waitFor() == 0
        } catch (_: Exception) {
            false
        }
    }

    override fun destroy() {
        exitProcess(0)
    }
}
