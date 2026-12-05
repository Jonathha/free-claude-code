package com.example.fcc.agent

import java.io.File

internal fun LocalToolExecutor.resolveWritableWorkspacePath(rawPath: String): File? {
        val candidate = if (rawPath.startsWith("/")) {
            File(rawPath)
        } else {
            File(terminalBridge.currentWorkingDirectory(), rawPath)
        }
        val canonical = runCatching { candidate.canonicalFile }.getOrNull() ?: return null
        if (terminalBridge.isSensitivePath(canonical) || !terminalBridge.allowsWorkspacePath(canonical)) return null
        return canonical
    }
