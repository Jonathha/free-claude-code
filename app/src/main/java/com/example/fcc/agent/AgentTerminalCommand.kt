package com.example.fcc.agent

import com.example.fcc.proxy.ProxyLogBuffer
import com.example.fcc.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

internal suspend fun executeAgentTerminalCommand(
    command: String,
    cwdOverride: String?,
    useShizuku: Boolean,
    timeoutMs: Long,
    directory: AgentTerminalWorkingDirectory,
    policy: AgentTerminalPolicy,
    shizukuManager: ShizukuManager,
    logBuffer: ProxyLogBuffer,
    localProcess: AgentTerminalLocalProcess,
): ShellExecutionOutput = withContext(Dispatchers.IO) {
    val trimmed = command.trim()
    if (trimmed.isEmpty()) {
        return@withContext ShellExecutionOutput(
            exitCode = 2,
            stdout = "",
            stderr = "Comando vazio.",
            cwd = directory.currentWorkingDirectory(),
            usedShizuku = false,
            uid = null,
        )
    }

    val policyViolation = policy.checkCommandPolicy(trimmed)
    if (policyViolation != null) {
        logBuffer.warn("AgentTerminal", "Blocked command by safety policy: $policyViolation")
        return@withContext ShellExecutionOutput(
            exitCode = 126,
            stdout = "",
            stderr = policyViolation,
            cwd = directory.currentWorkingDirectory(),
            usedShizuku = false,
            uid = null,
            blockedByPolicy = true,
        )
    }

    val targetDir = directory.resolveWorkingDirectory(cwdOverride, policy::isSensitivePath)
    if (targetDir == null) {
        return@withContext ShellExecutionOutput(
            exitCode = 1,
            stdout = "",
            stderr = "Diretório de trabalho inválido ou inacessível: ${cwdOverride ?: directory.currentWorkingDirectory()}",
            cwd = directory.currentWorkingDirectory(),
            usedShizuku = false,
            uid = null,
        )
    }

    // Pure directory change command
    val pureCd = directory.parsePureCd(trimmed)
    if (pureCd != null) return@withContext changeAgentTerminalDirectory(directory, policy, targetDir, pureCd)

    val clampedTimeout = timeoutMs.coerceIn(1_000L, 600_000L)
    if (policy.secretVaultArtifactsPresent) {
        return@withContext ShellExecutionOutput(
            exitCode = 126,
            stdout = "",
            stderr = "Terminal bloqueado enquanto existem credenciais no cofre: o processo local não é isolado do UID do app.",
            cwd = targetDir.absolutePath,
            usedShizuku = false,
            uid = null,
            blockedByPolicy = true,
        )
    }
    if (useShizuku) {
        return@withContext executeAgentTerminalShizuku(shizukuManager, trimmed, targetDir, clampedTimeout)
    }

    runInterruptible { localProcess.run(trimmed, targetDir, clampedTimeout) }
}
