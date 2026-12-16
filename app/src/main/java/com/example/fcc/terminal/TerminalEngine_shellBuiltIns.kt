package com.example.fcc.terminal

internal suspend fun TerminalEngine.executeShellBuiltIn(sessionId: String, bin: String, args: List<String>, cmdLine: String) {
    when (bin) {
        "help" -> appendLine(sessionId, TerminalEngine.HELP_TEXT, TerminalLineKind.INFO)
        "clear" -> updateSession(sessionId) { it.copy(lines = emptyList()) }
        "echo" -> appendLine(sessionId, args.joinToString(" "))
        "env" -> {
            val cfg = configStore.current()
            appendLine(sessionId, buildString {
                appendLine("ANTHROPIC_BASE_URL=http://127.0.0.1:${cfg.port}")
                appendLine("OPENAI_BASE_URL=http://127.0.0.1:${cfg.port}/v1")
                appendLine("FCC_PORT=${cfg.port}")
                appendLine("FCC_AUTH_ENABLED=${cfg.proxyAuthEnabled}")
                appendLine("MODEL=${cfg.model}")
                appendLine("HOME=${assetExtractor.workspaceDir.absolutePath}")
            }.trimEnd())
        }
        "fcc-server" -> handleFccServerCmd(sessionId, args)
        "fcc-doctor" -> handleFccDoctorCmd(sessionId)
        "curl" -> handleCurlCmd(sessionId, args)
        "git" -> runViaShizukuOrFallback(sessionId, cmdLine, forceLocal = true)
        "shizuku" -> {
            val shellCmd = cmdLine.removePrefix("shizuku").trim()
            if (shellCmd.isBlank()) appendLine(
                sessionId,
                "Shizuku status: ${shizukuManager.refreshStatus().label}",
                TerminalLineKind.INFO,
            ) else runViaShizukuOrFallback(sessionId, shellCmd)
        }
        else -> runViaShizukuOrFallback(sessionId, cmdLine)
    }
}
