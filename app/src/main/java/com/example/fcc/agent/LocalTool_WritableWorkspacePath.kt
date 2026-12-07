package com.example.fcc.agent

import java.io.File

internal fun LocalToolExecutor.resolveWritableWorkspacePath(rawPath: String): File? =
    rawPath.takeIf { it.isNotBlank() }?.let(::resolveAgentFilePath)

internal fun LocalToolExecutor.resolveAgentFilePath(rawPath: String): File? {
    val canonical = resolveWorkspaceFilePath(terminalBridge.workspaceDir,
        File(terminalBridge.currentWorkingDirectory()), rawPath) ?: return null
    if (terminalBridge.isSensitivePath(canonical) || !terminalBridge.allowsWorkspacePath(canonical)) return null
    return canonical
}

internal fun resolveWorkspaceFilePath(workspace: File, cwd: File, rawPath: String): File? {
    val expanded = if (rawPath == "~" || rawPath.startsWith("~/"))
        workspace.absolutePath + rawPath.removePrefix("~") else rawPath
    val candidate = if (expanded.startsWith("/")) File(expanded) else File(cwd, expanded)
    return runCatching { candidate.canonicalFile }.getOrNull()
}
