package com.example.fcc.agent

import android.os.Build
import com.example.fcc.config.AssetExtractor
import com.example.fcc.terminal.BoundedProcessCapture
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal fun detectAgentTerminalBinaries(workspaceDir: File, assetExtractor: AssetExtractor): List<String> {
    val candidates = listOf(
        "sh", "ls", "cat", "grep", "find", "sed", "awk", "head", "tail", "wc",
        "mkdir", "cp", "mv", "touch", "chmod", "uname", "id", "df", "du", "ps",
        "toybox", "busybox", "getprop", "pm", "am", "dumpsys", "curl", "python3", "git",
    )
    return runCatching {
        val script = candidates.joinToString("; ") { bin ->
            "command -v $bin >/dev/null 2>&1 && echo $bin"
        }
        val proc = ProcessBuilder("sh", "-c", script)
            .directory(workspaceDir)
            .redirectErrorStream(true)
            .also { assetExtractor.gitRuntime.configure(it) }
            .start()
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(3_000L)
        val capture = BoundedProcessCapture(4096)
        val complete = AtomicBoolean(false)
        val reader = Thread {
            runCatching {
                proc.inputStream.bufferedReader().use(capture::drain)
            }.onSuccess { complete.set(true) }
        }.apply { isDaemon = true }
        try {
            reader.start()
            check(waitForAgentTerminalProcess(proc, 3_000L)) { "Tempo limite ao verificar ferramentas." }
            val remaining = deadline - System.nanoTime()
            if (remaining > 0 && reader.isAlive) {
                reader.join(TimeUnit.NANOSECONDS.toMillis(remaining).coerceAtLeast(1L))
            }
            check(complete.get() && !reader.isAlive) { "Captura incompleta ao verificar ferramentas." }
            capture.snapshot().lineSequence().map { it.trim() }.filter { it in candidates }.distinct().toList()
        } finally {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) proc.destroyForcibly()
                else proc.destroy()
            }
            runCatching { proc.outputStream.close() }
            if (reader.isAlive) reader.interrupt()
        }
    }.getOrElse {
        if (it is InterruptedException) throw it
        listOf("sh", "ls", "cat")
    }
}

internal fun waitForAgentTerminalProcess(process: Process, timeoutMs: Long): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        return process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
    }
    val deadline = System.currentTimeMillis() + timeoutMs
    while (true) {
        try {
            process.exitValue()
            return true
        } catch (_: IllegalThreadStateException) {
            if (System.currentTimeMillis() >= deadline) return false
            Thread.sleep(25L)
        }
    }
}
