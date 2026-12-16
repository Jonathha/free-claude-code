package com.example.fcc.agent

import android.os.Build
import android.system.Os
import android.system.OsConstants
import java.io.BufferedReader
import java.io.File

/** A dedicated process group improves cancellation; it is not a filesystem sandbox. */
internal class AgentManagedShell(val process: Process, private val grouped: Boolean) {
    private var stopped = false
    private var groupId: Int? = null
    private var leaderStart: String? = null

    fun readStartup(reader: BufferedReader): Boolean {
        if (!grouped) return true
        val line = reader.readLine()
        synchronized(this) {
            if (stopped) return false
            val id = line?.removePrefix("FCC_GROUP:")?.toIntOrNull()
            if (line?.startsWith("FCC_GROUP:") != true || id == null || id <= 1) {
                stop()
                return false
            }
            leaderStart = sessionLeaderStart(id)
            groupId = id.takeIf { leaderStart != null }
            process.outputStream.use { it.write("go\n".toByteArray(Charsets.UTF_8)); it.flush() }
            return true
        }
    }

    @Synchronized fun stop() {
        if (stopped) return
        stopped = true
        if (grouped) runCatching { process.outputStream.close() }
        groupId?.takeIf { leaderStart != null && sessionLeaderStart(it) == leaderStart }?.let { id ->
            runCatching { Os.kill(-id, OsConstants.SIGKILL) }
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) process.destroyForcibly()
            else process.destroy()
        }
    }

    companion object {
        private const val SETSID = "/system/bin/setsid"
        private fun sessionLeaderStart(pid: Int): String? = runCatching {
            if (pid == android.os.Process.myPid()) return null
            val stat = File("/proc/$pid/stat").readText().substringAfterLast(") ").split(' ')
            stat.getOrNull(19)?.takeIf {
                stat.getOrNull(2)?.toIntOrNull() == pid && stat.getOrNull(3)?.toIntOrNull() == pid
            }
        }.getOrNull()

        fun canGroup(): Boolean = File(SETSID).canExecute()
        fun arguments(command: String, grouped: Boolean): List<String> =
            if (!grouped) listOf("sh", "-c", command)
            else listOf(SETSID, "-w", "/system/bin/sh", "-c",
                "printf 'FCC_GROUP:%s\\n' \$\$; IFS= read -r gate || exit 125; " +
                    "[ \"\$gate\" = go ] || exit 125; exec /system/bin/sh -c \"\$1\"",
                "fcc-agent", command)
    }
}
