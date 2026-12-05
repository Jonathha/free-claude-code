package com.example.fcc.agent

import java.io.File

internal fun LocalToolExecutor.resolveReadablePath(rawPath: String?): File? {
        val base = File(terminalBridge.currentWorkingDirectory())
        val candidate = if (rawPath.isNullOrBlank()) {
            base
        } else {
            val expanded = if (rawPath == "~" || rawPath.startsWith("~/")) {
                terminalBridge.workspaceDir.absolutePath + rawPath.removePrefix("~")
            } else {
                rawPath
            }
            if (expanded.startsWith("/")) File(expanded) else File(base, expanded)
        }
        val canonical = runCatching { candidate.canonicalFile }.getOrNull() ?: return null
        if (terminalBridge.isSensitivePath(canonical) || !terminalBridge.allowsWorkspacePath(canonical)) return null
        return canonical
    }
