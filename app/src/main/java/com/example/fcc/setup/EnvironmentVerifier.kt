package com.example.fcc.setup

import android.content.Context
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.runInterruptible
import java.io.File
import java.util.concurrent.TimeUnit

internal suspend fun verifySetupEnvironment(context: Context, workspace: File): String = runInterruptible {
    verifySetupDirectory(workspace)
    val probe = File.createTempFile("fcc-setup-", ".probe", workspace)
    try {
        probe.writeText("FCC_WORKSPACE_OK")
        check(probe.readText() == "FCC_WORKSPACE_OK") { "Falha ao testar o armazenamento." }
    } finally {
        probe.delete()
    }
    val shell = File("/system/bin/sh")
    check(shell.canExecute()) { "Terminal do Android indisponível." }
    // Keep the established credential-vault restriction even during setup.
    if (File(context.noBackupFilesDir, "fcc_secret_vault.bin").exists() ||
        File(context.noBackupFilesDir, "fcc_secret_vault.bin.tmp").exists()) {
        return@runInterruptible "Workspace verificado; terminal protegido pelo cofre"
    }
    val process = ProcessBuilder(shell.path, "-c", "printf FCC_TERMINAL_OK")
        .directory(workspace).redirectErrorStream(true).start()
    try {
        val done = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            process.waitFor(5, TimeUnit.SECONDS)
        } else {
            val deadline = SystemClock.elapsedRealtime() + 5_000
            var finished = false
            while (!finished && SystemClock.elapsedRealtime() < deadline) {
                finished = try { process.exitValue(); true } catch (_: IllegalThreadStateException) {
                    Thread.sleep(25)
                    false
                }
            }
            finished
        }
        check(done) { "O teste do terminal excedeu o tempo limite." }
        val result = process.inputStream.use { input ->
            val bytes = ByteArray(64)
            var used = 0
            while (used < bytes.size) {
                val count = input.read(bytes, used, bytes.size - used)
                if (count < 0) break
                used += count
            }
            String(bytes, 0, used, Charsets.UTF_8)
        }
        check(process.exitValue() == 0 && result == "FCC_TERMINAL_OK") { "Falha no teste do terminal." }
        "Terminal e workspace verificados"
    } finally {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) process.destroyForcibly() else process.destroy()
        }
        runCatching { process.inputStream.close() }
        runCatching { process.errorStream.close() }
        runCatching { process.outputStream.close() }
    }
}
