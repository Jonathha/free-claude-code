package com.example.fcc.terminal

import com.example.fcc.shizuku.ShizukuStatus
import java.io.File


internal suspend fun TerminalEngine.runViaShizukuOrFallback(sessionId: String, shellCmd: String) {
        val session = _sessions.value.firstOrNull { it.id == sessionId } ?: return
        val status = shizukuManager.refreshStatus()
        if (status is ShizukuStatus.Ready) {
            val res = shizukuManager.executeShell(shellCmd, cwd = session.cwd, timeoutMs = 15_000L)
            if (res.stdout.isNotBlank()) appendLine(sessionId, res.stdout.trimEnd())
            if (res.stderr.isNotBlank()) appendLine(sessionId, res.stderr.trimEnd(), TerminalLineKind.ERROR)
            if (res.exitCode != 0) appendLine(sessionId, "[exit ${res.exitCode}]", TerminalLineKind.INFO)
            return
        }
        // Fallback to unprivileged app ProcessBuilder
        runCatching {
            val proc = ProcessBuilder("sh", "-c", shellCmd)
                .directory(File(session.cwd))
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            val err = proc.errorStream.bufferedReader().readText()
            val code = proc.waitFor()
            if (out.isNotBlank()) appendLine(sessionId, out.trimEnd())
            if (err.isNotBlank()) appendLine(sessionId, err.trimEnd(), TerminalLineKind.ERROR)
            if (code != 0) appendLine(sessionId, "[exit $code]", TerminalLineKind.INFO)
        }.onFailure { err ->
            appendLine(sessionId, "Command error: ${err.message}", TerminalLineKind.ERROR)
        }
    }
