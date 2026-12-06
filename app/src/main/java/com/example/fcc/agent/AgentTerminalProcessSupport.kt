package com.example.fcc.agent

import android.os.Build
import com.example.fcc.config.AssetExtractor
import java.io.File
import java.util.concurrent.TimeUnit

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
            .also { assetExtractor.gitRuntime.configure(it) }
            .start()
        val out = proc.inputStream.bufferedReader().readText()
        waitForAgentTerminalProcess(proc, 3_000L)
        out.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.distinct().toList()
    }.getOrElse { listOf("sh", "ls", "cat") }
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
