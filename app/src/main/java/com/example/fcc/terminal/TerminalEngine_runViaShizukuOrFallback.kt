package com.example.fcc.terminal

import com.example.fcc.shizuku.ShizukuStatus
import java.io.File
import kotlinx.coroutines.runInterruptible
import java.util.concurrent.TimeUnit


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
            val (out, err, code) = runInterruptible {
                val proc = ProcessBuilder("sh", "-c", shellCmd).directory(File(session.cwd)).start()
                val stdout = BoundedProcessCapture(14_000)
                val stderr = BoundedProcessCapture(14_000)
                val readers = listOf(
                    Thread { runCatching { proc.inputStream.reader().use(stdout::drain) } },
                    Thread { runCatching { proc.errorStream.reader().use(stderr::drain) } },
                )
                try {
                    readers.forEach { it.isDaemon = true; it.start() }
                    val finished = proc.waitFor(15, TimeUnit.SECONDS)
                    if (!finished) proc.destroyForcibly()
                    readers.forEach { it.join(500) }
                    Triple(stdout.snapshot(), stderr.snapshot(), if (finished) proc.exitValue() else 124)
                } finally {
                    proc.destroyForcibly()
                    runCatching { proc.outputStream.close() }
                    runCatching { proc.inputStream.close() }
                    runCatching { proc.errorStream.close() }
                    readers.forEach { if (it.isAlive) it.interrupt() }
                }
            }
            if (out.isNotBlank()) appendLine(sessionId, out.trimEnd())
            if (err.isNotBlank()) appendLine(sessionId, err.trimEnd(), TerminalLineKind.ERROR)
            if (code != 0) appendLine(sessionId, "[exit $code]", TerminalLineKind.INFO)
        }.onFailure { err ->
            if (err is kotlinx.coroutines.CancellationException) throw err
            appendLine(sessionId, "Command error: ${err.message}", TerminalLineKind.ERROR)
        }
    }
