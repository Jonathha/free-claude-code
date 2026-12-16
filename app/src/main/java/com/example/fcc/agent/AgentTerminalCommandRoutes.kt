package com.example.fcc.agent

import com.example.fcc.shizuku.ShizukuManager
import com.example.fcc.shizuku.ShizukuStatus
import java.io.File

internal fun changeAgentTerminalDirectory(
    directory: AgentTerminalWorkingDirectory,
    policy: AgentTerminalPolicy,
    targetDir: File,
    pureCd: String,
): ShellExecutionOutput {
    val nextDir = directory.resolveCandidateDir(targetDir, pureCd)
    return if (nextDir != null && nextDir.isDirectory && !policy.isSensitivePath(nextDir) && directory.allowsWorkspacePath(nextDir)) {
        directory.setWorkingDirectory(nextDir)
        ShellExecutionOutput(
            exitCode = 0,
            stdout = nextDir.absolutePath,
            stderr = "",
            cwd = nextDir.absolutePath,
            usedShizuku = false,
            uid = null,
        )
    } else {
        ShellExecutionOutput(
            exitCode = 1,
            stdout = "",
            stderr = "cd: diretório inexistente ou restrito: $pureCd",
            cwd = targetDir.absolutePath,
            usedShizuku = false,
            uid = null,
        )
    }
}

internal suspend fun executeAgentTerminalShizuku(
    shizukuManager: ShizukuManager,
    trimmed: String,
    targetDir: File,
    clampedTimeout: Long,
): ShellExecutionOutput {
    val status = shizukuManager.refreshStatus()
    if (status !is ShizukuStatus.Ready) {
        return ShellExecutionOutput(
            exitCode = 126,
            stdout = "",
            stderr = "Shizuku não está pronto no momento (${status.label}). Execute sem use_shizuku para usar o sandbox local ou peça ao usuário para autorizar o Shizuku.",
            cwd = targetDir.absolutePath,
            usedShizuku = false,
            uid = null,
        )
    }
    val shizukuRes = shizukuManager.executeShell(
        command = trimmed,
        cwd = targetDir.absolutePath,
        timeoutMs = clampedTimeout,
    )
    return ShellExecutionOutput(
        exitCode = shizukuRes.exitCode,
        stdout = truncateAgentTerminalOutput(shizukuRes.stdout),
        stderr = truncateAgentTerminalOutput(shizukuRes.stderr),
        cwd = targetDir.absolutePath,
        usedShizuku = true,
        uid = shizukuRes.uid,
        timedOut = shizukuRes.exitCode == 124 && shizukuRes.stderr.contains("Timed out"),
    )
}
