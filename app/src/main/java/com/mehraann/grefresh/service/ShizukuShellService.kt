package com.mehraann.grefresh.service

import com.mehraann.grefresh.IShellService
import java.io.DataOutputStream
import kotlin.system.exitProcess

class ShizukuShellService : IShellService.Stub() {

    override fun runCommands(commands: Array<String>): Boolean {
        return try {
            val process = Runtime.getRuntime().exec("sh")
            DataOutputStream(process.outputStream).use { out ->
                for (cmd in commands) {
                    out.writeBytes(cmd)
                    out.writeBytes("\n")
                }
                out.writeBytes("exit\n")
                out.flush()
            }
            process.waitFor() == 0
        } catch (_: Exception) {
            false
        }
    }

    override fun destroy() {
        exitProcess(0)
    }
}
